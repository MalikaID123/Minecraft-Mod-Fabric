package com.custom.keyboardmacro.config;

/**
 * Satu langkah tombol (keyboard atau mouse) di dalam urutan preset macro.
 */
public class MacroStep {
    public static final String UNKNOWN_KEY = "key.keyboard.unknown";
    public static final int MIN_DELAY_MS = 0;
    public static final int MAX_DELAY_MS = 60_000;
    public static final int DEFAULT_DELAY_MS = 50;

    public static final int MIN_HOLD_MS = 0;
    public static final int MAX_HOLD_MS = 10_000;
    public static final int DEFAULT_HOLD_MS = 50;

    /** Nama key standar Minecraft (InputConstants.Key.getName()), mis. "key.keyboard.1" atau "key.mouse.right". */
    public String keyName = UNKNOWN_KEY;

    /** Jeda dalam milidetik SETELAH tombol ini ditekan sebelum lanjut ke langkah berikutnya. */
    public int delayMs = DEFAULT_DELAY_MS;

    /** Durasi tombol ditahan dalam milidetik sebelum dilepas (0 = tap instan, 50 = ~1 tick Minecraft). */
    public int holdMs = DEFAULT_HOLD_MS;

    /** Apakah langkah ini diaktifkan. */
    public boolean enabled = true;

    public MacroStep() {
    }

    public MacroStep(String keyName, int delayMs, int holdMs, boolean enabled) {
        this.keyName = keyName;
        this.delayMs = delayMs;
        this.holdMs = holdMs;
        this.enabled = enabled;
        sanitize();
    }

    public static MacroStep empty() {
        return new MacroStep(UNKNOWN_KEY, DEFAULT_DELAY_MS, DEFAULT_HOLD_MS, true);
    }

    public static MacroStep of(String keyName, int delayMs) {
        return new MacroStep(keyName, delayMs, DEFAULT_HOLD_MS, true);
    }

    public static MacroStep of(String keyName, int delayMs, int holdMs) {
        return new MacroStep(keyName, delayMs, holdMs, true);
    }

    public void sanitize() {
        if (keyName == null || keyName.isBlank()) {
            keyName = UNKNOWN_KEY;
        } else {
            keyName = keyName.trim();
        }
        delayMs = clamp(delayMs, MIN_DELAY_MS, MAX_DELAY_MS);
        holdMs = clamp(holdMs, MIN_HOLD_MS, MAX_HOLD_MS);
    }

    public boolean isBound() {
        return keyName != null && !keyName.isBlank() && !UNKNOWN_KEY.equals(keyName);
    }

    public boolean isExecutable() {
        return enabled && isBound();
    }

    public void clearBinding() {
        this.keyName = UNKNOWN_KEY;
    }

    public MacroStep copy() {
        return new MacroStep(this.keyName, this.delayMs, this.holdMs, this.enabled);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
