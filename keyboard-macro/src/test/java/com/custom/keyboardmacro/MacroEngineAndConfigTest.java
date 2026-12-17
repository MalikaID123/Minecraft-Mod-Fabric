package com.custom.keyboardmacro;

import com.custom.keyboardmacro.config.KeyboardMacroConfig;
import com.custom.keyboardmacro.config.MacroExecutionMode;
import com.custom.keyboardmacro.config.MacroPreset;
import com.custom.keyboardmacro.config.MacroStep;
import com.custom.keyboardmacro.engine.MacroInputSink;
import com.custom.keyboardmacro.engine.MacroScheduler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MacroEngineAndConfigTest {
    private static final long MS = 1_000_000L;

    private record InputEvent(String action, String keyName, long timeMs) {
    }

    private static final class RecordingSink implements MacroInputSink {
        final List<InputEvent> events = new ArrayList<>();
        long currentTimeMs = 0L;
        int releaseAllCount = 0;

        @Override
        public void pressKey(String keyName) {
            events.add(new InputEvent("PRESS", keyName, currentTimeMs));
        }

        @Override
        public void releaseKey(String keyName) {
            events.add(new InputEvent("RELEASE", keyName, currentTimeMs));
        }

        @Override
        public void releaseAllVirtualKeys() {
            releaseAllCount++;
            events.add(new InputEvent("RELEASE_ALL", "*", currentTimeMs));
        }
    }

    @Test
    void presetEnforcesMaximumSixStepsAndClampsValues() {
        MacroPreset preset = new MacroPreset("  Super Long Preset Name That Exceeds Twenty Eight Characters  ");
        preset.steps = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            preset.steps.add(new MacroStep("key.keyboard." + (i + 1), -50 + i * 20_000, 99_999, true));
        }
        preset.loopIntervalMs = 999_999;
        preset.sanitize();

        assertEquals(MacroPreset.MAX_STEPS, preset.steps.size());
        assertTrue(preset.name.length() <= MacroPreset.MAX_NAME_LENGTH);
        assertEquals(0, preset.steps.get(0).delayMs);
        assertEquals(MacroStep.MAX_HOLD_MS, preset.steps.get(0).holdMs);
        assertEquals(MacroStep.MAX_DELAY_MS, preset.steps.get(5).delayMs);
        assertEquals(MacroPreset.MAX_LOOP_INTERVAL_MS, preset.loopIntervalMs);
    }

    @Test
    void onceModeExecutesAllSixStepsWithExactMillisecondDelays() {
        RecordingSink sink = new RecordingSink();
        MacroScheduler scheduler = new MacroScheduler(sink);

        KeyboardMacroConfig config = new KeyboardMacroConfig();
        config.presets.clear();

        MacroPreset combo = new MacroPreset("Six Step Combo");
        combo.triggerKeyName = "key.keyboard.r";
        combo.executionMode = MacroExecutionMode.ONCE;
        combo.steps.set(0, MacroStep.of("key.keyboard.1", 50, 20));
        combo.steps.set(1, MacroStep.of("key.keyboard.2", 75, 20));
        combo.steps.set(2, MacroStep.of("key.mouse.right", 100, 0));
        combo.steps.set(3, MacroStep.of("key.keyboard.3", 25, 20));
        combo.steps.set(4, MacroStep.of("key.keyboard.f", 40, 20));
        combo.steps.set(5, MacroStep.of("key.keyboard.4", 0, 20));
        combo.sanitize();
        config.presets.add(combo);

        assertEquals(50 + 75 + 100 + 25 + 40, combo.computeSequenceSpanMs());

        // Trigger pada t = 0 ms
        sink.currentTimeMs = 0;
        MacroScheduler.TriggerResult res = scheduler.onPhysicalKeyPress(config, "key.keyboard.r", false, 0L);
        assertTrue(res.triggered());
        assertTrue(res.consumeInput());

        // Simulasikan frame setiap 5 ms selama 350 ms
        for (long t = 5; t <= 350; t += 5) {
            sink.currentTimeMs = t;
            if (t % 50 == 0) {
                scheduler.onClientTick();
            }
            scheduler.update(t * MS);
        }

        List<InputEvent> presses = sink.events.stream().filter(e -> e.action().equals("PRESS")).toList();
        assertEquals(6, presses.size());
        assertEquals(new InputEvent("PRESS", "key.keyboard.1", 0), presses.get(0));
        assertEquals(new InputEvent("PRESS", "key.keyboard.2", 50), presses.get(1));
        assertEquals(new InputEvent("PRESS", "key.mouse.right", 125), presses.get(2));
        assertEquals(new InputEvent("PRESS", "key.keyboard.3", 225), presses.get(3));
        assertEquals(new InputEvent("PRESS", "key.keyboard.f", 250), presses.get(4));
        assertEquals(new InputEvent("PRESS", "key.keyboard.4", 290), presses.get(5));

        // Semua tombol virtual sudah terlepas bersih
        long releaseCount = sink.events.stream().filter(e -> e.action().equals("RELEASE")).count();
        assertEquals(6, releaseCount);
        assertFalse(scheduler.hasActiveMacros());
    }

    @Test
    void skipsDisabledAndUnboundStepsCleanly() {
        RecordingSink sink = new RecordingSink();
        MacroScheduler scheduler = new MacroScheduler(sink);

        KeyboardMacroConfig config = new KeyboardMacroConfig();
        config.presets.clear();

        MacroPreset preset = new MacroPreset("Sparse Steps");
        preset.triggerKeyName = "key.mouse.4";
        preset.steps.set(0, MacroStep.of("key.keyboard.3", 60, 0));
        preset.steps.set(1, new MacroStep("key.keyboard.9", 500, 0, false)); // disabled
        preset.steps.set(2, MacroStep.empty()); // unbound
        preset.steps.set(3, MacroStep.of("key.mouse.right", 0, 0));
        preset.sanitize();
        config.presets.add(preset);

        sink.currentTimeMs = 0;
        scheduler.onPhysicalKeyPress(config, "key.mouse.4", false, 0L);

        sink.currentTimeMs = 59;
        scheduler.update(59 * MS);
        assertEquals(1, sink.events.stream().filter(e -> e.action().equals("PRESS")).count());

        sink.currentTimeMs = 60;
        scheduler.update(60 * MS);
        List<InputEvent> presses = sink.events.stream().filter(e -> e.action().equals("PRESS")).toList();
        assertEquals(2, presses.size());
        assertEquals("key.keyboard.3", presses.get(0).keyName());
        assertEquals("key.mouse.right", presses.get(1).keyName());
    }

    @Test
    void holdRepeatLoopsWhileHeldAndStopsOnRelease() {
        RecordingSink sink = new RecordingSink();
        MacroScheduler scheduler = new MacroScheduler(sink);

        KeyboardMacroConfig config = new KeyboardMacroConfig();
        config.presets.clear();

        MacroPreset preset = new MacroPreset("Hold Fire");
        preset.triggerKeyName = "key.mouse.5";
        preset.executionMode = MacroExecutionMode.HOLD_REPEAT;
        preset.loopIntervalMs = 50;
        preset.steps.set(0, MacroStep.of("key.keyboard.1", 50, 0));
        preset.steps.set(1, MacroStep.of("key.mouse.left", 0, 0));
        preset.sanitize();
        config.presets.add(preset);

        sink.currentTimeMs = 0;
        scheduler.onPhysicalKeyPress(config, "key.mouse.5", false, 0L);

        // Siklus 1: t=0 ("1"), t=50 ("LMB"); jeda loop 50ms -> Siklus 2: t=100 ("1"), t=150 ("LMB")
        for (long t = 10; t <= 160; t += 10) {
            sink.currentTimeMs = t;
            scheduler.update(t * MS);
        }

        // Lepas tombol trigger pada t = 160 ms
        sink.currentTimeMs = 160;
        scheduler.onPhysicalKeyRelease("key.mouse.5", 160 * MS);

        // Lanjutkan waktu: tidak boleh ada siklus ke-3
        for (long t = 170; t <= 350; t += 10) {
            sink.currentTimeMs = t;
            scheduler.update(t * MS);
        }

        List<InputEvent> presses = sink.events.stream().filter(e -> e.action().equals("PRESS")).toList();
        assertEquals(4, presses.size());
        assertEquals(0, presses.get(0).timeMs());
        assertEquals(50, presses.get(1).timeMs());
        assertEquals(100, presses.get(2).timeMs());
        assertEquals(150, presses.get(3).timeMs());
        assertFalse(scheduler.hasRunningSequence());
    }

    @Test
    void toggleLoopStartsAndStopsOnSecondTriggerAndNotifiesListener() {
        RecordingSink sink = new RecordingSink();
        AtomicInteger startedCount = new AtomicInteger();
        AtomicInteger stoppedCount = new AtomicInteger();

        MacroScheduler scheduler = new MacroScheduler(sink, new MacroScheduler.StatusListener() {
            @Override
            public void onToggleLoopChanged(MacroPreset preset, boolean active) {
                if (active) {
                    startedCount.incrementAndGet();
                } else {
                    stoppedCount.incrementAndGet();
                }
            }
        });

        KeyboardMacroConfig config = new KeyboardMacroConfig();
        config.presets.clear();

        MacroPreset loop = new MacroPreset("AFK Click");
        loop.triggerKeyName = "key.keyboard.g";
        loop.executionMode = MacroExecutionMode.TOGGLE_LOOP;
        loop.loopIntervalMs = 100;
        loop.steps.set(0, MacroStep.of("key.mouse.right", 0, 20));
        loop.sanitize();
        config.presets.add(loop);

        // Tekan pertama -> ON
        sink.currentTimeMs = 0;
        scheduler.onPhysicalKeyPress(config, "key.keyboard.g", false, 0L);
        assertEquals(1, startedCount.get());
        assertEquals(1, scheduler.getActiveStatuses().size());

        sink.currentTimeMs = 100;
        scheduler.update(100 * MS);
        assertEquals(2, sink.events.stream().filter(e -> e.action().equals("PRESS")).count());

        // Tekan kedua -> OFF
        sink.currentTimeMs = 110;
        scheduler.onPhysicalKeyPress(config, "key.keyboard.g", false, 110 * MS);
        assertEquals(1, stoppedCount.get());
        assertFalse(scheduler.hasActiveMacros());

        // Tidak ada eksekusi lanjutan
        sink.currentTimeMs = 500;
        scheduler.update(500 * MS);
        assertEquals(2, sink.events.stream().filter(e -> e.action().equals("PRESS")).count());
    }

    @Test
    void safetyGuardsBlockWhenScreenOpenOrDisabledAndStopAllReleasesKeys() {
        RecordingSink sink = new RecordingSink();
        MacroScheduler scheduler = new MacroScheduler(sink);

        KeyboardMacroConfig config = new KeyboardMacroConfig();
        config.presets.clear();

        MacroPreset preset = new MacroPreset("Guard Test");
        preset.triggerKeyName = "key.keyboard.v";
        preset.steps.set(0, MacroStep.of("key.keyboard.space", 100, 200));
        preset.steps.set(1, MacroStep.of("key.keyboard.1", 0, 50));
        preset.sanitize();
        config.presets.add(preset);

        // Tidak boleh jalan saat GUI/Chat terbuka
        MacroScheduler.TriggerResult blockedByGui = scheduler.onPhysicalKeyPress(config, "key.keyboard.v", true, 0L);
        assertFalse(blockedByGui.triggered());
        assertTrue(sink.events.isEmpty());

        // Tidak boleh jalan saat Master Mod OFF
        config.enabled = false;
        MacroScheduler.TriggerResult blockedByOff = scheduler.onPhysicalKeyPress(config, "key.keyboard.v", false, 0L);
        assertFalse(blockedByOff.triggered());

        // Aktifkan, mulai, lalu Panic Stop di tengah jalan
        config.enabled = true;
        scheduler.onPhysicalKeyPress(config, "key.keyboard.v", false, 0L);
        assertTrue(scheduler.hasActiveMacros());

        assertTrue(scheduler.stopAll());
        assertFalse(scheduler.hasActiveMacros());
        assertEquals(1, sink.releaseAllCount);
    }

    @Test
    void configJsonRoundTripAndConflictDetection(@TempDir Path tempDir) {
        Path file = tempDir.resolve("keyboardmacro.json");

        KeyboardMacroConfig original = new KeyboardMacroConfig();
        original.enabled = true;
        original.showHudIndicator = false;
        original.allowConcurrentPresets = true;
        original.presets.clear();

        MacroPreset p1 = new MacroPreset("Pearl");
        p1.triggerKeyName = "key.mouse.4";
        p1.executionMode = MacroExecutionMode.ONCE;
        p1.steps.set(0, MacroStep.of("key.keyboard.3", 50, 40));
        p1.steps.set(1, MacroStep.of("key.mouse.right", 60, 40));
        p1.steps.set(2, MacroStep.of("key.keyboard.1", 0, 40));
        original.presets.add(p1);

        MacroPreset p2 = original.duplicatePreset(p1);
        assertNotNull(p2);
        assertNotEquals(p1.id, p2.id);
        assertTrue(p2.name.contains("(2)"));

        // Keduanya aktif dengan trigger sama -> konflik terdeteksi
        List<String> conflicts = original.findConflictingPresetNames(p1);
        assertEquals(List.of(p2.name), conflicts);

        original.save(file);
        KeyboardMacroConfig loaded = KeyboardMacroConfig.load(file);

        assertTrue(loaded.enabled);
        assertFalse(loaded.showHudIndicator);
        assertTrue(loaded.allowConcurrentPresets);
        assertEquals(2, loaded.presets.size());
        assertEquals("Pearl", loaded.presets.get(0).name);
        assertEquals("key.mouse.4", loaded.presets.get(0).triggerKeyName);
        assertEquals(MacroPreset.MAX_STEPS, loaded.presets.get(0).steps.size());
        assertEquals("key.keyboard.3", loaded.presets.get(0).steps.get(0).keyName);
        assertEquals(50, loaded.presets.get(0).steps.get(0).delayMs);
        assertEquals(40, loaded.presets.get(0).steps.get(0).holdMs);
    }
}
