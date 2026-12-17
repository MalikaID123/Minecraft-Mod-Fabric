package com.custom.autoplace.logic;

/**
 * Kalkulasi geometri HUD hotbar vanilla Minecraft 26.3 (cocok dengan {@code Hud.extractItemHotbar}).
 */
public final class HotbarHudLayout {
    public static final int HOTBAR_WIDTH = 182;
    public static final int HOTBAR_HALF_WIDTH = 91;
    public static final int HOTBAR_HEIGHT = 22;
    public static final int SLOT_STRIDE = 20;
    public static final int SLOT_CELL_SIZE = 20;
    public static final int SLOT_ITEM_SIZE = 16;

    private HotbarHudLayout() {
    }

    /**
     * Koordinat X tepi kiri sel 20x20 untuk slot hotbar {@code slotIndex} (0..8).
     */
    public static int slotCellX(int guiWidth, int slotIndex) {
        return (guiWidth / 2) - 90 + slotIndex * SLOT_STRIDE;
    }

    /**
     * Koordinat Y tepi atas sel 20x20 untuk semua slot hotbar.
     */
    public static int slotCellY(int guiHeight) {
        return guiHeight - 21;
    }

    /**
     * Koordinat X ikon item 16x16 untuk slot hotbar {@code slotIndex} (0..8).
     */
    public static int slotItemX(int guiWidth, int slotIndex) {
        return slotCellX(guiWidth, slotIndex) + 2;
    }

    /**
     * Koordinat Y ikon item 16x16 pada hotbar.
     */
    public static int slotItemY(int guiHeight) {
        return guiHeight - 19;
    }

    /**
     * Koordinat X sel 20x20 di sekitar ikon Off-Hand (kiri jika tangan utama kanan, kanan jika tangan utama kiri).
     */
    public static int offhandCellX(int guiWidth, boolean offhandOnLeft) {
        int half = guiWidth / 2;
        return offhandOnLeft ? (half - HOTBAR_HALF_WIDTH - 28) : (half + HOTBAR_HALF_WIDTH + 8);
    }

    /**
     * Koordinat Y sel 20x20 di sekitar ikon Off-Hand.
     */
    public static int offhandCellY(int guiHeight) {
        return guiHeight - 21;
    }
}
