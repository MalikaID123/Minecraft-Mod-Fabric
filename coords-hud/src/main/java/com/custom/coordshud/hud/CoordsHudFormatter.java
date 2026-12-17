package com.custom.coordshud.hud;

import com.custom.coordshud.config.CoordsHudConfig;
import com.custom.coordshud.config.HudElementOrder;
import com.custom.coordshud.config.HudPosition;
import com.custom.coordshud.config.TimeFormat;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fungsi pemformatan dan kalkulasi posisi murni untuk Coordinates HUD.
 */
public final class CoordsHudFormatter {
    private static final String[] DIRECTIONS = {
        "S", "SW", "W", "NW", "N", "NE", "E", "SE"
    };

    private CoordsHudFormatter() {
    }

    /**
     * Mengonversi yaw rotasi pemain Minecraft menjadi salah satu dari 8 arah mata angin.
     * 0° = S, 90° = W, 180° = N, 270° = E.
     */
    public static String resolveDirection(float yRot) {
        float normalized = ((yRot % 360.0f) + 360.0f) % 360.0f;
        int index = (int) Math.floor((normalized + 22.5f) / 45.0f) & 7;
        return DIRECTIONS[index];
    }

    /**
     * Mengonversi tick jam Overworld menjadi string waktu (tick 0 = 06:00).
     */
    public static String formatClockTime(long overworldClockTime, TimeFormat format) {
        long timeOfDay = Math.floorMod(overworldClockTime, 24000L);
        int hours24 = (int) ((timeOfDay / 1000L + 6L) % 24L);
        int minutes = (int) ((timeOfDay % 1000L) * 60L / 1000L);

        if (format == TimeFormat.HOUR_12) {
            String suffix = hours24 >= 12 ? "PM" : "AM";
            int hours12 = hours24 % 12;
            if (hours12 == 0) {
                hours12 = 12;
            }
            return String.format(Locale.ROOT, "%02d:%02d %s", hours12, minutes, suffix);
        }
        return String.format(Locale.ROOT, "%02d:%02d", hours24, minutes);
    }

    /**
     * Menghitung hari ke-N berdasarkan total tick jam Overworld.
     */
    public static long calculateDayCount(long overworldClockTime) {
        return Math.max(0L, Math.floorDiv(overworldClockTime, 24000L));
    }

    /**
     * Menghitung koordinat konversi Portal Nether/Overworld berdasarkan path dimensi.
     * Mengembalikan null jika dimensi bukan overworld atau the_nether.
     */
    public static String formatConvertedDimensionCoords(int x, int z, String dimensionPath) {
        if ("overworld".equals(dimensionPath)) {
            return "(N: " + Math.floorDiv(x, 8) + " " + Math.floorDiv(z, 8) + ")";
        }
        if ("the_nether".equals(dimensionPath)) {
            return "(OW: " + (x * 8) + " " + (z * 8) + ")";
        }
        return null;
    }

