package com.custom.gravestone.death;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Logika pengembalian item dari makam / perintah /restore ke slot inventaris asli pemain.
 * Menyediakan helper murni generik (untuk unit test tanpa bootstrap registry Minecraft)
 * serta jembatan langsung ke Inventory & EntityEquipment Minecraft 26.3.
 */
public final class InventoryRestoreLogic {

    private InventoryRestoreLogic() {
    }

    /**
     * Memulihkan seluruh item dari {@link DeathRecord} ke slot asli pemain (main 0..35, armor, offhand),
     * memindahkan item yang bentrok dan additionalItems ke slot kosong, lalu mengembalikan sisa overflow
     * untuk dijatuhkan di dunia. Item di dalam {@code death} dikosongkan agar tidak didrop ulang.
     */
    public static NonNullList<ItemStack> restoreIntoPlayerInventory(Player player, DeathRecord death) {
        Inventory inv = player.getInventory();
        NonNullList<ItemStack> targetMain = inv.getNonEquipmentItems();

        List<ItemStack> targetArmor = new ArrayList<>(DeathRecord.ARMOR_SLOTS.length);
        for (EquipmentSlot slot : DeathRecord.ARMOR_SLOTS) {
            targetArmor.add(player.getItemBySlot(slot));
        }

        List<ItemStack> targetOffhand = new ArrayList<>(1);
        targetOffhand.add(player.getItemBySlot(EquipmentSlot.OFFHAND));

        List<ItemStack> displaced = new ArrayList<>();
        fillSlots(displaced, death.getMainInventory(), targetMain, ItemStack::isEmpty, ItemStack.EMPTY);
        fillSlots(displaced, death.getArmorInventory(), targetArmor, ItemStack::isEmpty, ItemStack.EMPTY);
        fillSlots(displaced, death.getOffHandInventory(), targetOffhand, ItemStack::isEmpty, ItemStack.EMPTY);

        // Terapkan kembali armor & offhand ke EntityEquipment player
        for (int i = 0; i < DeathRecord.ARMOR_SLOTS.length; i++) {
            player.setItemSlot(DeathRecord.ARMOR_SLOTS[i], targetArmor.get(i));
        }
        player.setItemSlot(EquipmentSlot.OFFHAND, targetOffhand.get(0));

        for (ItemStack extra : death.getAdditionalItems()) {
            if (extra != null && !extra.isEmpty()) {
                displaced.add(extra);
            }
        }
        death.getAdditionalItems().clear();

        NonNullList<ItemStack> overflow = NonNullList.create();
        for (ItemStack stack : displaced) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            if (!inv.add(stack) && !stack.isEmpty()) {
                overflow.add(stack);
            }
        }

        inv.setChanged();
        return overflow;
    }

    /**
     * Menambahkan seluruh item dari {@link DeathRecord} (salinan aman) ke slot yang tersedia pada pemain,
     * dan mengembalikan sisa yang tidak muat.
     */
    public static NonNullList<ItemStack> addAllToPlayerInventory(Player player, DeathRecord death) {
        Inventory inv = player.getInventory();
        NonNullList<ItemStack> overflow = NonNullList.create();
        for (ItemStack stack : death.getAllNonEmptyItems()) {
            ItemStack copy = stack.copy();
            if (!inv.add(copy) && !copy.isEmpty()) {
                overflow.add(copy);
            }
        }
        inv.setChanged();
        return overflow;
    }

    /**
     * Algoritma murni pengembalian per-slot (dapat diuji di JUnit tanpa objek Minecraft).
     *
     * @return daftar item overflow yang gagal masuk ke slot kosong mana pun.
     */
    public static <T> List<T> restoreSlotsPure(
        List<T> targetMain,
        List<T> targetArmor,
        List<T> targetOffhand,
        List<T> savedMain,
        List<T> savedArmor,
        List<T> savedOffhand,
        List<T> additionalItems,
        Predicate<T> isEmpty,
        T emptyValue,
        BiPredicate<List<T>, T> fallbackAdder
    ) {
        List<T> displaced = new ArrayList<>();
        fillSlots(displaced, savedMain, targetMain, isEmpty, emptyValue);
        fillSlots(displaced, savedArmor, targetArmor, isEmpty, emptyValue);
        fillSlots(displaced, savedOffhand, targetOffhand, isEmpty, emptyValue);

        for (T extra : additionalItems) {
            if (extra != null && !isEmpty.test(extra)) {
                displaced.add(extra);
            }
        }
        additionalItems.clear();

        List<T> overflow = new ArrayList<>();
        for (T item : displaced) {
            if (item == null || isEmpty.test(item)) {
                continue;
            }
            if (!fallbackAdder.test(targetMain, item)) {
                overflow.add(item);
            }
        }
        return overflow;
    }

    /**
     * Memindahkan setiap item non-kosong dari {@code source} ke indeks identik pada {@code target}.
     * Jika slot tujuan sudah terisi, item lama pada slot tujuan dipindahkan ke {@code displacedOut}.
     */
    public static <T> void fillSlots(
        List<T> displacedOut,
        List<T> source,
        List<T> target,
        Predicate<T> isEmpty,
        T emptyValue
    ) {
        int len = Math.min(source.size(), target.size());
        for (int i = 0; i < len; i++) {
            T saved = source.get(i);
            if (saved == null || isEmpty.test(saved)) {
                continue;
            }
            T existing = target.get(i);
            if (existing != null && !isEmpty.test(existing)) {
                displacedOut.add(existing);
            }
            source.set(i, emptyValue);
            target.set(i, saved);
        }
    }
}
