package com.custom.keyboardmacro.engine;

import com.custom.keyboardmacro.config.KeyboardMacroConfig;
import com.custom.keyboardmacro.config.MacroExecutionMode;
import com.custom.keyboardmacro.config.MacroPreset;
import com.custom.keyboardmacro.config.MacroStep;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * State machine penjadwalan macro presisi milidetik berbasis System.nanoTime().
 * Sepenuhnya terpisah dari class runtime Minecraft agar dapat diuji deterministik lewat JUnit.
 */
public class MacroScheduler {
    private static final long NANOS_PER_MS = 1_000_000L;
    private static final int MAX_STEPS_PER_UPDATE_PASS = 24;

    public interface StatusListener {
        default void onToggleLoopChanged(MacroPreset preset, boolean active) {
        }

        default void onAllStopped() {
        }
    }

    public record ActiveMacroStatus(
        String presetId,
        String presetName,
        MacroExecutionMode mode,
        int currentStep,
        int totalSteps
    ) {
    }

    public record TriggerResult(boolean triggered, boolean consumeInput) {
        public static final TriggerResult NONE = new TriggerResult(false, false);
    }

    private final MacroInputSink sink;
    private final StatusListener listener;

    /** Preset yang sedang berjalan, di-key oleh preset.id (menjaga urutan eksekusi). */
    private final Map<String, RunningMacro> runningMacros = new LinkedHashMap<>();

    /** Tombol virtual yang sedang dalam durasi hold dan menunggu waktu rilis. */
    private final List<ActiveKeyHold> activeHolds = new ArrayList<>();

    public MacroScheduler(MacroInputSink sink) {
        this(sink, new StatusListener() {});
    }

