package com.custom.autoplace.config;

import com.custom.autoplace.logic.RandomBlockSelector;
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
import java.util.Arrays;

/**
 * Menyimpan seluruh pengaturan mod Auto Place secara permanen di config/autoplace.json.
 */
public class AutoPlaceConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("autoplace");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final int HOTBAR_SIZE = RandomBlockSelector.HOTBAR_SIZE;
    public static final int MIN_DELAY_TICKS = 0;
    public static final int MAX_DELAY_TICKS = 10;
    public static final int MIN_PERCENT = 0;
    public static final int MAX_PERCENT = 100;

    // === Menu 1: Auto Place ===
    public boolean autoPlaceEnabled = true;
    public boolean autoPlaceUseRandomHotbar = true;
    public boolean antiRebreakGuard = true;
    public boolean skipSameBlock = false;
    public int placeDelayTicks = 0;
    public boolean swingHandOnAutoPlace = true;
    public boolean showStatusNotice = true;

    // === Menu 2: Random Block Place ===
    public boolean randomBlockEnabled = false;
    public boolean randomOnManualPlace = true;
    public boolean onlyWhenHoldingSelectedSlot = true;
    public boolean[] selectedSlots = defaultSelectedSlots();
    public int[] slotPercentages = defaultSlotPercentages();
    public boolean showHotbarMarkers = true;
    public boolean showHotbarPercentages = true;
    public MarkerColor markerColor = MarkerColor.AQUA;

    private static boolean[] defaultSelectedSlots() {
        return new boolean[] { true, true, true, false, false, false, false, false, false };
    }

    private static int[] defaultSlotPercentages() {
        return new int[] { 34, 33, 33, 0, 0, 0, 0, 0, 0 };
    }

    public static Path getDefaultConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("autoplace.json");
    }

    public static AutoPlaceConfig load() {
        return load(getDefaultConfigPath());
    }

    public static AutoPlaceConfig load(Path path) {
        if (!Files.exists(path)) {
            AutoPlaceConfig defaults = new AutoPlaceConfig();
            defaults.save(path);
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            AutoPlaceConfig loaded = GSON.fromJson(reader, AutoPlaceConfig.class);
            if (loaded == null) {
                loaded = new AutoPlaceConfig();
            }
            loaded.sanitize();
            return loaded;
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Gagal membaca konfigurasi {}, menggunakan pengaturan default.", path, e);
            AutoPlaceConfig fallback = new AutoPlaceConfig();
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
        placeDelayTicks = clamp(placeDelayTicks, MIN_DELAY_TICKS, MAX_DELAY_TICKS);

        if (selectedSlots == null || selectedSlots.length != HOTBAR_SIZE) {
            boolean[] resized = defaultSelectedSlots();
            if (selectedSlots != null) {
                Arrays.fill(resized, false);
                System.arraycopy(selectedSlots, 0, resized, 0, Math.min(selectedSlots.length, HOTBAR_SIZE));
            }
            selectedSlots = resized;
        }

        if (slotPercentages == null || slotPercentages.length != HOTBAR_SIZE) {
            int[] resized = defaultSlotPercentages();
            if (slotPercentages != null) {
                Arrays.fill(resized, 0);
                System.arraycopy(slotPercentages, 0, resized, 0, Math.min(slotPercentages.length, HOTBAR_SIZE));
            }
            slotPercentages = resized;
        }

        for (int i = 0; i < HOTBAR_SIZE; i++) {
            slotPercentages[i] = clamp(slotPercentages[i], MIN_PERCENT, MAX_PERCENT);
        }

        if (markerColor == null) {
            markerColor = MarkerColor.AQUA;
        }
    }

    public void resetToDefaults() {
        AutoPlaceConfig defaults = new AutoPlaceConfig();
        this.autoPlaceEnabled = defaults.autoPlaceEnabled;
        this.autoPlaceUseRandomHotbar = defaults.autoPlaceUseRandomHotbar;
        this.antiRebreakGuard = defaults.antiRebreakGuard;
        this.skipSameBlock = defaults.skipSameBlock;
        this.placeDelayTicks = defaults.placeDelayTicks;
        this.swingHandOnAutoPlace = defaults.swingHandOnAutoPlace;
        this.showStatusNotice = defaults.showStatusNotice;

        this.randomBlockEnabled = defaults.randomBlockEnabled;
        this.randomOnManualPlace = defaults.randomOnManualPlace;
        this.onlyWhenHoldingSelectedSlot = defaults.onlyWhenHoldingSelectedSlot;
        this.selectedSlots = defaults.selectedSlots;
        this.slotPercentages = defaults.slotPercentages;
        this.showHotbarMarkers = defaults.showHotbarMarkers;
        this.showHotbarPercentages = defaults.showHotbarPercentages;
        this.markerColor = defaults.markerColor;
    }

    /**
     * Mengubah status terpilih suatu slot hotbar (0..8). Jika baru diaktifkan dan bobotnya 0,
     * langsung diberi bobot awal yang wajar agar segera masuk perhitungan acak.
     */
    public void toggleSlotSelection(int slot) {
        if (slot < 0 || slot >= HOTBAR_SIZE) {
            return;
        }
        sanitize();
        boolean next = !selectedSlots[slot];
        selectedSlots[slot] = next;
        if (next && slotPercentages[slot] <= 0) {
            int activeCount = 0;
            int activeSum = 0;
            for (int i = 0; i < HOTBAR_SIZE; i++) {
                if (i != slot && selectedSlots[i] && slotPercentages[i] > 0) {
                    activeCount++;
                    activeSum += slotPercentages[i];
                }
            }
            int suggested = (activeCount == 0) ? 100 : clamp(Math.round((float) activeSum / activeCount), 1, MAX_PERCENT);
            slotPercentages[slot] = suggested;
        }
    }

    public void setSlotPercentage(int slot, int percent) {
        if (slot < 0 || slot >= HOTBAR_SIZE) {
            return;
        }
        sanitize();
        slotPercentages[slot] = clamp(percent, MIN_PERCENT, MAX_PERCENT);
    }

    public void clearSelectedSlots() {
        sanitize();
        Arrays.fill(selectedSlots, false);
    }

    public boolean isSlotSelected(int slot) {
        return slot >= 0 && slot < HOTBAR_SIZE && selectedSlots != null && selectedSlots[slot];
    }

    public int countSelectedSlots() {
        sanitize();
        int count = 0;
        for (boolean selected : selectedSlots) {
            if (selected) {
                count++;
            }
        }
        return count;
    }

    public int getRawSelectedWeightTotal() {
        sanitize();
        int sum = 0;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            if (selectedSlots[i]) {
                sum += slotPercentages[i];
            }
        }
        return sum;
    }

    /**
     * Mengembalikan true jika Auto Place saat ini dikonfigurasi untuk memakai pool Random Block Place.
     */
    public boolean isCombinedRandomAutoPlaceActive() {
        return autoPlaceEnabled && randomBlockEnabled && autoPlaceUseRandomHotbar;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
