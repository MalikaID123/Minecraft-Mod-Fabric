package com.custom.chibiplayer.config;

import net.minecraft.network.chat.Component;

/**
 * Menentukan player mana yang dirender dengan model Chibi di sisi client.
 */
public enum ChibiTargetMode {
    ALL_PLAYERS("target.chibiplayer.all_players"),
    SELF_ONLY("target.chibiplayer.self_only");

    private final String translationKey;

    ChibiTargetMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }
}
