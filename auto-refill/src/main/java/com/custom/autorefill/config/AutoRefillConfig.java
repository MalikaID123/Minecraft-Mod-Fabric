package com.custom.autorefill.config;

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
 * Menyimpan seluruh pengaturan Auto Refill & Totem secara permanen di config/autorefill.json.
 */
public class AutoRefillConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("autorefill");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final int MIN_DELAY_TICKS = 0;
    public static final int MAX_DELAY_TICKS = 10;
    public static final int MIN_LOW_HEALTH_THRESHOLD = 2;
    public static final int MAX_LOW_HEALTH_THRESHOLD = 19;

    // 1. Umum
    public boolean enabled = true;
    public boolean playRefillSound = true;
    public boolean showRefillActionbar = false;
    public boolean showTotemNotice = true;
    public boolean showToggleNotice = true;

    // 2. Auto Refill Block & Item
    public boolean autoRefillEnabled = true;
    public boolean refillOffhand = true;
    public boolean searchHotbarFallback = false;
    public ItemMatchMode itemMatchMode = ItemMatchMode.EXACT_COMPONENTS;
    public StackPreference stackPreference = StackPreference.LARGEST_FIRST;
    public int refillDelayTicks = 1;

    // 3. Auto Switch Totem
    public boolean autoTotemEnabled = true;
    public TotemMode totemMode = TotemMode.ON_POP;
    public int totemLowHealthThreshold = 10;
    public boolean lowHealthReplaceOffhand = false;
    public boolean totemSearchHotbar = true;
    public boolean allowTotemSwapInGui = true;
    public int totemDelayTicks = 0;

    public static Path getDefaultConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("autorefill.json");
    }

    public static AutoRefillConfig load() {
        return load(getDefaultConfigPath());
    }

    public static AutoRefillConfig load(Path path) {
        if (!Files.exists(path)) {
            AutoRefillConfig defaults = new AutoRefillConfig();
            defaults.save(path);
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            AutoRefillConfig loaded = GSON.fromJson(reader, AutoRefillConfig.class);
            if (loaded == null) {
                loaded = new AutoRefillConfig();
            }
            loaded.sanitize();
            return loaded;
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Gagal membaca konfigurasi {}, menggunakan pengaturan default.", path, e);
            AutoRefillConfig fallback = new AutoRefillConfig();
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
        refillDelayTicks = clamp(refillDelayTicks, MIN_DELAY_TICKS, MAX_DELAY_TICKS);
        totemDelayTicks = clamp(totemDelayTicks, MIN_DELAY_TICKS, MAX_DELAY_TICKS);
        totemLowHealthThreshold = clamp(
            totemLowHealthThreshold,
            MIN_LOW_HEALTH_THRESHOLD,
            MAX_LOW_HEALTH_THRESHOLD
        );

        if (itemMatchMode == null) {
            itemMatchMode = ItemMatchMode.EXACT_COMPONENTS;
        }
        if (stackPreference == null) {
            stackPreference = StackPreference.LARGEST_FIRST;
        }
        if (totemMode == null) {
            totemMode = TotemMode.ON_POP;
        }
    }

    public void resetToDefaults() {
        AutoRefillConfig defaults = new AutoRefillConfig();
        this.enabled = defaults.enabled;
        this.playRefillSound = defaults.playRefillSound;
        this.showRefillActionbar = defaults.showRefillActionbar;
        this.showTotemNotice = defaults.showTotemNotice;
        this.showToggleNotice = defaults.showToggleNotice;

        this.autoRefillEnabled = defaults.autoRefillEnabled;
        this.refillOffhand = defaults.refillOffhand;
        this.searchHotbarFallback = defaults.searchHotbarFallback;
        this.itemMatchMode = defaults.itemMatchMode;
        this.stackPreference = defaults.stackPreference;
        this.refillDelayTicks = defaults.refillDelayTicks;

        this.autoTotemEnabled = defaults.autoTotemEnabled;
        this.totemMode = defaults.totemMode;
        this.totemLowHealthThreshold = defaults.totemLowHealthThreshold;
        this.lowHealthReplaceOffhand = defaults.lowHealthReplaceOffhand;
        this.totemSearchHotbar = defaults.totemSearchHotbar;
        this.allowTotemSwapInGui = defaults.allowTotemSwapInGui;
        this.totemDelayTicks = defaults.totemDelayTicks;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
