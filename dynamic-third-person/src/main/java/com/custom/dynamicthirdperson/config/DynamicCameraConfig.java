package com.custom.dynamicthirdperson.config;

import com.custom.dynamicthirdperson.camera.CameraMath;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Konfigurasi persisten Dynamic Third Person (JSON).
 */
public class DynamicCameraConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("DynamicThirdPerson");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "dynamicthirdperson.json";

    public static final float MIN_DISTANCE = 1.00f;
    public static final float MAX_DISTANCE = 12.00f;

    public static final float MIN_SHOULDER_OFFSET = 0.00f;
    public static final float MAX_SHOULDER_OFFSET = 2.50f;

    public static final float MIN_VERTICAL_OFFSET = -1.50f;
    public static final float MAX_VERTICAL_OFFSET = 2.00f;

    public static final float MIN_PITCH_OFFSET = -20.0f;
    public static final float MAX_PITCH_OFFSET = 25.0f;

    public static final float MIN_SMOOTHNESS = 0.00f;
    public static final float MAX_SMOOTHNESS = 0.92f;

    public static final float MIN_AIM_MULTIPLIER = 0.25f;
    public static final float MAX_AIM_MULTIPLIER = 0.90f;

    public static final float MIN_SPEED_BONUS = 0.00f;
    public static final float MAX_SPEED_BONUS = 4.00f;

    public static final float MIN_FADE_START = 0.60f;
    public static final float MAX_FADE_START = 3.00f;

    public static final float FADE_MIN_HIDE_DISTANCE = 0.42f;

    // Master & Mode
    public boolean enabled = true;
    public boolean showToggleNotice = true;
    public CameraPreset preset = CameraPreset.OVER_SHOULDER;
    public CameraMode cameraMode = CameraMode.SHOULDER_LOCK;
    public ShoulderSide shoulderSide = ShoulderSide.RIGHT;

    // Core Camera Control Sliders
    public float cameraDistance = 3.40f;
    public float shoulderOffsetAmount = 0.70f;
    public float verticalOffsetY = 0.18f;
    public float pitchOffset = 0.0f;
    public float cameraSmoothness = 0.55f;

    // Situational Dynamic Zoom
    public boolean dynamicAimZoom = true;
    public float aimZoomMultiplier = 0.55f;
    public boolean dynamicSpeedPullback = true;
    public float speedPullbackBonus = 1.10f;

    // Crosshair & Close-Wall Fade
    public CrosshairMode crosshairMode = CrosshairMode.DYNAMIC;
    public boolean hideCrosshairInFrontView = true;
    public boolean playerFadeWhenClose = true;
    public float fadeStartDistance = 1.35f;

    // Smart Auto-Perspective & RPG Head / Elytra Behavior
    public boolean autoThirdPersonOnMount = true;
    public boolean autoThirdPersonOnElytra = true;
    public boolean autoFirstPersonInTightSpace = false;
    public boolean rpgLevelHeadOnWalk = true;
    public boolean rpgAllowDuringElytra = false;

    public void sanitize() {
        if (preset == null) {
            preset = CameraPreset.OVER_SHOULDER;
        }
        if (cameraMode == null) {
            cameraMode = CameraMode.SHOULDER_LOCK;
        }
        if (shoulderSide == null) {
            shoulderSide = ShoulderSide.RIGHT;
        }
        if (crosshairMode == null) {
            crosshairMode = CrosshairMode.DYNAMIC;
        }

        cameraDistance = round2(CameraMath.clamp(cameraDistance, MIN_DISTANCE, MAX_DISTANCE));
        shoulderOffsetAmount = round2(CameraMath.clamp(shoulderOffsetAmount, MIN_SHOULDER_OFFSET, MAX_SHOULDER_OFFSET));
        verticalOffsetY = round2(CameraMath.clamp(verticalOffsetY, MIN_VERTICAL_OFFSET, MAX_VERTICAL_OFFSET));
        pitchOffset = round1(CameraMath.clamp(pitchOffset, MIN_PITCH_OFFSET, MAX_PITCH_OFFSET));
        cameraSmoothness = round2(CameraMath.clamp(cameraSmoothness, MIN_SMOOTHNESS, MAX_SMOOTHNESS));
        aimZoomMultiplier = round2(CameraMath.clamp(aimZoomMultiplier, MIN_AIM_MULTIPLIER, MAX_AIM_MULTIPLIER));
        speedPullbackBonus = round2(CameraMath.clamp(speedPullbackBonus, MIN_SPEED_BONUS, MAX_SPEED_BONUS));
        fadeStartDistance = round2(CameraMath.clamp(fadeStartDistance, MIN_FADE_START, MAX_FADE_START));
    }

    public void applyPreset(CameraPreset targetPreset) {
        if (targetPreset == null || targetPreset == CameraPreset.CUSTOM) {
            return;
        }
        this.preset = targetPreset;
        this.cameraMode = targetPreset.mode();
        this.shoulderSide = targetPreset.shoulderSide();
        this.cameraDistance = targetPreset.distance();
        this.shoulderOffsetAmount = targetPreset.shoulderOffset();
        this.verticalOffsetY = targetPreset.verticalOffset();
        this.pitchOffset = targetPreset.pitchOffset();
        this.cameraSmoothness = targetPreset.smoothness();
        this.dynamicSpeedPullback = targetPreset.speedPullback();
        this.speedPullbackBonus = targetPreset.speedBonus();
        sanitize();
    }

    public void syncPresetFromValues() {
        sanitize();
        for (CameraPreset candidate : CameraPreset.SELECTABLE) {
            if (matchesPreset(candidate)) {
                this.preset = candidate;
                return;
            }
        }
        this.preset = CameraPreset.CUSTOM;
    }

    private boolean matchesPreset(CameraPreset candidate) {
        return this.cameraMode == candidate.mode()
            && this.shoulderSide == candidate.shoulderSide()
            && Math.abs(this.cameraDistance - candidate.distance()) < 0.02f
            && Math.abs(this.shoulderOffsetAmount - candidate.shoulderOffset()) < 0.02f
            && Math.abs(this.verticalOffsetY - candidate.verticalOffset()) < 0.02f
            && Math.abs(this.pitchOffset - candidate.pitchOffset()) < 0.15f
            && Math.abs(this.cameraSmoothness - candidate.smoothness()) < 0.02f;
    }

    public void resetToDefaults() {
        DynamicCameraConfig defaults = new DynamicCameraConfig();
        this.enabled = defaults.enabled;
        this.showToggleNotice = defaults.showToggleNotice;
        this.preset = defaults.preset;
        this.cameraMode = defaults.cameraMode;
        this.shoulderSide = defaults.shoulderSide;
        this.cameraDistance = defaults.cameraDistance;
        this.shoulderOffsetAmount = defaults.shoulderOffsetAmount;
        this.verticalOffsetY = defaults.verticalOffsetY;
        this.pitchOffset = defaults.pitchOffset;
        this.cameraSmoothness = defaults.cameraSmoothness;
        this.dynamicAimZoom = defaults.dynamicAimZoom;
        this.aimZoomMultiplier = defaults.aimZoomMultiplier;
        this.dynamicSpeedPullback = defaults.dynamicSpeedPullback;
        this.speedPullbackBonus = defaults.speedPullbackBonus;
        this.crosshairMode = defaults.crosshairMode;
        this.hideCrosshairInFrontView = defaults.hideCrosshairInFrontView;
        this.playerFadeWhenClose = defaults.playerFadeWhenClose;
        this.fadeStartDistance = defaults.fadeStartDistance;
        this.autoThirdPersonOnMount = defaults.autoThirdPersonOnMount;
        this.autoThirdPersonOnElytra = defaults.autoThirdPersonOnElytra;
        this.autoFirstPersonInTightSpace = defaults.autoFirstPersonInTightSpace;
        this.rpgLevelHeadOnWalk = defaults.rpgLevelHeadOnWalk;
        this.rpgAllowDuringElytra = defaults.rpgAllowDuringElytra;
        sanitize();
    }

    public static DynamicCameraConfig load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        return load(path);
    }

    public static DynamicCameraConfig load(Path path) {
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                DynamicCameraConfig loaded = GSON.fromJson(reader, DynamicCameraConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    return loaded;
                }
            } catch (Exception e) {
                LOGGER.warn("Gagal membaca konfigurasi Dynamic Third Person dari {}: {}", path, e.getMessage());
            }
        }
        DynamicCameraConfig fresh = new DynamicCameraConfig();
        fresh.sanitize();
        fresh.save(path);
        return fresh;
    }

    public void save() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        save(path);
    }

    public void save(Path path) {
        sanitize();
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            LOGGER.warn("Gagal menyimpan konfigurasi Dynamic Third Person ke {}: {}", path, e.getMessage());
        }
    }

    private static float round2(float val) {
        return Math.round(val * 100.0f) / 100.0f;
    }

    private static float round1(float val) {
        return Math.round(val * 10.0f) / 10.0f;
    }
}
