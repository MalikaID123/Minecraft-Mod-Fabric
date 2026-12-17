package com.custom.coordshud.config;

import net.minecraft.network.chat.Component;

/**
 * Format tampilan waktu in-game.
 */
public enum TimeFormat {
    HOUR_24("24h"),
    HOUR_12("12h");

    private final String id;

    TimeFormat(String id) {
        this.id = id;
    }

    public String getTranslationKey() {
        return "timeformat.coordshud." + id;
    }

    public Component getDisplayName() {
        return Component.translatable(getTranslationKey());
    }
}