    /**
     * Mengubah nama path bioma snake_case (mis. "cherry_grove") menjadi Title Case ("Cherry Grove").
     */
    public static String formatBiomePath(String biomePath) {
        if (biomePath == null || biomePath.isBlank()) {
            return "";
        }
        String[] words = biomePath.split("_");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) {
                sb.append(word.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }

    /**
     * Menyusun Component HUD lengkap sesuai urutan, elemen aktif, dan warna konfigurasi.
     * Pada preset default, hasilnya persis Vanilla Tweaks:
     * "XYZ: <x> <y> <z>  <arah>    <HH:MM>"
     */
    public static Component buildHudComponent(
        CoordsHudConfig config,
        int x,
        int y,
        int z,
        float yRot,
        long overworldClockTime,
        String dimensionPath,
        Component biomeComponent
    ) {
        int labelRgb = config.labelColor.getRgb();
        int coordsRgb = config.coordsColor.getRgb();
        int dirRgb = config.directionColor.getRgb();
        int timeRgb = config.timeColor.getRgb();

        List<HudElementOrder.Part> activeParts = new ArrayList<>(3);
        List<Component> partComponents = new ArrayList<>(3);

        for (HudElementOrder.Part part : config.elementOrder.getParts()) {
            switch (part) {
                case COORDS -> {
                    if (config.showCoordinates) {
                        MutableComponent coordsComp = Component.empty()
                            .append(Component.literal("XYZ: ").withStyle(s -> s.withColor(labelRgb)))
                            .append(Component.literal(x + " " + y + " " + z).withStyle(s -> s.withColor(coordsRgb)));

                        if (config.showNetherCoords) {
                            String converted = formatConvertedDimensionCoords(x, z, dimensionPath);
                            if (converted != null) {
                                coordsComp.append(Component.literal(" " + converted).withStyle(s -> s.withColor(timeRgb)));
                            }
                        }
                        activeParts.add(part);
                        partComponents.add(coordsComp);
                    }
                }
                case DIRECTION -> {
                    if (config.showDirection) {
                        String dir = resolveDirection(yRot);
                        activeParts.add(part);
                        partComponents.add(Component.literal(dir).withStyle(s -> s.withColor(dirRgb)));
                    }
                }
                case TIME -> {
                    if (config.showTime) {
                        String time = formatClockTime(overworldClockTime, config.timeFormat);
                        activeParts.add(part);
                        partComponents.add(Component.literal(time).withStyle(s -> s.withColor(timeRgb)));
                    }
                }
            }
        }

        MutableComponent result = Component.empty();
        for (int i = 0; i < partComponents.size(); i++) {
            if (i > 0) {
                HudElementOrder.Part prev = activeParts.get(i - 1);
                HudElementOrder.Part curr = activeParts.get(i);
                String spacing = (prev == HudElementOrder.Part.DIRECTION && curr == HudElementOrder.Part.TIME)
                    ? "    "
                    : "  ";
                result.append(Component.literal(spacing));
            }
            result.append(partComponents.get(i));
        }

        if (config.showDayCount) {
            if (!partComponents.isEmpty()) {
                result.append(Component.literal("  "));
            }
            long day = calculateDayCount(overworldClockTime);
            result.append(Component.literal("Day " + day).withStyle(s -> s.withColor(timeRgb)));
        }

        if (config.showBiome && biomeComponent != null && !biomeComponent.getString().isEmpty()) {
            if (!result.getString().isEmpty()) {
                result.append(Component.literal("  "));
            }
            result.append(biomeComponent.copy().withStyle(s -> s.withColor(timeRgb)));
        }

        return result;
    }

    /**
     * Menghitung posisi piksel (x, y) di layar berdasarkan preset posisi dan offset X/Y.
     */
    public static int[] computeScreenPosition(
        HudPosition position,
        int screenWidth,
        int screenHeight,
        int textWidth,
        int fontHeight,
        int offsetX,
        int offsetY
    ) {
        int baseX;
        int baseY;
        int margin = 8;

        switch (position) {
            case TOP_LEFT -> {
                baseX = margin;
                baseY = margin;
            }
            case TOP_CENTER -> {
                baseX = (screenWidth - textWidth) / 2;
                baseY = margin;
            }
            case TOP_RIGHT -> {
                baseX = screenWidth - textWidth - margin;
                baseY = margin;
            }
            case BOTTOM_LEFT -> {
                baseX = margin;
                baseY = screenHeight - fontHeight - margin;
            }
            case BOTTOM_RIGHT -> {
                baseX = screenWidth - textWidth - margin;
                baseY = screenHeight - fontHeight - margin;
            }
            case ABOVE_HOTBAR -> {
                baseX = (screenWidth - textWidth) / 2;
                baseY = screenHeight - 68;
            }
            default -> {
                baseX = (screenWidth - textWidth) / 2;
                baseY = screenHeight - 68;
            }
        }

        return new int[] { baseX + offsetX, baseY + offsetY };
    }

    /**
     * Mengubah persentase opasitas (0..100) menjadi warna ARGB hitam untuk kotak latar belakang.
     */
    public static int computeBackgroundArgb(int opacityPercent) {
        int clamped = Math.max(0, Math.min(100, opacityPercent));
        int alpha = Math.round(clamped * 255.0f / 100.0f);
        return alpha << 24;
    }
}
