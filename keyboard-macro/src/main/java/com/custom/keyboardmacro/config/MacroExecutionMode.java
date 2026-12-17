package com.custom.keyboardmacro.config;

import net.minecraft.network.chat.Component;

/**
 * Mode eksekusi untuk sebuah preset macro.
 */
public enum MacroExecutionMode {
    ONCE("mode.keyboardmacro.once", "mode.keyboardmacro.once.short"),
    HOLD_REPEAT("mode.keyboardmacro.hold_repeat", "mode.keyboardmacro.hold_repeat.short"),
    TOGGLE_LOOP("mode.keyboardmacro.toggle_loop", "mode.keyboardmacro.toggle_loop.short");

    private final String displayKey;
    private final String shortKey;

    MacroExecutionMode(String displayKey, String shortKey) {
        this.displayKey = displayKey;
        this.shortKey = shortKey;
    }

    public Component getDisplayName() {
        return Component.translatable(displayKey);
    }

    public Component getShortDisplayName() {
        return Component.translatable(shortKey);
    }

    public boolean isRepeating() {
        return this == HOLD_REPEAT || this == TOGGLE_LOOP;
    }
}
