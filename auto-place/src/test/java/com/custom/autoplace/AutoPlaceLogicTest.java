package com.custom.autoplace;

import com.custom.autoplace.config.AutoPlaceConfig;
import com.custom.autoplace.config.MarkerColor;
import com.custom.autoplace.logic.HotbarHudLayout;
import com.custom.autoplace.logic.RandomBlockSelector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoPlaceLogicTest {

    @Test
    void weightedSlotSelectionFollowsExactCumulativeBoundaries() {
        boolean[] selected = { true, true, true, false, false, false, false, false, false };
        int[] weights = { 50, 30, 20, 0, 0, 0, 0, 0, 0 };
        boolean[] valid = { true, true, true, true, true, true, true, true, true };

        assertEquals(0, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.0));
        assertEquals(0, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.499));
        assertEquals(1, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.50));
        assertEquals(1, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.799));
        assertEquals(2, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.80));
        assertEquals(2, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.999));
    }

    @Test
    void weightedSlotSelectionConvergesStatisticallyToConfiguredPercentages() {
        boolean[] selected = { true, false, true, false, true, false, false, false, false };
        int[] weights = { 50, 99, 30, 0, 20, 0, 0, 0, 0 };
        boolean[] valid = { true, true, true, true, true, true, true, true, true };

        Random rng = new Random(2026263L);
        int samples = 100_000;
        int[] counts = new int[9];

        for (int i = 0; i < samples; i++) {
            int chosen = RandomBlockSelector.pickWeightedSlot(selected, weights, valid, rng::nextDouble);
            counts[chosen]++;
        }

        assertEquals(0, counts[1], "Unselected slot must never be chosen");
        assertEquals(0.50, counts[0] / (double) samples, 0.01);
        assertEquals(0.30, counts[2] / (double) samples, 0.01);
        assertEquals(0.20, counts[4] / (double) samples, 0.01);
    }

    @Test
    void skipsEmptyOrNonBlockSlotsAndRenormalizesRemainingWeights() {
        boolean[] selected = { true, true, true, false, false, false, false, false, false };
        int[] weights = { 50, 30, 20, 0, 0, 0, 0, 0, 0 };
        // Slot 0 habis / bukan block -> tersisa slot 1 (30) dan slot 2 (20) => 60% / 40%
        boolean[] valid = { false, true, true, false, false, false, false, false, false };

        int[] effective = RandomBlockSelector.computeRoundedEffectivePercentages(selected, weights, valid);
        assertEquals(0, effective[0]);
        assertEquals(60, effective[1]);
        assertEquals(40, effective[2]);

        assertEquals(1, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.0));
        assertEquals(1, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.59));
        assertEquals(2, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.60));
        assertEquals(2, RandomBlockSelector.pickWeightedSlot(selected, weights, valid, () -> 0.99));
    }

    @Test
    void returnsNotFoundWhenNoEligibleBlockSlotsRemain() {
        boolean[] selected = { true, true, false, false, false, false, false, false, false };
        int[] weights = { 60, 40, 0, 0, 0, 0, 0, 0, 0 };
        boolean[] allEmpty = new boolean[9];

        assertEquals(
            RandomBlockSelector.NOT_FOUND,
            RandomBlockSelector.pickWeightedSlot(selected, weights, allEmpty, () -> 0.5)
        );

        int[] zeroWeights = new int[9];
        boolean[] allValid = { true, true, true, true, true, true, true, true, true };
        assertEquals(
            RandomBlockSelector.NOT_FOUND,
            RandomBlockSelector.pickWeightedSlot(selected, zeroWeights, allValid, () -> 0.5)
        );
    }

    @Test
    void distributeEquallyAlwaysSumsToExactHundred() {
        int[] testCounts = { 1, 2, 3, 4, 6, 7, 9 };
        for (int count : testCounts) {
            boolean[] selected = new boolean[9];
            int[] weights = new int[9];
            for (int i = 0; i < count; i++) {
                selected[i] = true;
            }
            RandomBlockSelector.distributeEqually(selected, weights);

            int sum = 0;
            for (int i = 0; i < 9; i++) {
                if (selected[i]) {
                    assertTrue(weights[i] > 0);
                    sum += weights[i];
                } else {
                    assertEquals(0, weights[i]);
                }
            }
            assertEquals(100, sum, "Sum must be exact 100 for count=" + count);
        }
    }

    @Test
    void normalizeToHundredPreservesRatiosAndSumsToHundred() {
        boolean[] selected = { true, true, true, false, false, false, false, false, false };
        int[] weights = { 10, 20, 10, 50, 0, 0, 0, 0, 0 };

        RandomBlockSelector.normalizeToHundred(selected, weights);
        assertArrayEquals(new int[] { 25, 50, 25, 0, 0, 0, 0, 0, 0 }, weights);

        // Jika semua bobot slot terpilih 0, jatuh ke pembagian rata
        int[] allZero = new int[9];
        RandomBlockSelector.normalizeToHundred(selected, allZero);
        assertArrayEquals(new int[] { 34, 33, 33, 0, 0, 0, 0, 0, 0 }, allZero);
    }

    @Test
    void configSaveLoadSanitizeAndToggleWorkCleanly(@TempDir Path tempDir) throws Exception {
        Path cfgPath = tempDir.resolve("autoplace.json");
        AutoPlaceConfig cfg = AutoPlaceConfig.load(cfgPath);
        assertTrue(Files.exists(cfgPath));
        assertTrue(cfg.autoPlaceEnabled);
        assertFalse(cfg.randomBlockEnabled);
        assertFalse(cfg.isCombinedRandomAutoPlaceActive());

        cfg.randomBlockEnabled = true;
        cfg.autoPlaceUseRandomHotbar = true;
        assertTrue(cfg.isCombinedRandomAutoPlaceActive());

        // Toggle slot 4 ON (awalnya 0%) -> harus otomatis mendapat bobot awal > 0
        cfg.toggleSlotSelection(4);
        assertTrue(cfg.isSlotSelected(4));
        assertTrue(cfg.slotPercentages[4] > 0);

        // Uji sanitasi nilai di luar rentang & warna null
        cfg.placeDelayTicks = 999;
        cfg.slotPercentages[0] = -15;
        cfg.slotPercentages[1] = 250;
        cfg.markerColor = null;
        cfg.save(cfgPath);

        AutoPlaceConfig reloaded = AutoPlaceConfig.load(cfgPath);
        assertEquals(AutoPlaceConfig.MAX_DELAY_TICKS, reloaded.placeDelayTicks);
        assertEquals(0, reloaded.slotPercentages[0]);
        assertEquals(100, reloaded.slotPercentages[1]);
        assertEquals(MarkerColor.AQUA, reloaded.markerColor);
        assertTrue(reloaded.isSlotSelected(4));

        reloaded.resetToDefaults();
        assertTrue(reloaded.autoPlaceEnabled);
        assertFalse(reloaded.randomBlockEnabled);
        assertEquals(3, reloaded.countSelectedSlots());
        assertEquals(100, reloaded.getRawSelectedWeightTotal());
    }

    @Test
    void hotbarHudLayoutMatchesVanillaGeometry() {
        // Resolusi GUI 854x480 -> halfWidth = 427
        assertEquals(337, HotbarHudLayout.slotCellX(854, 0));
        assertEquals(497, HotbarHudLayout.slotCellX(854, 8));
        assertEquals(459, HotbarHudLayout.slotCellY(480));
        assertEquals(339, HotbarHudLayout.slotItemX(854, 0));
        assertEquals(461, HotbarHudLayout.slotItemY(480));

        // Off-hand kiri & kanan pada 854x480 (halfWidth = 427)
        assertEquals(308, HotbarHudLayout.offhandCellX(854, true));
        assertEquals(526, HotbarHudLayout.offhandCellX(854, false));
        assertEquals(459, HotbarHudLayout.offhandCellY(480));
    }
}
