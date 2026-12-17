package com.custom.autorefill.runtime;

import com.custom.autorefill.logic.AutoRefillLogic;
import com.custom.autorefill.logic.ItemMatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Mengeksekusi pertukaran slot secara atomik menggunakan paket standar vanilla
 * {@link ContainerInput#SWAP} melalui {@code MultiPlayerGameMode.handleContainerInput}.
 */
public final class InventorySwapExecutor {
    private InventorySwapExecutor() {
    }

    /**
     * Memindahkan item dari {@code sourceInvSlot} (indeks Inventory 0..35) ke tangan target.
     *
     * @param client             instance Minecraft client
     * @param sourceInvSlot      indeks slot sumber di {@link Inventory} (0..35)
     * @param targetHand         tangan tujuan ({@link InteractionHand#MAIN_HAND} atau {@link InteractionHand#OFF_HAND})
     * @param targetHotbarSlot   indeks hotbar tujuan (0..8) saat targetHand == MAIN_HAND
     * @param allowOpenContainer apakah swap diizinkan saat container screen lain sedang terbuka (khusus Totem darurat)
     * @return true jika perintah SWAP berhasil dikirim
     */
    public static boolean executeSwap(
        Minecraft client,
        int sourceInvSlot,
        InteractionHand targetHand,
        int targetHotbarSlot,
        boolean allowOpenContainer
    ) {
        if (client == null || client.player == null || client.gameMode == null || client.level == null) {
            return false;
        }
        LocalPlayer player = client.player;
        if (!player.isAlive() || player.hasInfiniteMaterials() || player.isSpectator()) {
            return false;
        }

        int targetButton = AutoRefillLogic.targetSwapButton(targetHand, targetHotbarSlot);
        if (targetButton == AutoRefillLogic.NOT_FOUND) {
            return false;
        }

        boolean hasScreenOpen = client.gui.screen() != null;
        boolean usingPlayerMenu = player.containerMenu == player.inventoryMenu;

        if (!allowOpenContainer && (hasScreenOpen || !usingPlayerMenu)) {
            return false;
        }

        AbstractContainerMenu activeMenu = player.containerMenu;
        if (activeMenu == null || !activeMenu.getCarried().isEmpty()) {
            return false;
        }

        int menuSlot;
        if (usingPlayerMenu) {
            menuSlot = AutoRefillLogic.inventoryIndexToMenuSlot(sourceInvSlot);
        } else {
            menuSlot = findMenuSlotForInventoryIndex(activeMenu, player.getInventory(), sourceInvSlot);
        }

        if (menuSlot < 0 || menuSlot >= activeMenu.slots.size()) {
            return false;
        }

        // Hindari swap slot yang sama dengan dirinya sendiri
        if (targetHand == InteractionHand.MAIN_HAND && sourceInvSlot == targetHotbarSlot) {
            return false;
        }

        client.gameMode.handleContainerInput(
            activeMenu.containerId,
            menuSlot,
            targetButton,
            ContainerInput.SWAP,
            player
        );
        return true;
    }

    /**
     * Mencari indeks slot pada {@link AbstractContainerMenu} yang mereferensikan indeks {@code invSlot}
     * di dalam {@link Inventory} pemain (berguna saat Chest/Barrel/Crafting Table sedang terbuka).
     */
    public static int findMenuSlotForInventoryIndex(
        AbstractContainerMenu menu,
        Inventory playerInventory,
        int invSlot
    ) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container == playerInventory && slot.getContainerSlot() == invSlot) {
                return slot.index;
            }
        }
        return AutoRefillLogic.NOT_FOUND;
    }

    /**
     * Menghitung sisa Totem cadangan di inventory (slot 0..35), tidak termasuk slot tangan target yang baru diisi.
     */
    public static int countRemainingSpareTotems(
        Inventory inventory,
        InteractionHand filledHand,
        int filledHotbarSlot
    ) {
        int count = 0;
        for (int slot = 0; slot < AutoRefillLogic.MAIN_INVENTORY_SIZE; slot++) {
            if (filledHand == InteractionHand.MAIN_HAND && slot == filledHotbarSlot) {
                continue;
            }
            ItemStack stack = inventory.getItem(slot);
            if (ItemMatcher.isTotem(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }
}
