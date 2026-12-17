package com.custom.coordshud.config;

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
 * Menyimpan seluruh pengaturan Coordinates HUD secara permanen di config/coordshud.json.
 */
public class CoordsHudConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("coordshud");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final int MIN_UPDATE_INTERVAL_TICKS = 1;
    public static final int MAX_UPDATE_INTERVAL_TICKS = 20;
    public static final int MIN_TOGGLE_DELAY_TICKS = 0;
    public static final int MAX_TOGGLE_DELAY_TICKS = 100;
    public static final int MIN_OFFSET = -200;
    public static final int MAX_OFFSET = 200;
    public static final int MIN_BG_OPACITY = 0;
    public static final int MAX_BG_OPACITY = 100;

    // 1. Umum & Tick
    public boolean enabled = true;
    public int updateIntervalTicks = 1;
    public int toggleNoticeDelayTicks = 40;
    public boolean showToggleNotice = true;
    public boolean hideOnDebugScreen = true;

    // 2. Posisi & Urutan
    public HudPosition position = HudPosition.ABOVE_HOTBAR;
    public int offsetX = 0;
    public int offsetY = 0;
    public HudElementOrder elementOrder = HudElementOrder.XYZ_DIR_TIME;

    // 3. Elemen & Info Tambahan
    public boolean showCoordinates = true;
    public boolean showDirection = true;
    public boolean showTime = true;
    public TimeFormat timeFormat = TimeFormat.HOUR_24;
    public boolean showDayCount = false;
    public boolean showNetherCoords = false;
    public boolean showBiome = false;

    // 4. Warna (16 Warna Minecraft) & Gaya Tampilan
    public HudColor labelColor = HudColor.GOLD;
    public HudColor coordsColor = HudColor.WHITE;
    public HudColor directionColor = HudColor.GOLD;
    public HudColor timeColor = HudColor.GOLD;
    public boolean textShadow = true;
    public boolean showBackground = false;
    public int backgroundOpacity = 40;

    public static Path getDefaultConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("coordshud.json");
    }

    public static CoordsHudConfig load() {
        return load(getDefaultConfigPath());
    }

    public static CoordsHudConfig load(Path path) {
        if (!Files.exists(path)) {
            CoordsHudConfig defaults = new CoordsHudConfig();
            defaults.save(path);
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            CoordsHudConfig loaded = GSON.fromJson(reader, CoordsHudConfig.class);
            if (loaded == null) {
                loaded = new CoordsHudConfig();
            }
            loaded.sanitize();
            return loaded;
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Gagal membaca konfigurasi {}, menggunakan pengaturan default.", path, e);
            CoordsHudConfig fallback = new CoordsHudConfig();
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
        updateIntervalTicks = clamp(updateIntervalTicks, MIN_UPDATE_INTERVAL_TICKS, MAX_UPDATE_INTERVAL_TICKS);
        toggleNoticeDelayTicks = clamp(toggleNoticeDelayTicks, MIN_TOGGLE_DELAY_TICKS, MAX_TOGGLE_DELAY_TICKS);
        offsetX = clamp(offsetX, MIN_OFFSET, MAX_OFFSET);
        offsetY = clamp(offsetY, MIN_OFFSET, MAX_OFFSET);
        backgroundOpacity = clamp(backgroundOpacity, MIN_BG_OPACITY, MAX_BG_OPACITY);

        if (position == null) position = HudPosition.ABOVE_HOTBAR;
        if (elementOrder == null) elementOrder = HudElementOrder.XYZ_DIR_TIME;
        if (timeFormat == null) timeFormat = TimeFormat.HOUR_24;
        if (labelColor == null) labelColor = HudColor.GOLD;
        if (coordsColor == null) coordsColor = HudColor.WHITE;
        if (directionColor == null) directionColor = HudColor.GOLD;
        if (timeColor == null) timeColor = HudColor.GOLD;
    }

    public void resetToDefaults() {
        CoordsHudConfig defaults = new CoordsHudConfig();
        this.enabled = defaults.enabled;
        this.updateIntervalTicks = defaults.updateIntervalTicks;
        this.toggleNoticeDelayTicks = defaults.toggleNoticeDelayTicks;
        this.showToggleNotice = defaults.showToggleNotice;
        this.hideOnDebugScreen = defaults.hideOnDebugScreen;

        this.position = defaults.position;
        this.offsetX = defaults.offsetX;
        this.offsetY = defaults.offsetY;
        this.elementOrder = defaults.elementOrder;

        this.showCoordinates = defaults.showCoordinates;
        this.showDirection = defaults.showDirection;
        this.showTime = defaults.showTime;
        this.timeFormat = defaults.timeFormat;
        this.showDayCount = defaults.showDayCount;
        this.showNetherCoords = defaults.showNetherCoords;
        this.showBiome = defaults.showBiome;

        this.labelColor = defaults.labelColor;
        this.coordsColor = defaults.coordsColor;
        this.directionColor = defaults.directionColor;
        this.timeColor = defaults.timeColor;
        this.textShadow = defaults.textShadow;
        this.showBackground = defaults.showBackground;
        this.backgroundOpacity = defaults.backgroundOpacity;
    }

    public void applyTheme(HudColorTheme theme) {
        this.labelColor = theme.getLabelColor();
        this.coordsColor = theme.getCoordsColor();
        this.directionColor = theme.getDirectionColor();
        this.timeColor = theme.getTimeColor();
    }

    public HudColorTheme findMatchingTheme() {
        for (HudColorTheme theme : HudColorTheme.values()) {
            if (theme.matches(this)) {
                return theme;
            }
        }
        return null;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
