package com.custom.keyboardmacro.config;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Definisi satu preset Keyboard Macro: nama preset, key trigger, mode eksekusi,
 * dan maksimal 6 langkah key macro dengan jeda (ms) dan durasi tahan (ms).
 */
public class MacroPreset {
    public static final int MAX_STEPS = 6;
    public static final int MAX_NAME_LENGTH = 28;
    public static final int MIN_LOOP_INTERVAL_MS = 0;
    public static final int MAX_LOOP_INTERVAL_MS = 60_000;
    public static final int DEFAULT_LOOP_INTERVAL_MS = 100;

    public String id = UUID.randomUUID().toString();
    public String name = "Preset 1";
    public boolean enabled = true;
    public String triggerKeyName = MacroStep.UNKNOWN_KEY;
    public MacroExecutionMode executionMode = MacroExecutionMode.ONCE;
    public boolean consumeTriggerInput = true;
    public int loopIntervalMs = DEFAULT_LOOP_INTERVAL_MS;
    public List<MacroStep> steps = new ArrayList<>();

    public MacroPreset() {
        ensureStepSlots();
    }

    public MacroPreset(String name) {
        this.name = name;
        ensureStepSlots();
        sanitize();
    }

    public void sanitize() {
        if (id == null || id.isBlank()) {
            id = UUID.randomUUID().toString();
        }
        if (name == null || name.isBlank()) {
            name = "Preset";
        } else {
            name = name.trim();
            if (name.length() > MAX_NAME_LENGTH) {
                name = name.substring(0, MAX_NAME_LENGTH);
            }
        }
        if (triggerKeyName == null || triggerKeyName.isBlank()) {
            triggerKeyName = MacroStep.UNKNOWN_KEY;
        } else {
            triggerKeyName = triggerKeyName.trim();
        }
        if (executionMode == null) {
            executionMode = MacroExecutionMode.ONCE;
        }
        loopIntervalMs = Math.max(MIN_LOOP_INTERVAL_MS, Math.min(MAX_LOOP_INTERVAL_MS, loopIntervalMs));
        ensureStepSlots();
    }

    private void ensureStepSlots() {
        if (steps == null) {
            steps = new ArrayList<>(MAX_STEPS);
        }
        // Potong jika melebihi batas maksimal 6 langkah
        while (steps.size() > MAX_STEPS) {
            steps.remove(steps.size() - 1);
        }
        for (int i = 0; i < steps.size(); i++) {
            MacroStep step = steps.get(i);
            if (step == null) {
                steps.set(i, MacroStep.empty());
            } else {
                step.sanitize();
            }
        }
        // Pastikan selalu tersedia 6 slot rapi untuk editor GUI
        while (steps.size() < MAX_STEPS) {
            steps.add(MacroStep.empty());
        }
    }

    public boolean hasTrigger() {
        return triggerKeyName != null
            && !triggerKeyName.isBlank()
            && !MacroStep.UNKNOWN_KEY.equals(triggerKeyName);
    }

    public void clearTrigger() {
        this.triggerKeyName = MacroStep.UNKNOWN_KEY;
    }

    /**
     * Mengembalikan daftar salinan langkah yang aktif & sudah memiliki key binding (urut 1..6).
     */
    public List<MacroStep> getExecutableSteps() {
        ensureStepSlots();
        List<MacroStep> active = new ArrayList<>(MAX_STEPS);
        for (MacroStep step : steps) {
            if (step != null && step.isExecutable()) {
                active.add(step.copy());
            }
        }
        return active;
    }

    public boolean isRunnable() {
        return enabled && hasTrigger() && !getExecutableSteps().isEmpty();
    }

    /**
     * Total jeda (ms) dari tombol pertama sampai tombol terakhir dalam 1 kali jalan.
     */
    public long computeSequenceSpanMs() {
        List<MacroStep> active = getExecutableSteps();
        if (active.size() <= 1) {
            return 0L;
        }
        long total = 0L;
        for (int i = 0; i < active.size() - 1; i++) {
            total += active.get(i).delayMs;
        }
        return total;
    }

    /**
     * Total durasi 1 siklus lengkap pada mode berulang (termasuk jeda langkah terakhir + loopIntervalMs).
     */
    public long computeCycleDurationMs() {
        List<MacroStep> active = getExecutableSteps();
        if (active.isEmpty()) {
            return 0L;
        }
        long total = 0L;
        for (MacroStep step : active) {
            total += step.delayMs;
        }
        if (executionMode != null && executionMode.isRepeating()) {
            total += loopIntervalMs;
        }
        return total;
    }

    /**
     * True jika terdapat jeda antar langkah yang lebih kecil dari 1 tick Minecraft (50 ms).
     */
    public boolean hasSubTickGap() {
        List<MacroStep> active = getExecutableSteps();
        if (active.size() <= 1) {
            return false;
        }
        for (int i = 0; i < active.size() - 1; i++) {
            if (active.get(i).delayMs < 50) {
                return true;
            }
        }
        return false;
    }

    public MacroPreset copyWithNewId(String newName) {
        MacroPreset clone = new MacroPreset();
        clone.id = UUID.randomUUID().toString();
        clone.name = (newName == null || newName.isBlank()) ? this.name : newName;
        clone.enabled = this.enabled;
        clone.triggerKeyName = this.triggerKeyName;
        clone.executionMode = this.executionMode;
        clone.consumeTriggerInput = this.consumeTriggerInput;
        clone.loopIntervalMs = this.loopIntervalMs;
        clone.steps = new ArrayList<>(MAX_STEPS);
        for (int i = 0; i < MAX_STEPS; i++) {
            MacroStep s = (i < this.steps.size() && this.steps.get(i) != null)
                ? this.steps.get(i).copy()
                : MacroStep.empty();
            clone.steps.add(s);
        }
        clone.sanitize();
        return clone;
    }
}