    public MacroScheduler(MacroInputSink sink, StatusListener listener) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.listener = listener != null ? listener : new StatusListener() {};
    }

    /**
     * Dipanggil saat tombol fisik (keyboard atau mouse) ditekan.
     */
    public TriggerResult onPhysicalKeyPress(
        KeyboardMacroConfig config,
        String keyName,
        boolean screenOpen,
        long nowNanos
    ) {
        if (config == null || !config.enabled || screenOpen || keyName == null || MacroStep.UNKNOWN_KEY.equals(keyName)) {
            return TriggerResult.NONE;
        }

        List<MacroPreset> matched = findMatchingPresets(config, keyName);
        if (matched.isEmpty()) {
            return TriggerResult.NONE;
        }

        boolean anyTriggered = false;
        boolean anyConsumed = false;

        for (MacroPreset preset : matched) {
            List<MacroStep> executableSteps = preset.getExecutableSteps();
            if (executableSteps.isEmpty()) {
                continue;
            }

            anyTriggered = true;
            if (preset.consumeTriggerInput) {
                anyConsumed = true;
            }

            MacroExecutionMode mode = preset.executionMode != null ? preset.executionMode : MacroExecutionMode.ONCE;
            RunningMacro existing = runningMacros.get(preset.id);

            switch (mode) {
                case TOGGLE_LOOP -> {
                    if (existing != null) {
                        cancelPresetInternal(preset.id);
                        listener.onToggleLoopChanged(preset, false);
                    } else {
                        if (!config.allowConcurrentPresets) {
                            stopOtherPresets(preset.id);
                        }
                        startPreset(preset, executableSteps, nowNanos);
                        listener.onToggleLoopChanged(preset, true);
                    }
                }
                case HOLD_REPEAT -> {
                    if (existing == null) {
                        if (!config.allowConcurrentPresets) {
                            stopOtherPresets(preset.id);
                        }
                        startPreset(preset, executableSteps, nowNanos);
                    } else {
                        existing.triggerHeld = true;
                    }
                }
                case ONCE -> {
                    if (existing == null) {
                        if (!config.allowConcurrentPresets) {
                            stopOtherPresets(preset.id);
                        }
                        startPreset(preset, executableSteps, nowNanos);
                    }
                }
            }
        }

        if (anyTriggered) {
            // Jalankan langkah pertama langsung tanpa menunggu frame berikutnya
            update(nowNanos);
        }

        return new TriggerResult(anyTriggered, anyConsumed);
    }

    /**
     * Dipanggil saat tombol fisik (keyboard atau mouse) dilepas.
     */
    public void onPhysicalKeyRelease(String keyName, long nowNanos) {
        if (keyName == null || MacroStep.UNKNOWN_KEY.equals(keyName) || runningMacros.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<String, RunningMacro>> it = runningMacros.entrySet().iterator();
        while (it.hasNext()) {
            RunningMacro running = it.next().getValue();
            if (running.mode == MacroExecutionMode.HOLD_REPEAT && keyName.equals(running.triggerKeyName)) {
                running.triggerHeld = false;
                it.remove();
            }
        }
        processExpiredHolds(nowNanos);
    }

    /**
     * Evaluasi timer milidetik: dipanggil tiap frame render dan di awal client tick.
     */
    public void update(long nowNanos) {
        processExpiredHolds(nowNanos);

        if (runningMacros.isEmpty()) {
            return;
        }

        List<String> finishedIds = new ArrayList<>();

        for (RunningMacro running : runningMacros.values()) {
            int stepsExecutedThisPass = 0;
            boolean cycleCompletedThisPass = false;

            while (stepsExecutedThisPass < MAX_STEPS_PER_UPDATE_PASS && nowNanos >= running.nextStepAtNanos) {
                if (running.nextStepIndex >= running.steps.size()) {
                    if (running.shouldContinueLooping()) {
                        running.nextStepIndex = 0;
                        if (cycleCompletedThisPass) {
                            // Pengaman anti-freeze jika seluruh delay & loopInterval diset 0 ms
                            running.nextStepAtNanos = Math.max(running.nextStepAtNanos, nowNanos + NANOS_PER_MS);
                            break;
                        }
                    } else {
                        finishedIds.add(running.presetId);
                        break;
                    }
                }

                MacroStep step = running.steps.get(running.nextStepIndex);
                executeStep(running, step, nowNanos);
                running.lastExecutedStepNumber = running.nextStepIndex + 1;
                running.nextStepIndex++;
                stepsExecutedThisPass++;

                boolean isLastStepInCycle = (running.nextStepIndex >= running.steps.size());
                if (isLastStepInCycle) {
                    if (running.shouldContinueLooping()) {
                        long cycleGapMs = (long) step.delayMs + (long) running.loopIntervalMs;
                        long effectiveGapMs = Math.max(1L, cycleGapMs);
                        running.nextStepAtNanos = nowNanos + effectiveGapMs * NANOS_PER_MS;
                        running.nextStepIndex = 0;
                        cycleCompletedThisPass = true;
                        break;
                    } else {
                        finishedIds.add(running.presetId);
                        break;
                    }
                } else {
                    running.nextStepAtNanos = nowNanos + ((long) step.delayMs) * NANOS_PER_MS;
                }
            }
        }

        for (String id : finishedIds) {
            runningMacros.remove(id);
        }
    }

    /**
     * Dipanggil setiap 1 client tick (50ms) untuk mencatat bahwa tombol yang sedang ditahan
     * sudah sempat terbaca oleh tick game.
     */
    public void onClientTick() {
        for (ActiveKeyHold hold : activeHolds) {
            if (hold.minTicksRemaining > 0) {
                hold.minTicksRemaining--;
            }
        }
    }

    /**
     * Menghentikan semua macro aktif dan langsung melepas seluruh tombol virtual.
     */
    public boolean stopAll() {
        boolean hadActivity = !runningMacros.isEmpty() || !activeHolds.isEmpty();
        runningMacros.clear();
        activeHolds.clear();
        sink.releaseAllVirtualKeys();
        if (hadActivity) {
            listener.onAllStopped();
        }
        return hadActivity;
    }

    public boolean hasActiveMacros() {
        return !runningMacros.isEmpty() || !activeHolds.isEmpty();
    }

    public boolean hasRunningSequence() {
        return !runningMacros.isEmpty();
    }

    public List<ActiveMacroStatus> getActiveStatuses() {
        if (runningMacros.isEmpty()) {
            return List.of();
        }
        List<ActiveMacroStatus> statuses = new ArrayList<>(runningMacros.size());
        for (RunningMacro running : runningMacros.values()) {
            int shownStep = Math.max(1, Math.min(running.lastExecutedStepNumber, running.steps.size()));
            statuses.add(new ActiveMacroStatus(
                running.presetId,
                running.presetName,
                running.mode,
                shownStep,
                running.steps.size()
            ));
        }
        return statuses;
    }

    private void startPreset(MacroPreset preset, List<MacroStep> steps, long nowNanos) {
        RunningMacro running = new RunningMacro(
            preset.id,
            preset.name,
            preset.triggerKeyName,
            preset.executionMode != null ? preset.executionMode : MacroExecutionMode.ONCE,
            preset.loopIntervalMs,
            steps,
            nowNanos
        );
        runningMacros.put(preset.id, running);
    }

    private void executeStep(RunningMacro running, MacroStep step, long nowNanos) {
        sink.pressKey(step.keyName);
        if (step.holdMs <= 0) {
            sink.releaseKey(step.keyName);
        } else {
            long releaseAt = nowNanos + ((long) step.holdMs) * NANOS_PER_MS;
            // Untuk hold >= 30ms, pastikan minimal 1 tick sempat mengamati tombol ditekan bila tidak segera rilis
            int minTicks = (step.holdMs >= 30) ? 1 : 0;
            activeHolds.add(new ActiveKeyHold(running.presetId, step.keyName, releaseAt, minTicks));
        }
    }

    private void processExpiredHolds(long nowNanos) {
        if (activeHolds.isEmpty()) {
            return;
        }
        Iterator<ActiveKeyHold> it = activeHolds.iterator();
        while (it.hasNext()) {
            ActiveKeyHold hold = it.next();
            boolean tickReady = hold.minTicksRemaining <= 0
                || nowNanos >= hold.releaseAtNanos + 60L * NANOS_PER_MS;
            if (nowNanos >= hold.releaseAtNanos && tickReady) {
                sink.releaseKey(hold.keyName);
                it.remove();
            }
        }
    }

    private void cancelPresetInternal(String presetId) {
        runningMacros.remove(presetId);
        releaseHoldsForPreset(presetId);
    }

    private void stopOtherPresets(String keepPresetId) {
        List<String> toStop = new ArrayList<>();
        for (String id : runningMacros.keySet()) {
            if (!Objects.equals(id, keepPresetId)) {
                toStop.add(id);
            }
        }
        for (String id : toStop) {
            cancelPresetInternal(id);
        }
    }

    private void releaseHoldsForPreset(String presetId) {
        Iterator<ActiveKeyHold> it = activeHolds.iterator();
        while (it.hasNext()) {
            ActiveKeyHold hold = it.next();
            if (Objects.equals(hold.presetId, presetId)) {
                sink.releaseKey(hold.keyName);
                it.remove();
            }
        }
    }

    private static List<MacroPreset> findMatchingPresets(KeyboardMacroConfig config, String keyName) {
        List<MacroPreset> matched = new ArrayList<>();
        if (config.presets == null) {
            return matched;
        }
        for (MacroPreset preset : config.presets) {
            if (preset != null && preset.enabled && keyName.equals(preset.triggerKeyName)) {
                matched.add(preset);
            }
        }
        return matched;
    }

    private static final class RunningMacro {
        final String presetId;
        final String presetName;
        final String triggerKeyName;
        final MacroExecutionMode mode;
        final int loopIntervalMs;
        final List<MacroStep> steps;

        int nextStepIndex = 0;
        int lastExecutedStepNumber = 1;
        long nextStepAtNanos;
        boolean triggerHeld = true;

        RunningMacro(
            String presetId,
            String presetName,
            String triggerKeyName,
            MacroExecutionMode mode,
            int loopIntervalMs,
            List<MacroStep> steps,
            long startNanos
        ) {
            this.presetId = presetId;
            this.presetName = presetName;
            this.triggerKeyName = triggerKeyName;
            this.mode = mode;
            this.loopIntervalMs = Math.max(0, loopIntervalMs);
            this.steps = steps;
            this.nextStepAtNanos = startNanos;
        }

        boolean shouldContinueLooping() {
            return mode == MacroExecutionMode.TOGGLE_LOOP
                || (mode == MacroExecutionMode.HOLD_REPEAT && triggerHeld);
        }
    }

    private static final class ActiveKeyHold {
        final String presetId;
        final String keyName;
        final long releaseAtNanos;
        int minTicksRemaining;

        ActiveKeyHold(String presetId, String keyName, long releaseAtNanos, int minTicksRemaining) {
            this.presetId = presetId;
            this.keyName = keyName;
            this.releaseAtNanos = releaseAtNanos;
            this.minTicksRemaining = minTicksRemaining;
        }
    }
}
