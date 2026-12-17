package com.custom.dynamicthirdperson.config;

import net.minecraft.network.chat.Component;

/**
 * Empat preset kamera siap pakai + status CUSTOM saat slider diubah manual.
 */
public enum CameraPreset {
    OVER_SHOULDER(
        "preset.dynamicthirdperson.over_shoulder",
        "preset.dynamicthirdperson.over_shoulder.short",
        CameraMode.SHOULDER_LOCK,
        ShoulderSide.RIGHT,
        3.40f,
        0.70f,
        0.18f,
        0.0f,
        0.55f,
        true,
        1.10f
    ),
    ACTION_RPG(
        "preset.dynamicthirdperson.action_rpg",
        "preset.dynamicthirdperson.action_rpg.short",
        CameraMode.ACTION_RPG,
        ShoulderSide.RIGHT,
        4.50f,
        0.30f,
        0.35f,
        4.0f,
        0.65f,
        true,
        1.25f
    ),
    CINEMATIC(
        "preset.dynamicthirdperson.cinematic",
        "preset.dynamicthirdperson.cinematic.short",
        CameraMode.SHOULDER_LOCK,
        ShoulderSide.RIGHT,
        6.00f,
        0.55f,
        0.45f,
        3.0f,
        0.80f,
        true,
        2.00f
    ),
    VANILLA_PLUS(
        "preset.dynamicthirdperson.vanilla_plus",
        "preset.dynamicthirdperson.vanilla_plus.short",
        CameraMode.SHOULDER_LOCK,
        ShoulderSide.CENTER,
        4.00f,
        0.00f,
        0.00f,
        0.0f,
        0.35f,
        false,
        0.80f
    ),
    CUSTOM(
        "preset.dynamicthirdperson.custom",
        "preset.dynamicthirdperson.custom.short",
        CameraMode.SHOULDER_LOCK,
        ShoulderSide.RIGHT,
        3.40f,
        0.70f,
        0.18f,
        0.0f,
        0.55f,
        true,
        1.10f
    );

    public static final CameraPreset[] SELECTABLE = {
        OVER_SHOULDER, ACTION_RPG, CINEMATIC, VANILLA_PLUS
    };

    private final String translationKey;
    private final String shortTranslationKey;
    private final CameraMode mode;
    private final ShoulderSide shoulderSide;
    private final float distance;
    private final float shoulderOffset;
    private final float verticalOffset;
    private final float pitchOffset;
    private final float smoothness;
    private final boolean speedPullback;
    private final float speedBonus;

    CameraPreset(
        String translationKey,
        String shortTranslationKey,
        CameraMode mode,
        ShoulderSide shoulderSide,
        float distance,
        float shoulderOffset,
        float verticalOffset,
        float pitchOffset,
        float smoothness,
        boolean speedPullback,
        float speedBonus
    ) {
        this.translationKey = translationKey;
        this.shortTranslationKey = shortTranslationKey;
        this.mode = mode;
        this.shoulderSide = shoulderSide;
        this.distance = distance;
        this.shoulderOffset = shoulderOffset;
        this.verticalOffset = verticalOffset;
        this.pitchOffset = pitchOffset;
        this.smoothness = smoothness;
        this.speedPullback = speedPullback;
        this.speedBonus = speedBonus;
    }

    public CameraMode mode() {
        return mode;
    }

    public ShoulderSide shoulderSide() {
        return shoulderSide;
    }

    public float distance() {
        return distance;
    }

    public float shoulderOffset() {
        return shoulderOffset;
    }

    public float verticalOffset() {
        return verticalOffset;
    }

    public float pitchOffset() {
        return pitchOffset;
    }

    public float smoothness() {
        return smoothness;
    }

    public boolean speedPullback() {
        return speedPullback;
    }

    public float speedBonus() {
        return speedBonus;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }

    public Component getShortDisplayName() {
        return Component.translatable(shortTranslationKey);
    }
}
