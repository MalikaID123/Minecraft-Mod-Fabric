package com.custom.chibiplayer.config;

import net.minecraft.network.chat.Component;

/**
 * Preset proporsi karakter Chibi.
 * Seluruh preset mempertahankan telapak kaki menapak tepat di y = 24.0 (model-space)
 * dan tidak mengubah hitbox ataupun eye-height player.
 */
public enum ChibiPreset {
    CLASSIC("preset.chibiplayer.classic", "preset.chibiplayer.short.classic", 0.75f, 0.50f, 0.50f, 1.00f),
    KAWAII("preset.chibiplayer.kawaii", "preset.chibiplayer.short.kawaii", 0.85f, 0.45f, 0.35f, 1.00f),
    POCKET("preset.chibiplayer.pocket", "preset.chibiplayer.short.pocket", 0.55f, 0.35f, 0.35f, 1.00f),
    MINI("preset.chibiplayer.mini", "preset.chibiplayer.short.mini", 0.70f, 0.62f, 0.58f, 1.00f),
    CUSTOM("preset.chibiplayer.custom", "preset.chibiplayer.short.custom", 0.75f, 0.50f, 0.50f, 1.00f);

    public static final ChibiPreset[] SELECTABLE = {CLASSIC, KAWAII, POCKET, MINI};

    private static final float EPSILON = 0.005f;

    private final String translationKey;
    private final String shortTranslationKey;
    private final float headScale;
    private final float bodyScale;
    private final float legScaleY;
    private final float overallScale;

    ChibiPreset(
        String translationKey,
        String shortTranslationKey,
        float headScale,
        float bodyScale,
        float legScaleY,
        float overallScale
    ) {
        this.translationKey = translationKey;
        this.shortTranslationKey = shortTranslationKey;
        this.headScale = headScale;
        this.bodyScale = bodyScale;
        this.legScaleY = legScaleY;
        this.overallScale = overallScale;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }

    public Component getShortDisplayName() {
        return Component.translatable(shortTranslationKey);
    }

    public float getHeadScale() {
        return headScale;
    }

    public float getBodyScale() {
        return bodyScale;
    }

    public float getLegScaleY() {
        return legScaleY;
    }

    public float getOverallScale() {
        return overallScale;
    }

    public boolean matches(float headScale, float bodyScale, float legScaleY, float overallScale) {
        if (this == CUSTOM) {
            return false;
        }
        return Math.abs(this.headScale - headScale) < EPSILON
            && Math.abs(this.bodyScale - bodyScale) < EPSILON
            && Math.abs(this.legScaleY - legScaleY) < EPSILON
            && Math.abs(this.overallScale - overallScale) < EPSILON;
    }

    public static ChibiPreset detect(float headScale, float bodyScale, float legScaleY, float overallScale) {
        for (ChibiPreset preset : SELECTABLE) {
            if (preset.matches(headScale, bodyScale, legScaleY, overallScale)) {
                return preset;
            }
        }
        return CUSTOM;
    }
}
