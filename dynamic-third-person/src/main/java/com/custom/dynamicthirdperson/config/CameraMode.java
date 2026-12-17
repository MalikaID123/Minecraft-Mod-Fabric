package com.custom.dynamicthirdperson.config;

import net.minecraft.network.chat.Component;

/**
 * Mode pergerakan dan rotasi kamera orang ketiga.
 */
public enum CameraMode {
    SHOULDER_LOCK("option.dynamicthirdperson.mode.shoulder_lock"),
    ACTION_RPG("option.dynamicthirdperson.mode.action_rpg");

    private final String translationKey;

    CameraMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }
}
