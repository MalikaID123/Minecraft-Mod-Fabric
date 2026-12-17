package com.custom.autorefill;

import com.custom.autorefill.config.AutoRefillConfig;
import com.custom.autorefill.config.ItemMatchMode;
import com.custom.autorefill.config.StackPreference;
import com.custom.autorefill.config.TotemMode;
import com.custom.autorefill.logic.AutoRefillLogic;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoRefillLogicTest {

    private record FakeSlot(String itemId, int count) {
        static final FakeSlot EMPTY = new FakeSlot("", 0);
    }

    @Test
    void inventoryIndexToMenuSlotMapsHotbarAndBackpackCorrectly() {
        // Hotbar 0..8 -> InventoryMenu 36..44
        for (int i = 0; i < 9; i++) {
            assertEquals(InventoryMenu.USE_ROW_SLOT_START + i, AutoRefillLogic.inventoryIndexToMenuSlot(i));
        }
        // Main inventory / backpack 9..35 -> InventoryMenu 9..35
        for (int i = 9; i < 36; i++) {
            assertEquals(i, AutoRefillLogic.inventoryIndexToMenuSlot(i));
        }
        // Out of range
        assertEquals(AutoRefillLogic.NOT_FOUND, AutoRefillLogic.inventoryIndexToMenuSlot(-1));
        assertEquals(AutoRefillLogic.NOT_FOUND, AutoRefillLogic.inventoryIndexToMenuSlot(36));
        assertEquals(AutoRefillLogic.NOT_FOUND, AutoRefillLogic.inventoryIndexToMenuSlot(40));
    }

    @Test
    void targetSwapButtonReturnsSelectedHotbarOrOffhand() {
        for (int slot = 0; slot < 9; slot++) {
            assertEquals(slot, AutoRefillLogic.targetSwapButton(InteractionHand.MAIN_HAND, slot));
        }
        assertEquals(AutoRefillLogic.NOT_FOUND, AutoRefillLogic.targetSwapButton(InteractionHand.MAIN_HAND, -1));
        assertEquals(AutoRefillLogic.NOT_FOUND, AutoRefillLogic.targetSwapButton(InteractionHand.MAIN_HAND, 9));
        assertEquals(Inventory.SLOT_OFFHAND, AutoRefillLogic.targetSwapButton(InteractionHand.OFF_HAND, 0));
        assertEquals(Inventory.SLOT_OFFHAND, AutoRefillLogic.targetSwapButton(InteractionHand.OFF_HAND, 8));
    }

    @Test
    void findBestSlotPrioritizesBackpackBeforeHotbar() {
        FakeSlot[] inv = emptyInventory();
        inv[2] = new FakeSlot("cobblestone", 64); // hotbar
        inv[14] = new FakeSlot("cobblestone", 12); // backpack

        int found = AutoRefillLogic.findBestSlot(
            inv.length,
            i -> inv[i],
            s -> "cobblestone".equals(s.itemId()),
            FakeSlot::count,
            0,
            true,
            StackPreference.LARGEST_FIRST
        );

        // Backpack tetap diprioritaskan agar susunan hotbar tidak berubah
        assertEquals(14, found);
    }

    @Test
    void findBestSlotRespectsStackPreferencesInBackpack() {
        FakeSlot[] inv = emptyInventory();
        inv[10] = new FakeSlot("oak_planks", 16);
        inv[18] = new FakeSlot("oak_planks", 64);
        inv[25] = new FakeSlot("oak_planks", 4);

        assertEquals(18, AutoRefillLogic.findBestSlot(
            inv.length, i -> inv[i], s -> "oak_planks".equals(s.itemId()), FakeSlot::count,
            0, false, StackPreference.LARGEST_FIRST
        ));
        assertEquals(25, AutoRefillLogic.findBestSlot(
            inv.length, i -> inv[i], s -> "oak_planks".equals(s.itemId()), FakeSlot::count,
            0, false, StackPreference.SMALLEST_FIRST
        ));
        assertEquals(10, AutoRefillLogic.findBestSlot(
            inv.length, i -> inv[i], s -> "oak_planks".equals(s.itemId()), FakeSlot::count,
            0, false, StackPreference.FIRST_SLOT
        ));
    }

    @Test
    void findBestSlotHotbarFallbackExcludesSelectedSlot() {
        FakeSlot[] inv = emptyInventory();
        inv[3] = new FakeSlot("torch", 32); // excluded slot
        inv[7] = new FakeSlot("torch", 16); // other hotbar slot

        // Tanpa fallback -> tidak ditemukan (backpack kosong)
        assertEquals(AutoRefillLogic.NOT_FOUND, AutoRefillLogic.findBestSlot(
            inv.length, i -> inv[i], s -> "torch".equals(s.itemId()), FakeSlot::count,
            3, false, StackPreference.LARGEST_FIRST
        ));

        // Dengan fallback -> ambil slot hotbar 7, bukan slot 3 yang dikecualikan
        assertEquals(7, AutoRefillLogic.findBestSlot(
            inv.length, i -> inv[i], s -> "torch".equals(s.itemId()), FakeSlot::count,
            3, true, StackPreference.LARGEST_FIRST
        ));

        // Jika satu-satunya match ada di excluded slot -> NOT_FOUND
        inv[7] = FakeSlot.EMPTY;
        assertEquals(AutoRefillLogic.NOT_FOUND, AutoRefillLogic.findBestSlot(
            inv.length, i -> inv[i], s -> "torch".equals(s.itemId()), FakeSlot::count,
            3, true, StackPreference.LARGEST_FIRST
        ));
    }

    @Test
    void resolvePoppedTotemHandMatchesVanillaPriorityAndPacketOrder() {
        // Main hand memegang totem -> main hand menang (sama seperti LivingEntity.checkTotemDeathProtection)
        assertEquals(InteractionHand.MAIN_HAND, AutoRefillLogic.resolvePoppedTotemHand(
            true, true, true, true, false, false
        ));

        // Hanya offhand memegang totem -> offhand
        assertEquals(InteractionHand.OFF_HAND, AutoRefillLogic.resolvePoppedTotemHand(
            false, true, false, true, true, false
        ));

        // Server sudah lebih dulu mengosongkan offhand sebelum event 35 -> gunakan snapshot sebelumnya
        assertEquals(InteractionHand.OFF_HAND, AutoRefillLogic.resolvePoppedTotemHand(
            false, false, false, true, false, true
        ));

        // Server sudah lebih dulu mengosongkan main hand sebelum event 35 -> main hand
        assertEquals(InteractionHand.MAIN_HAND, AutoRefillLogic.resolvePoppedTotemHand(
            false, false, true, false, true, false
        ));
    }

    @Test
    void shouldTriggerProactiveTotemHandlesAllModesCorrectly() {
        // ON_POP tidak pernah memicu proactive equip
        assertFalse(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.ON_POP, false, true, 4.0f, 10, true));

        // Sudah memegang totem -> jangan trigger
        assertFalse(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.ALWAYS_OFFHAND, true, true, 20.0f, 10, true));
        assertFalse(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.LOW_HEALTH, true, true, 4.0f, 10, true));

        // ALWAYS_OFFHAND hanya aktif jika offhand kosong
        assertTrue(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.ALWAYS_OFFHAND, false, true, 20.0f, 10, false));
        assertFalse(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.ALWAYS_OFFHAND, false, false, 20.0f, 10, false));

        // LOW_HEALTH aktif bila HP <= threshold
        assertTrue(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.LOW_HEALTH, false, true, 10.0f, 10, false));
        assertFalse(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.LOW_HEALTH, false, true, 10.5f, 10, false));
        assertFalse(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.LOW_HEALTH, false, false, 6.0f, 10, false));
        assertTrue(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.LOW_HEALTH, false, false, 6.0f, 10, true));
        assertFalse(AutoRefillLogic.shouldTriggerProactiveTotem(TotemMode.LOW_HEALTH, false, true, 0.0f, 10, true));
    }

    @Test
    void configSaveLoadSanitizeAndCorruptFallback(@TempDir Path tempDir) throws IOException {
        Path cfgPath = tempDir.resolve("autorefill.json");

        // Load pertama membuat file default
        AutoRefillConfig created = AutoRefillConfig.load(cfgPath);
        assertTrue(Files.exists(cfgPath));
        assertTrue(created.enabled);
        assertEquals(1, created.refillDelayTicks);
        assertEquals(0, created.totemDelayTicks);
        assertEquals(TotemMode.ON_POP, created.totemMode);
        assertEquals(ItemMatchMode.EXACT_COMPONENTS, created.itemMatchMode);

        // Uji clamp & sanitasi nilai out-of-range + null enum
        created.refillDelayTicks = 999;
        created.totemDelayTicks = -5;
        created.totemLowHealthThreshold = 100;
        created.itemMatchMode = null;
        created.stackPreference = null;
        created.totemMode = null;
        created.save(cfgPath);

        AutoRefillConfig reloaded = AutoRefillConfig.load(cfgPath);
        assertEquals(AutoRefillConfig.MAX_DELAY_TICKS, reloaded.refillDelayTicks);
        assertEquals(AutoRefillConfig.MIN_DELAY_TICKS, reloaded.totemDelayTicks);
        assertEquals(AutoRefillConfig.MAX_LOW_HEALTH_THRESHOLD, reloaded.totemLowHealthThreshold);
        assertEquals(ItemMatchMode.EXACT_COMPONENTS, reloaded.itemMatchMode);
        assertEquals(StackPreference.LARGEST_FIRST, reloaded.stackPreference);
        assertEquals(TotemMode.ON_POP, reloaded.totemMode);

        // Uji resetToDefaults
        reloaded.enabled = false;
        reloaded.totemMode = TotemMode.ALWAYS_OFFHAND;
        reloaded.resetToDefaults();
        assertTrue(reloaded.enabled);
        assertEquals(TotemMode.ON_POP, reloaded.totemMode);

        // Uji fallback file JSON rusak
        Files.writeString(cfgPath, "{ broken json !!!", StandardCharsets.UTF_8);
        AutoRefillConfig recovered = AutoRefillConfig.load(cfgPath);
        assertTrue(recovered.enabled);
        assertEquals(1, recovered.refillDelayTicks);
    }

    private static FakeSlot[] emptyInventory() {
        FakeSlot[] slots = new FakeSlot[AutoRefillLogic.MAIN_INVENTORY_SIZE];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = FakeSlot.EMPTY;
        }
        return slots;
    }
}
