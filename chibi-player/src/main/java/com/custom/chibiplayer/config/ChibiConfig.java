package com.custom.chibiplayer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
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
 * Konfigurasi permanen mod Chibi Player yang disimpan di config/chibiplayer.json.
 */
public class ChibiConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("chibiplayer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final float MIN_OVERALL_SCALE = 0.50f;
    public static final float MAX_OVERALL_SCALE = 1.30f;

    public static final float MIN_HEAD_SCALE = 0.40f;
    public static final float MAX_HEAD_SCALE = 1.20f;

    public static final float MIN_BODY_SCALE = 0.25f;
    public static final float MAX_BODY_SCALE = 1.00f;

    public static final float MIN_LEG_SCALE_Y = 0.25f;
    public static final float MAX_LEG_SCALE_Y = 1.00f;

    public boolean enabled = true;
    public ChibiTargetMode targetMode = ChibiTargetMode.ALL_PLAYERS;
    public ChibiPreset preset = ChibiPreset.CLASSIC;

    public float overallScale = ChibiPreset.CLASSIC.getOverallScale();
    public float headScale = ChibiPreset.CLASSIC.getHeadScale();
    public float bodyScale = ChibiPreset.CLASSIC.getBodyScale();
    public float legScaleY = ChibiPreset.CLASSIC.getLegScaleY();

    public boolean adjustNameTagHeight = true;
    public boolean adjustShadowSize = true;
    public boolean adjustSittingHeight = true;
    public boolean includeMannequins = false;
    public boolean chibiFirstPersonHand = false;
    public boolean showToggleNotice = true;

    public static Path getDefaultConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("chibiplayer.json");
    }

    public static ChibiConfig load() {
        return load(getDefaultConfigPath());
    }

    public static ChibiConfig load(Path path) {
        if (!Files.exists(path)) {
            ChibiConfig defaults = new ChibiConfig();
            defaults.save(path);
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            ChibiConfig loaded = GSON.fromJson(reader, ChibiConfig.class);
            if (loaded == null) {
                loaded = new ChibiConfig();
            }
            loaded.sanitize();
            return loaded;
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Gagal membaca konfigurasi {}, menggunakan pengaturan default.", path, e);
            ChibiConfig fallback = new ChibiConfig();
            fallback.save(path);
            return fallback;
        }
    }

    public void save() {
        save(getDefaultConfigPath());
    }

    public void save(Path path) {
        sanitize();
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            LOGGER.error("Gagal menyimpan konfigurasi ke {}", path, e);
        }
    }

    public void sanitize() {
        overallScale = sanitizeFloat(overallScale, ChibiPreset.CLASSIC.getOverallScale(), MIN_OVERALL_SCALE, MAX_OVERALL_SCALE);
        headScale = sanitizeFloat(headScale, ChibiPreset.CLASSIC.getHeadScale(), MIN_HEAD_SCALE, MAX_HEAD_SCALE);
        bodyScale = sanitizeFloat(bodyScale, ChibiPreset.CLASSIC.getBodyScale(), MIN_BODY_SCALE, MAX_BODY_SCALE);
        legScaleY = sanitizeFloat(legScaleY, ChibiPreset.CLASSIC.getLegScaleY(), MIN_LEG_SCALE_Y, MAX_LEG_SCALE_Y);

        if (targetMode == null) {
            targetMode = ChibiTargetMode.ALL_PLAYERS;
        }
        preset = ChibiPreset.detect(headScale, bodyScale, legScaleY, overallScale);
    }

    public void applyPreset(ChibiPreset selectedPreset) {
        if (selectedPreset == null || selectedPreset == ChibiPreset.CUSTOM) {
            this.preset = ChibiPreset.CUSTOM;
            return;
        }
        this.headScale = selectedPreset.getHeadScale();
        this.bodyScale = selectedPreset.getBodyScale();
        this.legScaleY = selectedPreset.getLegScaleY();
        this.overallScale = selectedPreset.getOverallScale();
        this.preset = selectedPreset;
        sanitize();
    }

    public void syncPresetFromSliders() {
        sanitize();
    }

    public void resetToDefaults() {
        ChibiConfig defaults = new ChibiConfig();
        this.enabled = defaults.enabled;
        this.targetMode = defaults.targetMode;
        this.preset = defaults.preset;
        this.overallScale = defaults.overallScale;
        this.headScale = defaults.headScale;
        this.bodyScale = defaults.bodyScale;
        this.legScaleY = defaults.legScaleY;
        this.adjustNameTagHeight = defaults.adjustNameTagHeight;
        this.adjustShadowSize = defaults.adjustShadowSize;
        this.adjustSittingHeight = defaults.adjustSittingHeight;
        this.includeMannequins = defaults.includeMannequins;
        this.chibiFirstPersonHand = defaults.chibiFirstPersonHand;
        this.showToggleNotice = defaults.showToggleNotice;
    }

    private static float sanitizeFloat(float value, float fallback, float min, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }
}
