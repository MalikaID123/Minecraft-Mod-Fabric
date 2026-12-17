package com.custom.gravestone;

import com.custom.gravestone.config.GravestoneConfig;
import com.custom.gravestone.death.InventoryRestoreLogic;
import com.custom.gravestone.death.ObituaryPagination;
import com.custom.gravestone.util.GravePlacementHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GravestoneLogicTest {

    private static List<String> filledList(int size, String value) {
        return new ArrayList<>(Collections.nCopies(size, value));
    }

    private static boolean addToFirstEmptySlot(List<String> main, String item) {
        for (int i = 0; i < main.size(); i++) {
            if (main.get(i).isEmpty()) {
                main.set(i, item);
                return true;
            }
        }
        return false;
    }

    @Test
    void restoreSlotsRestoresExactIndicesAndRelocatesDisplacedItems() {
        List<String> targetMain = filledList(36, "");
        targetMain.set(0, "wooden_sword_new");
        targetMain.set(5, "bread_new");

        List<String> targetArmor = filledList(4, "");
        targetArmor.set(3, "leather_helmet_new");

        List<String> targetOffhand = filledList(1, "");
        targetOffhand.set(0, "torch_new");

        List<String> savedMain = filledList(36, "");
        savedMain.set(0, "netherite_sword");
        savedMain.set(1, "diamond_pickaxe");

        List<String> savedArmor = filledList(4, "");
        savedArmor.set(0, "netherite_boots");
        savedArmor.set(3, "netherite_helmet");

        List<String> savedOffhand = filledList(1, "");
        savedOffhand.set(0, "totem_of_undying");

        List<String> additional = new ArrayList<>(List.of("modded_ring"));

        List<String> overflow = InventoryRestoreLogic.restoreSlotsPure(
            targetMain,
            targetArmor,
            targetOffhand,
            savedMain,
            savedArmor,
            savedOffhand,
            additional,
            String::isEmpty,
            "",
            GravestoneLogicTest::addToFirstEmptySlot
        );

        assertTrue(overflow.isEmpty(), "Tidak boleh ada overflow ketika masih banyak slot kosong");
        // Item makam kembali tepat ke slot asli
        assertEquals("netherite_sword", targetMain.get(0));
        assertEquals("diamond_pickaxe", targetMain.get(1));
        assertEquals("bread_new", targetMain.get(5));
        assertEquals("netherite_boots", targetArmor.get(0));
        assertEquals("netherite_helmet", targetArmor.get(3));
        assertEquals("totem_of_undying", targetOffhand.get(0));

        // Item lama yang bentrok + additionalItems dipindahkan ke slot kosong
        assertTrue(targetMain.contains("wooden_sword_new"));
        assertTrue(targetMain.contains("leather_helmet_new"));
        assertTrue(targetMain.contains("torch_new"));
        assertTrue(targetMain.contains("modded_ring"));

        // Sumber makam dikosongkan agar tidak didrop ulang
        assertTrue(savedMain.stream().allMatch(String::isEmpty));
        assertTrue(savedArmor.stream().allMatch(String::isEmpty));
        assertTrue(savedOffhand.stream().allMatch(String::isEmpty));
        assertTrue(additional.isEmpty());
    }

    @Test
    void restoreSlotsReturnsOverflowWhenInventoryIsFull() {
        List<String> targetMain = filledList(4, "cobblestone");
        List<String> targetArmor = filledList(4, "");
        List<String> targetOffhand = filledList(1, "");

        List<String> savedMain = filledList(4, "");
        savedMain.set(0, "diamond_sword");
        savedMain.set(1, "golden_apple");

        List<String> savedArmor = filledList(4, "");
        List<String> savedOffhand = filledList(1, "");
        List<String> additional = new ArrayList<>(List.of("extra_emerald"));

        List<String> overflow = InventoryRestoreLogic.restoreSlotsPure(
            targetMain,
            targetArmor,
            targetOffhand,
            savedMain,
            savedArmor,
            savedOffhand,
            additional,
            String::isEmpty,
            "",
            GravestoneLogicTest::addToFirstEmptySlot
        );

        assertEquals("diamond_sword", targetMain.get(0));
        assertEquals("golden_apple", targetMain.get(1));
        assertEquals(3, overflow.size());
        assertTrue(overflow.contains("cobblestone"));
        assertTrue(overflow.contains("extra_emerald"));
    }

    @Test
    void paginationSplitsTenItemsPerPage() {
        ObituaryPagination<String> empty = new ObituaryPagination<>(List.of());
        assertEquals(0, empty.getPageCount());
        assertTrue(empty.getPage(0).isEmpty());

        List<String> exactTen = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            exactTen.add("item_" + i);
        }
        ObituaryPagination<String> onePage = new ObituaryPagination<>(exactTen);
        assertEquals(1, onePage.getPageCount());
        assertEquals(10, onePage.getPage(0).size());

        List<String> fortyOne = new ArrayList<>();
        for (int i = 0; i < 41; i++) {
            fortyOne.add("stack_" + i);
        }
        ObituaryPagination<String> fivePages = new ObituaryPagination<>(fortyOne);
        assertEquals(5, fivePages.getPageCount());
        assertEquals(10, fivePages.getPage(0).size());
        assertEquals(1, fivePages.getPage(4).size());
        assertEquals("stack_40", fivePages.getPage(4).get(0));
        // Clamping aman jika indeks melebihi batas
        assertEquals(fivePages.getPage(4), fivePages.getPage(99));
    }

    @Test
    void placementHelperHandlesNormalVoidSolidAndBuildLimit() {
        // Langsung replaceable di Y kematian
        assertEquals(64, GravePlacementHelper.findPlacementY(64, -64, 319, y -> y == 64));

        // Mencari ke atas melewati blok solid
        assertEquals(70, GravePlacementHelper.findPlacementY(64, -64, 319, y -> y >= 70));

        // Void rescue: jatuh di Y=-120 -> mulai dari minY + 1 (-63)
        assertEquals(-63, GravePlacementHelper.findPlacementY(-120, -64, 319, y -> y == -63));

        // Void rescue melewati bedrock di -63 dan solid sampai -59
        assertEquals(-58, GravePlacementHelper.findPlacementY(-80, -64, 319, y -> y >= -58));

        // Tidak ada ruang kosong sampai batas langit
        assertNull(GravePlacementHelper.findPlacementY(310, -64, 319, y -> false));
    }

    @Test
    void configHexColorParsingAndPersistence(@TempDir Path tempDir) {
        assertEquals(0xFFFFFF, GravestoneConfig.parseHexRgb("FFFFFF", 0xFFFFFF));
        assertEquals(0x00FF88, GravestoneConfig.parseHexRgb("#00ff88", 0xFFFFFF));
        assertEquals(0x123456, GravestoneConfig.parseHexRgb("0x123456", 0xFFFFFF));
        assertEquals(0xABCDEF, GravestoneConfig.parseHexRgb("invalid", 0xABCDEF));
        assertEquals(0xABCDEF, GravestoneConfig.parseHexRgb("FFF", 0xABCDEF));
        assertTrue(GravestoneConfig.isValidHexRgb("A1B2C3"));
        assertTrue(GravestoneConfig.isValidHexRgb("#a1b2c3"));
        assertFalse(GravestoneConfig.isValidHexRgb("ZZZZZZ"));

        Path cfgFile = tempDir.resolve("gravestone.json");
        GravestoneConfig cfg = new GravestoneConfig();
        cfg.sneakPickup = true;
        cfg.onlyOwnersCanBreak = true;
        cfg.spawnGhost = true;
        cfg.graveTextColor = "#ffaa00";
        cfg.saveToPath(cfgFile);

        GravestoneConfig loaded = GravestoneConfig.loadFromPath(cfgFile);
        assertTrue(loaded.enableObituary);
        assertTrue(loaded.breakPickup);
        assertTrue(loaded.sneakPickup);
        assertTrue(loaded.onlyOwnersCanBreak);
        assertTrue(loaded.spawnGhost);
        assertTrue(loaded.friendlyGhost);
        assertTrue(loaded.renderSkull);
        assertEquals("FFAA00", loaded.graveTextColor);
        assertEquals(0xFFFFAA00, loaded.getGraveTextColorArgb());
        assertEquals(List.of(GravestoneConfig.DEFAULT_REPLACEABLE_TAG), loaded.replaceableBlocks);
    }
}
