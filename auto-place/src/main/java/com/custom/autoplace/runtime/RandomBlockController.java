package com.custom.autoplace.runtime;

import com.custom.autoplace.AutoPlaceClient;
import com.custom.autoplace.config.AutoPlaceConfig;
import com.custom.autoplace.logic.RandomBlockSelector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Mengelola fitur Random Block Place saat pemasangan block manual (klik kanan)
 * serta utilitas pemindaian slot hotbar yang berisi block valid.
 */
public final class RandomBlockController {
    private RandomBlockController() {
    }

    /**
     * Mengembalikan true jika ItemStack adalah block yang dapat dipasang di dunia.
     */
    public static boolean isPlaceableBlock(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof BlockItem;
    }

    /**
     * Memindai 9 slot hotbar (0..8) untuk menandai slot mana saja yang berisi block valid.
     *
     * @param inventory       inventory pemain
     * @param excludedBlock   opsional; jika non-null, slot berisi block yang sama persis akan dianggap tidak valid
     */
    public static boolean[] scanValidHotbarBlockSlots(Inventory inventory, Block excludedBlock) {
        boolean[] valid = new boolean[RandomBlockSelector.HOTBAR_SIZE];
        if (inventory == null) {
            return valid;
        }
        for (int slot = 0; slot < RandomBlockSelector.HOTBAR_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!isPlaceableBlock(stack)) {
                continue;
            }
            if (excludedBlock != null && ((BlockItem) stack.getItem()).getBlock() == excludedBlock) {
                continue;
            }
            valid[slot] = true;
        }
        return valid;
    }

    /**
     * Memilih satu slot hotbar secara acak berbobot dari slot yang dipilih dan berisi block valid.
     */
    public static int pickNextHotbarSlot(AutoPlaceConfig config, Inventory inventory, Block excludedBlock) {
        if (config == null || inventory == null) {
            return RandomBlockSelector.NOT_FOUND;
        }
        boolean[] validSlots = scanValidHotbarBlockSlots(inventory, excludedBlock);
        return RandomBlockSelector.pickWeightedSlot(
            config.selectedSlots,
            config.slotPercentages,
            validSlots,
            () -> ThreadLocalRandom.current().nextDouble()
        );
    }

    /**
     * Menangkap snapshot sebelum aksi klik kanan manual (useItemOn).
     */
    public static ManualPlaceSnapshot captureBeforePlace(LocalPlayer player, InteractionHand hand) {
        AutoPlaceConfig config = AutoPlaceClient.getConfig();
        if (config == null || !config.randomBlockEnabled || !config.randomOnManualPlace || player == null) {
            return null;
        }
        if (hand != InteractionHand.MAIN_HAND || !player.isAlive() || player.isSpectator()) {
            return null;
        }

        int currentSlot = player.getInventory().getSelectedSlot();
        if (config.onlyWhenHoldingSelectedSlot && !config.isSlotSelected(currentSlot)) {
            return null;
        }

        ItemStack mainHand = player.getMainHandItem();
        if (!isPlaceableBlock(mainHand)) {
            return null;
        }

        return new ManualPlaceSnapshot(currentSlot, mainHand.getCount(), player.hasInfiniteMaterials());
    }

    /**
     * Mengevaluasi hasil klik kanan manual; jika block benar-benar terpasang, memindahkan
     * pilihan hotbar ke slot acak berikutnya sesuai persentase (melewati slot kosong/non-block).
     */
    public static void handleAfterPlace(
        Minecraft client,
        LocalPlayer player,
        ManualPlaceSnapshot snapshot,
        InteractionResult result
    ) {
        if (snapshot == null || client == null || player == null || result == null || !result.consumesAction()) {
            return;
        }

        AutoPlaceConfig config = AutoPlaceClient.getConfig();
        if (config == null || !config.randomBlockEnabled || !config.randomOnManualPlace) {
            return;
        }
        if (!player.isAlive() || player.isSpectator() || client.gui.screen() != null) {
            return;
        }

        Inventory inventory = player.getInventory();
        if (inventory.getSelectedSlot() != snapshot.hotbarSlot()) {
            return;
        }

        // Di Survival, pastikan jumlah stack benar-benar berkurang (bukan sekadar interaksi Chest/Door/Button)
        if (!snapshot.creative()) {
            ItemStack after = inventory.getItem(snapshot.hotbarSlot());
            int countAfter = after.isEmpty() ? 0 : after.getCount();
            if (countAfter >= snapshot.countBefore()) {
                return;
            }
        }

        int nextSlot = pickNextHotbarSlot(config, inventory, null);
        if (nextSlot != RandomBlockSelector.NOT_FOUND && nextSlot != inventory.getSelectedSlot()) {
            inventory.setSelectedSlot(nextSlot);
        }
    }

    public record ManualPlaceSnapshot(
        int hotbarSlot,
        int countBefore,
        boolean creative
    ) {
    }
}
