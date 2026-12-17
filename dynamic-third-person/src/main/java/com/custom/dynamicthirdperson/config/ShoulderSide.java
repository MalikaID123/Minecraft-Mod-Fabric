package com.custom.dynamicthirdperson.config;

import net.minecraft.network.chat.Component;

/**
 * Sisi bahu kamera orang ketiga (Kanan, Kiri, atau Tengah).
 */
public enum ShoulderSide {
    RIGHT("option.dynamicthirdperson.shoulder.right", 1.0f),
    LEFT("option.dynamicthirdperson.shoulder.left", -1.0f),
    CENTER("option.dynamicthirdperson.shoulder.center", 0.0f);

    private final String translationKey;
    private final float multiplier;

    ShoulderSide(String translationKey, float multiplier) {
        this.translationKey = translationKey;
        this.multiplier = multiplier;
    }

    public float multiplier() {
        return multiplier;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }

    public ShoulderSide next() {
        return switch (this) {
            case RIGHT -> LEFT;
            case LEFT -> CENTER;
            case CENTER -> RIGHT;
        };
    }
}
