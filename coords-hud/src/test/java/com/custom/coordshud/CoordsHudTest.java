package com.custom.coordshud;

import com.custom.coordshud.config.CoordsHudConfig;
import com.custom.coordshud.config.HudColor;
import com.custom.coordshud.config.HudColorTheme;
import com.custom.coordshud.config.HudElementOrder;
import com.custom.coordshud.config.HudPosition;
import com.custom.coordshud.config.TimeFormat;
import com.custom.coordshud.hud.CoordsHudFormatter;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CoordsHudTest {

    @Test
    void resolveDirectionCoversAllEightDirectionsAndNegatives() {
        assertEquals("S", CoordsHudFormatter.resolveDirection(0.0f));
        assertEquals("S", CoordsHudFormatter.resolveDirection(22.4f));
        assertEquals("SW", CoordsHudFormatter.resolveDirection(22.5f));
        assertEquals("SW", CoordsHudFormatter.resolveDirection(45.0f));
        assertEquals("W", CoordsHudFormatter.resolveDirection(90.0f));
        assertEquals("NW", CoordsHudFormatter.resolveDirection(135.0f));
        assertEquals("N", CoordsHudFormatter.resolveDirection(180.0f));
        assertEquals("N", CoordsHudFormatter.resolveDirection(-180.0f));
        assertEquals("NE", CoordsHudFormatter.resolveDirection(225.0f));
        assertEquals("E", CoordsHudFormatter.resolveDirection(270.0f));
        assertEquals("E", CoordsHudFormatter.resolveDirection(-90.0f));
        assertEquals("SE", CoordsHudFormatter.resolveDirection(315.0f));
        assertEquals("S", CoordsHudFormatter.resolveDirection(337.5f));
        assertEquals("S", CoordsHudFormatter.resolveDirection(720.0f));
    }

    @Test
    void formatClockTime24hAnd12h() {
        assertEquals("06:00", CoordsHudFormatter.formatClockTime(0L, TimeFormat.HOUR_24));
        assertEquals("07:21", CoordsHudFormatter.formatClockTime(1350L, TimeFormat.HOUR_24));
        assertEquals("12:00", CoordsHudFormatter.formatClockTime(6000L, TimeFormat.HOUR_24));
        assertEquals("18:00", CoordsHudFormatter.formatClockTime(12000L, TimeFormat.HOUR_24));
        assertEquals("00:00", CoordsHudFormatter.formatClockTime(18000L, TimeFormat.HOUR_24));
        assertEquals("05:59", CoordsHudFormatter.formatClockTime(23999L, TimeFormat.HOUR_24));
        assertEquals("06:00", CoordsHudFormatter.formatClockTime(24000L * 14L, TimeFormat.HOUR_24));

        assertEquals("06:00 AM", CoordsHudFormatter.formatClockTime(0L, TimeFormat.HOUR_12));
        assertEquals("07:21 AM", CoordsHudFormatter.formatClockTime(1350L, TimeFormat.HOUR_12));
        assertEquals("12:00 PM", CoordsHudFormatter.formatClockTime(6000L, TimeFormat.HOUR_12));
        assertEquals("06:00 PM", CoordsHudFormatter.formatClockTime(12000L, TimeFormat.HOUR_12));
        assertEquals("12:00 AM", CoordsHudFormatter.formatClockTime(18000L, TimeFormat.HOUR_12));
    }

    @Test
    void defaultHudTextMatchesVanillaTweaksExactly() {
        CoordsHudConfig cfg = new CoordsHudConfig();
        Component hud = CoordsHudFormatter.buildHudComponent(
            cfg,
            78,
            70,
            -215,
            270.0f,
            1350L,
            "overworld",
            Component.literal("Plains")
        );
        assertEquals("XYZ: 78 70 -215  E    07:21", hud.getString());
    }

    @Test
    void customElementOrderAndExtraFieldsWork() {
        CoordsHudConfig cfg = new CoordsHudConfig();
        cfg.elementOrder = HudElementOrder.TIME_XYZ_DIR;
        cfg.showNetherCoords = true;
        cfg.showDayCount = true;
        cfg.showBiome = true;

        Component hud = CoordsHudFormatter.buildHudComponent(
            cfg,
            80,
            64,
            -160,
            180.0f,
            24000L * 5L + 6000L,
            "overworld",
            Component.literal("Cherry Grove")
        );
        assertEquals("12:00  XYZ: 80 64 -160 (N: 10 -20)  N  Day 5  Cherry Grove", hud.getString());
    }

    @Test
    void netherConversionAndBiomeFormatter() {
        assertEquals("(N: 9 -27)", CoordsHudFormatter.formatConvertedDimensionCoords(78, -215, "overworld"));
        assertEquals("(OW: 80 -160)", CoordsHudFormatter.formatConvertedDimensionCoords(10, -20, "the_nether"));
        assertNull(CoordsHudFormatter.formatConvertedDimensionCoords(10, 20, "the_end"));
        assertEquals("Cherry Grove", CoordsHudFormatter.formatBiomePath("cherry_grove"));
    }

    @Test
    void screenPositionPresetsAndOffsets() {
        int[] hotbar = CoordsHudFormatter.computeScreenPosition(HudPosition.ABOVE_HOTBAR, 640, 360, 120, 9, 0, 0);
        assertArrayEquals(new int[] { 260, 292 }, hotbar);

        int[] topLeft = CoordsHudFormatter.computeScreenPosition(HudPosition.TOP_LEFT, 640, 360, 120, 9, 10, -4);
        assertArrayEquals(new int[] { 18, 4 }, topLeft);

        int[] bottomRight = CoordsHudFormatter.computeScreenPosition(HudPosition.BOTTOM_RIGHT, 640, 360, 120, 9, 0, 0);
        assertArrayEquals(new int[] { 512, 343 }, bottomRight);

        assertEquals(0x66000000, CoordsHudFormatter.computeBackgroundArgb(40));
        assertEquals(0x00000000, CoordsHudFormatter.computeBackgroundArgb(-50));
        assertEquals(0xFF000000, CoordsHudFormatter.computeBackgroundArgb(150));
    }

    @Test
    void configSaveLoadSanitizeAndReset(@TempDir Path tempDir) {
        Path file = tempDir.resolve("coordshud.json");

        CoordsHudConfig cfg = new CoordsHudConfig();
        cfg.enabled = false;
        cfg.updateIntervalTicks = 999;
        cfg.toggleNoticeDelayTicks = -10;
        cfg.offsetX = 500;
        cfg.offsetY = -500;
        cfg.backgroundOpacity = 120;
        cfg.position = HudPosition.TOP_RIGHT;
        cfg.elementOrder = HudElementOrder.DIR_TIME_XYZ;
        cfg.applyTheme(HudColorTheme.OCEAN_AQUA);
        cfg.save(file);

        CoordsHudConfig loaded = CoordsHudConfig.load(file);
        assertFalse(loaded.enabled);
        assertEquals(CoordsHudConfig.MAX_UPDATE_INTERVAL_TICKS, loaded.updateIntervalTicks);
        assertEquals(CoordsHudConfig.MIN_TOGGLE_DELAY_TICKS, loaded.toggleNoticeDelayTicks);
        assertEquals(CoordsHudConfig.MAX_OFFSET, loaded.offsetX);
        assertEquals(CoordsHudConfig.MIN_OFFSET, loaded.offsetY);
        assertEquals(CoordsHudConfig.MAX_BG_OPACITY, loaded.backgroundOpacity);
        assertEquals(HudPosition.TOP_RIGHT, loaded.position);
        assertEquals(HudElementOrder.DIR_TIME_XYZ, loaded.elementOrder);
        assertEquals(HudColor.AQUA, loaded.labelColor);
        assertEquals(HudColorTheme.OCEAN_AQUA, loaded.findMatchingTheme());

        loaded.resetToDefaults();
        assertTrue(loaded.enabled);
        assertEquals(HudPosition.ABOVE_HOTBAR, loaded.position);
        assertEquals(HudColor.GOLD, loaded.labelColor);
        assertEquals(HudColor.WHITE, loaded.coordsColor);
        assertEquals(HudColorTheme.VANILLA_GOLD, loaded.findMatchingTheme());
    }
}
