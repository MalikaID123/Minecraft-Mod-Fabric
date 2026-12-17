package com.custom.dynamicthirdperson.camera;

import com.custom.dynamicthirdperson.config.DynamicCameraConfig;
import com.custom.dynamicthirdperson.config.ShoulderSide;

/**
 * Kumpulan fungsi matematika murni untuk pergerakan kamera dinamis,
 * interpolasi eksponensial bebas-FPS, zoom kontekstual, proyeksi crosshair,
 * dan transparansi karakter dekat tembok.
 */
public final class CameraMath {
    private static final float MAX_DELTA_SECONDS = 0.25f;

    private CameraMath() {
    }

    public static float clamp(float value, float min, float max) {
        if (Float.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Membungkus sudut derajat ke rentang (-180, 180].
     */
    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        }
        if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }

    /**
     * Menghitung faktor blend eksponensial (0..1) yang independen dari frame rate.
     * smoothness = 0 -> instan (1.0), smoothness tinggi -> transisi lebih lembut.
     */
    public static float computeSmoothFactor(float smoothness, float deltaSeconds) {
        float clampedSmooth = clamp(smoothness, 0.0f, DynamicCameraConfig.MAX_SMOOTHNESS);
        if (clampedSmooth <= 0.001f) {
            return 1.0f;
        }
        if (deltaSeconds <= 0.0f) {
            return 0.0f;
        }
        float dt = Math.min(deltaSeconds, MAX_DELTA_SECONDS);
        float inv = 1.0f - clampedSmooth;
        // Saat smoothness 0.55 -> rate ~11.5/s; saat 0.80 -> rate ~4.7/s; saat 0.92 -> rate ~3.27/s
        float rate = 3.0f + inv * inv * 42.0f;
        return clamp(1.0f - (float) Math.exp(-rate * dt), 0.0f, 1.0f);
    }

    /**
     * Interpolasi skalar eksponensial bebas-FPS menuju nilai target.
     */
    public static float smoothApproach(float current, float target, float smoothness, float deltaSeconds) {
        float alpha = computeSmoothFactor(smoothness, deltaSeconds);
        float next = current + (target - current) * alpha;
        if (Math.abs(target - next) < 1e-4f) {
            return target;
        }
        return next;
    }

    /**
     * Interpolasi sudut derajat terpendek bebas loncatan -180/+180.
     */
    public static float smoothAngleDegrees(float currentDeg, float targetDeg, float smoothness, float deltaSeconds) {
        float alpha = computeSmoothFactor(smoothness, deltaSeconds);
        float delta = wrapDegrees(targetDeg - currentDeg);
        if (Math.abs(delta) < 1e-3f) {
            return wrapDegrees(targetDeg);
        }
        return wrapDegrees(currentDeg + delta * alpha);
    }

    /**
     * Menghitung offset bahu efektif pada sumbu X lokal kamera (+kanan, -kiri).
     */
    public static float computeEffectiveShoulderX(
        float shoulderOffsetAmount,
        ShoulderSide side,
        boolean mirroredFrontView
    ) {
        if (side == null || side == ShoulderSide.CENTER) {
            return 0.0f;
        }
        float signed = Math.max(0.0f, shoulderOffsetAmount) * side.multiplier();
        return mirroredFrontView ? -signed : signed;
    }

    /**
     * Menghitung jarak kamera target sesuai aktivitas player (Aiming, Elytra, Riding, Sprinting).
     */
    public static float computeSituationalDistance(
        float baseDistance,
        boolean aiming,
        boolean fallFlying,
        boolean passenger,
        boolean sprinting,
        boolean dynamicAimZoom,
        float aimZoomMultiplier,
        boolean dynamicSpeedPullback,
        float speedPullbackBonus
    ) {
        float target = clamp(baseDistance, DynamicCameraConfig.MIN_DISTANCE, DynamicCameraConfig.MAX_DISTANCE);

        if (dynamicAimZoom && aiming) {
            float mult = clamp(
                aimZoomMultiplier,
                DynamicCameraConfig.MIN_AIM_MULTIPLIER,
                DynamicCameraConfig.MAX_AIM_MULTIPLIER
            );
            return clamp(target * mult, 0.85f, DynamicCameraConfig.MAX_DISTANCE);
        }

        if (dynamicSpeedPullback && speedPullbackBonus > 0.0f) {
            if (fallFlying) {
                target += speedPullbackBonus * 1.60f;
            } else if (passenger) {
                target += speedPullbackBonus * 1.15f;
            } else if (sprinting) {
                target += speedPullbackBonus;
            }
        }

        return clamp(target, DynamicCameraConfig.MIN_DISTANCE, DynamicCameraConfig.MAX_DISTANCE + 3.0f);
    }

    /**
     * Menghitung nilai alpha [0.0 .. 1.0] karakter lokal ketika kamera terdesak mendekati kepala.
     * Menggunakan kurva smoothstep agar pemudaran tampak sangat halus.
     */
    public static float computePlayerFadeAlpha(
        float actualCameraDistance,
        float fadeStartDistance,
        float minHideDistance
    ) {
        float minD = Math.max(0.15f, minHideDistance);
        float maxD = Math.max(minD + 0.15f, fadeStartDistance);
        if (actualCameraDistance >= maxD) {
            return 1.0f;
        }
        if (actualCameraDistance <= minD) {
            return 0.0f;
        }
        float t = (actualCameraDistance - minD) / (maxD - minD);
        return t * t * (3.0f - 2.0f * t);
    }

    /**
     * Menghitung sudut hadap gerak (yaw derajat) karakter untuk mode 360° Action-RPG
     * berdasarkan arah kamera dan input impuls WASD Minecraft (forward: +W/-S, left: +A/-D).
     */
    public static float computeRpgMovementYaw(float cameraYaw, float forwardImpulse, float leftImpulse) {
        if (Math.abs(forwardImpulse) < 1e-4f && Math.abs(leftImpulse) < 1e-4f) {
            return wrapDegrees(cameraYaw);
        }
        float offsetDeg = (float) Math.toDegrees(Math.atan2(-leftImpulse, forwardImpulse));
        return wrapDegrees(cameraYaw + offsetDeg);
    }

    /**
     * Mengonversi koordinat X Normalized Device Coordinates [-1..1] menjadi piksel GUI dengan margin aman.
     */
    public static float ndcToGuiX(double ndcX, int guiWidth, int marginPx) {
        float raw = (float) ((ndcX + 1.0) * 0.5 * guiWidth);
        float min = Math.min(marginPx, guiWidth * 0.5f);
        float max = Math.max(min, guiWidth - marginPx);
        return clamp(raw, min, max);
    }

    /**
     * Mengonversi koordinat Y Normalized Device Coordinates [-1..1] (+1 atas, -1 bawah)
     * menjadi piksel GUI (0 atas, guiHeight bawah) dengan margin aman.
     */
    public static float ndcToGuiY(double ndcY, int guiHeight, int marginPx) {
        float raw = (float) ((1.0 - ndcY) * 0.5 * guiHeight);
        float min = Math.min(marginPx, guiHeight * 0.5f);
        float max = Math.max(min, guiHeight - marginPx);
        return clamp(raw, min, max);
    }
}
