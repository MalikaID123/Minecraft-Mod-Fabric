package com.custom.gravestone.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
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
import java.util.Locale;

/**
 * Konfigurasi lengkap server & client untuk mod Gravestone.
 * Disimpan di config/gravestone.json dan dapat diedit langsung maupun lewat Mod Menu.
 */
public final class GravestoneConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("Gravestone");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final String DEFAULT_REPLACEABLE_TAG = "#gravestone:grave_replaceable";
    public static final String DEFAULT_GRAVE_TEXT_COLOR = "FFFFFF";
    public static final int DEFAULT_GRAVE_TEXT_RGB = 0xFFFFFF;

    // --- Pengaturan Server / Gameplay ---

    /** Jika true, pemain mendapatkan item Obituary setelah mati. */
    @SerializedName("enable_obituary")
    public boolean enableObituary = true;

    /** Daftar blok atau tag (#namespace:path) yang boleh ditimpa saat meletakkan makam. */
    @SerializedName("replaceable_blocks")
    public List<String> replaceableBlocks = new ArrayList<>(List.of(DEFAULT_REPLACEABLE_TAG));

    /** Jika true, item Obituary yang cocok otomatis dihapus dari inventaris saat makam dibongkar. */
    @SerializedName("remove_obituary")
    public boolean removeObituary = false;

    /** Jika true, hanya pemilik makam dan admin (OP) yang dapat membongkar makam. */
    @SerializedName("only_owners_can_break")
    public boolean onlyOwnersCanBreak = false;

    /** Jika true, hantu pemain (GhostPlayerEntity) muncul saat makam dibongkar. */
    @SerializedName("spawn_ghost")
    public boolean spawnGhost = false;

    /** Jika true, hantu pemain bersahabat dan membela pemain dari monster (kecuali Creeper). */
    @SerializedName("friendly_ghost")
    public boolean friendlyGhost = true;

    /** Jika true, pemain bisa mengambil kembali isi makam hanya dengan jongkok (sneak) di atas makam. */
    @SerializedName("sneak_pickup")
    public boolean sneakPickup = false;

    /** Jika true, menghancurkan makam langsung menata item kembali ke slot inventaris aslinya. */
    @SerializedName("break_pickup")
    public boolean breakPickup = true;

    // --- Pengaturan Client / Visual ---

    /** Jika true, kepala 3D pemain dirender miring di atas gundukan makam bila ada blok penuh di bawahnya. */
    @SerializedName("render_skull")
    public boolean renderSkull = true;

    /** Warna teks nama pada batu nisan dalam format Hex RGB (contoh: "FFFFFF"). */
    @SerializedName("grave_text_color")
    public String graveTextColor = DEFAULT_GRAVE_TEXT_COLOR;

    private static volatile GravestoneConfig instance;

    public static GravestoneConfig get() {
        if (instance == null) {
            synchronized (GravestoneConfig.class) {
                if (instance == null) {
                    instance = load();
                }
            }
        }
        return instance;
    }

    public static Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("gravestone.json");
    }

    public static GravestoneConfig load() {
        Path path = getConfigPath();
        GravestoneConfig cfg = loadFromPath(path);
        cfg.sanitize();
        if (!Files.exists(path)) {
            cfg.saveToPath(path);
        }
        return cfg;
    }

    public static GravestoneConfig loadFromPath(Path path) {
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                GravestoneConfig parsed = GSON.fromJson(reader, GravestoneConfig.class);
                if (parsed != null) {
                    parsed.sanitize();
                    return parsed;
                }
            } catch (Exception e) {
                LOGGER.warn("Gagal membaca konfigurasi Gravestone dari {}, memakai nilai default.", path, e);
            }
        }
        GravestoneConfig fallback = new GravestoneConfig();
        fallback.sanitize();
        return fallback;
    }

    public void save() {
        sanitize();
        saveToPath(getConfigPath());
    }

    public void saveToPath(Path path) {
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
            LOGGER.error("Gagal menyimpan konfigurasi Gravestone ke {}", path, e);
        }
    }

    public void resetToDefaults() {
        this.enableObituary = true;
        this.replaceableBlocks = new ArrayList<>(List.of(DEFAULT_REPLACEABLE_TAG));
        this.removeObituary = false;
        this.onlyOwnersCanBreak = false;
        this.spawnGhost = false;
        this.friendlyGhost = true;
        this.sneakPickup = false;
        this.breakPickup = true;
        this.renderSkull = true;
        this.graveTextColor = DEFAULT_GRAVE_TEXT_COLOR;
    }

    public void sanitize() {
        if (this.replaceableBlocks == null) {
            this.replaceableBlocks = new ArrayList<>(List.of(DEFAULT_REPLACEABLE_TAG));
        } else {
            List<String> cleaned = new ArrayList<>();
            for (String entry : this.replaceableBlocks) {
                if (entry != null && !entry.isBlank()) {
                    cleaned.add(entry.trim());
                }
            }
            this.replaceableBlocks = cleaned;
        }

        int rgb = parseHexRgb(this.graveTextColor, DEFAULT_GRAVE_TEXT_RGB);
        this.graveTextColor = String.format(Locale.ROOT, "%06X", rgb);
    }

    public int getGraveTextColorRgb() {
        return parseHexRgb(this.graveTextColor, DEFAULT_GRAVE_TEXT_RGB);
    }

    public int getGraveTextColorArgb() {
        return 0xFF000000 | getGraveTextColorRgb();
    }

    public static int parseHexRgb(String raw, int fallbackRgb) {
        if (raw == null) {
            return fallbackRgb & 0xFFFFFF;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        } else if (trimmed.startsWith("0x") || trimmed.startsWith("0X")) {
            trimmed = trimmed.substring(2);
        }
        if (trimmed.length() != 6) {
            return fallbackRgb & 0xFFFFFF;
        }
        try {
            return Integer.parseInt(trimmed, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return fallbackRgb & 0xFFFFFF;
        }
    }

    public static boolean isValidHexRgb(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        } else if (trimmed.startsWith("0x") || trimmed.startsWith("0X")) {
            trimmed = trimmed.substring(2);
        }
        if (trimmed.length() != 6) {
            return false;
        }
        for (int i = 0; i < 6; i++) {
            char c = trimmed.charAt(i);
            boolean hex = (c >= '0' && c <= '9')
                || (c >= 'a' && c <= 'f')
                || (c >= 'A' && c <= 'F');
            if (!hex) {
                return false;
            }
        }
        return true;
    }
}
