package com.custom.keyboardmacro.config;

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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Konfigurasi persisten untuk mod Keyboard Macro (disimpan ke config/keyboardmacro.json).
 */
public class KeyboardMacroConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("KeyboardMacro");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "keyboardmacro.json";

    public static final int MAX_PRESETS = 64;

    // Pengaturan Global
    public boolean enabled = true;
    public boolean showHudIndicator = true;
    public boolean showOverlayNotice = true;
    public boolean stopOnScreenOpen = true;
    public boolean allowConcurrentPresets = false;

    // Daftar Preset Macro
    public List<MacroPreset> presets = new ArrayList<>();

    public KeyboardMacroConfig() {
        populateDefaultPresets();
    }

    public void populateDefaultPresets() {
        presets = new ArrayList<>();

        // Contoh 1: Quick Pearl / Water Bucket Combo (default OFF agar tidak mengganggu sebelum diaktifkan)
        MacroPreset comboExample = new MacroPreset("Quick Item Combo");
        comboExample.enabled = false;
        comboExample.triggerKeyName = "key.keyboard.r";
        comboExample.executionMode = MacroExecutionMode.ONCE;
        comboExample.consumeTriggerInput = true;
        comboExample.steps.set(0, MacroStep.of("key.keyboard.3", 50, 50));
        comboExample.steps.set(1, MacroStep.of("key.mouse.right", 60, 50));
        comboExample.steps.set(2, MacroStep.of("key.keyboard.1", 0, 50));
        comboExample.sanitize();
        presets.add(comboExample);

        // Contoh 2: Preset Custom siap pakai
        MacroPreset customPreset = new MacroPreset("Preset 1");
        customPreset.enabled = true;
        customPreset.triggerKeyName = MacroStep.UNKNOWN_KEY;
        customPreset.executionMode = MacroExecutionMode.ONCE;
        customPreset.consumeTriggerInput = true;
        customPreset.sanitize();
        presets.add(customPreset);
    }

    public void sanitize() {
        if (presets == null) {
            presets = new ArrayList<>();
        }
        List<MacroPreset> cleaned = new ArrayList<>(Math.min(presets.size(), MAX_PRESETS));
        for (MacroPreset preset : presets) {
            if (preset == null) {
                continue;
            }
            if (cleaned.size() >= MAX_PRESETS) {
                break;
            }
            preset.sanitize();
            cleaned.add(preset);
        }
        presets = cleaned;
    }

    public MacroPreset addNewPreset() {
        if (presets.size() >= MAX_PRESETS) {
            return null;
        }
        int nextNum = presets.size() + 1;
        String candidate = "Preset " + nextNum;
        while (hasPresetNamed(candidate)) {
            nextNum++;
            candidate = "Preset " + nextNum;
        }
        MacroPreset preset = new MacroPreset(candidate);
        presets.add(preset);
        return preset;
    }

    public MacroPreset duplicatePreset(MacroPreset source) {
        if (source == null || presets.size() >= MAX_PRESETS) {
            return null;
        }
        String baseName = source.name;
        if (baseName.length() > MacroPreset.MAX_NAME_LENGTH - 5) {
            baseName = baseName.substring(0, MacroPreset.MAX_NAME_LENGTH - 5);
        }
        String candidate = baseName + " (2)";
        int suffix = 2;
        while (hasPresetNamed(candidate)) {
            suffix++;
            String tail = " (" + suffix + ")";
            int maxBase = Math.max(1, MacroPreset.MAX_NAME_LENGTH - tail.length());
            String trimmedBase = source.name.length() > maxBase ? source.name.substring(0, maxBase) : source.name;
            candidate = trimmedBase + tail;
        }
        MacroPreset clone = source.copyWithNewId(candidate);
        presets.add(clone);
        return clone;
    }

    public boolean deletePreset(MacroPreset target) {
        if (target == null) {
            return false;
        }
        return presets.removeIf(p -> p == target || Objects.equals(p.id, target.id));
    }

    private boolean hasPresetNamed(String name) {
        for (MacroPreset p : presets) {
            if (p != null && p.name != null && p.name.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mengembalikan daftar nama preset aktif lain yang memakai Key Trigger sama dengan target.
     */
    public List<String> findConflictingPresetNames(MacroPreset target) {
        List<String> conflicts = new ArrayList<>();
        if (target == null || !target.enabled || !target.hasTrigger()) {
            return conflicts;
        }
        for (MacroPreset other : presets) {
            if (other == null || other == target || Objects.equals(other.id, target.id)) {
                continue;
            }
            if (other.enabled && other.hasTrigger() && target.triggerKeyName.equals(other.triggerKeyName)) {
                conflicts.add(other.name);
            }
        }
        return conflicts;
    }

    public void resetToDefaults() {
        KeyboardMacroConfig fresh = new KeyboardMacroConfig();
        this.enabled = fresh.enabled;
        this.showHudIndicator = fresh.showHudIndicator;
        this.showOverlayNotice = fresh.showOverlayNotice;
        this.stopOnScreenOpen = fresh.stopOnScreenOpen;
        this.allowConcurrentPresets = fresh.allowConcurrentPresets;
        this.presets = fresh.presets;
        sanitize();
    }

    public static KeyboardMacroConfig load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        return load(path);
    }

    public static KeyboardMacroConfig load(Path path) {
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                KeyboardMacroConfig loaded = GSON.fromJson(reader, KeyboardMacroConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    return loaded;
                }
            } catch (Exception e) {
                LOGGER.warn("Gagal membaca konfigurasi Keyboard Macro dari {}: {}", path, e.getMessage());
            }
        }
        KeyboardMacroConfig fresh = new KeyboardMacroConfig();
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
            LOGGER.warn("Gagal menyimpan konfigurasi Keyboard Macro ke {}: {}", path, e.getMessage());
        }
    }
}
