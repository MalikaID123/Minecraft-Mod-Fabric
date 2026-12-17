package com.custom.autorefill.logic;

import com.custom.autorefill.config.ItemMatchMode;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Utilitas klasifikasi & pencocokan {@link ItemStack} untuk Minecraft 26.3.
 */
public final class ItemMatcher {
    private ItemMatcher() {
    }

    /**
     * Mengembalikan true jika stack adalah Totem of Undying atau item apa pun yang memiliki
     * komponen {@link DataComponents#DEATH_PROTECTION} (konsisten dengan LivingEntity.checkTotemDeathProtection).
     */
    public static boolean isTotem(ItemStack stack) {
        return stack != null
            && !stack.isEmpty()
            && (stack.is(Items.TOTEM_OF_UNDYING) || stack.has(DataComponents.DEATH_PROTECTION));
    }

    /**
     * Item memenuhi syarat auto-refill block/item biasa jika tidak kosong, bukan item durability
     * (tool/weapon/armor), dan bukan Totem (Totem ditangani jalur Auto Switch Totem khusus).
     */
    public static boolean isEligibleForAutoRefill(ItemStack stack) {
        return stack != null
            && !stack.isEmpty()
            && !stack.isDamageableItem()
            && !isTotem(stack);
    }

    /**
     * Membandingkan item kandidat di inventory dengan snapshot item yang baru saja habis di tangan.
     */
    public static boolean matches(ItemStack candidate, ItemStack template, ItemMatchMode mode) {
        if (candidate == null || template == null || candidate.isEmpty() || template.isEmpty()) {
            return false;
        }
        ItemMatchMode effective = mode != null ? mode : ItemMatchMode.EXACT_COMPONENTS;
        return switch (effective) {
            case EXACT_COMPONENTS -> ItemStack.isSameItemSameComponents(candidate, template);
            case SAME_ITEM -> ItemStack.isSameItem(candidate, template);
        };
    }
}
