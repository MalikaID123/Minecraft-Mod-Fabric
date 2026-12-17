package com.custom.durabilityguard;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.FoodOnAStickItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Aturan inti Durability Guard untuk 18 kategori tool/weapon serta seluruh Armor
 * yang memiliki enchantment Mending, Unbreaking, atau keduanya pada level berapapun (>= 1).
 */
public final class DurabilityGuardLogic {

    private DurabilityGuardLogic() {
    }

    /**
     * Mengecek apakah item termasuk kategori Armor (Helmet, Chestplate, Leggings, Boots,
     * Turtle Helmet, dan modded armor yang terdaftar di tag armor).
     */
    public static boolean isArmor(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(ItemTags.HEAD_ARMOR)
            || stack.is(ItemTags.CHEST_ARMOR)
            || stack.is(ItemTags.LEG_ARMOR)
            || stack.is(ItemTags.FOOT_ARMOR)
            || stack.is(ItemTags.ARMOR_ENCHANTABLE);
    }

    /**
     * Mengecek apakah item termasuk salah satu dari 18 kategori tool/weapon yang didukung:
     * axes, pickaxes, shovels, hoes, spears, swords, fishing rods, carrot on a stick,
     * warped fungus on a stick, flint and steel, bow, trident, elytra, shield, crossbow,
     * brush, shears, dan mace.
     */
    public static boolean isSupportedToolOrWeapon(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || isArmor(stack)) {
            return false;
        }

        if (stack.is(ItemTags.AXES)
            || stack.is(ItemTags.PICKAXES)
            || stack.is(ItemTags.SHOVELS)
            || stack.is(ItemTags.HOES)
            || stack.is(ItemTags.SPEARS)
            || stack.is(ItemTags.SWORDS)) {
            return true;
        }

        Item item = stack.getItem();
        if (stack.is(Items.FISHING_ROD) || item instanceof FishingRodItem) {
            return true;
        }
        if (stack.is(Items.CARROT_ON_A_STICK)
            || stack.is(Items.WARPED_FUNGUS_ON_A_STICK)
            || item instanceof FoodOnAStickItem<?>) {
            return true;
        }
        if (stack.is(Items.FLINT_AND_STEEL) || item instanceof FlintAndSteelItem) {
            return true;
        }
        if (stack.is(Items.BOW) || item instanceof BowItem) {
            return true;
        }
        if (stack.is(Items.TRIDENT) || item instanceof TridentItem) {
            return true;
        }
        if (stack.is(Items.ELYTRA) || stack.has(DataComponents.GLIDER)) {
            return true;
        }
        if (stack.is(Items.SHIELD) || item instanceof ShieldItem || stack.has(DataComponents.BLOCKS_ATTACKS)) {
            return true;
        }
        if (stack.is(Items.CROSSBOW) || item instanceof CrossbowItem) {
            return true;
        }
        if (stack.is(Items.BRUSH) || item instanceof BrushItem) {
            return true;
        }
        if (stack.is(Items.SHEARS) || item instanceof ShearsItem) {
            return true;
        }
        return stack.is(Items.MACE) || item instanceof MaceItem;
    }

    /**
     * Mengecek apakah suatu ResourceKey enchantment adalah Mending atau Unbreaking.
     */
    public static boolean isMendingOrUnbreakingKey(@Nullable ResourceKey<Enchantment> key) {
        return Enchantments.MENDING.equals(key) || Enchantments.UNBREAKING.equals(key);
    }

    /**
     * Mengecek apakah Holder enchantment adalah Mending atau Unbreaking.
     */
    public static boolean isMendingOrUnbreaking(@Nullable Holder<Enchantment> holder) {
        return holder != null && (holder.is(Enchantments.MENDING) || holder.is(Enchantments.UNBREAKING));
    }

    /**
     * Versi murni (untuk unit test) guna memeriksa map enchantment.
     */
    public static boolean hasProtectionEnchantmentMap(@Nullable Map<ResourceKey<Enchantment>, Integer> enchantments) {
        if (enchantments == null || enchantments.isEmpty()) {
            return false;
        }
        for (Map.Entry<ResourceKey<Enchantment>, Integer> entry : enchantments.entrySet()) {
            Integer level = entry.getValue();
            if (level != null && level > 0 && isMendingOrUnbreakingKey(entry.getKey())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mengecek apakah ItemStack memiliki Mending, Unbreaking, atau keduanya pada level >= 1.
     */
    public static boolean hasProtectionEnchantment(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ItemEnchantments enchantments = stack.getEnchantments();
        if (enchantments.isEmpty()) {
            return false;
        }
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getIntValue() > 0 && isMendingOrUnbreaking(entry.getKey())) {
                return true;
            }
        }
        return false;
    }

    public static boolean isProtectedToolOrWeapon(@Nullable ItemStack stack) {
        return stack != null
            && !stack.isEmpty()
            && stack.isDamageableItem()
            && stack.getMaxDamage() > 0
            && isSupportedToolOrWeapon(stack)
            && hasProtectionEnchantment(stack);
    }

    public static boolean isProtectedArmor(@Nullable ItemStack stack) {
        return stack != null
            && !stack.isEmpty()
            && stack.isDamageableItem()
            && stack.getMaxDamage() > 0
            && isArmor(stack)
            && hasProtectionEnchantment(stack);
    }

    /**
     * Mengembalikan true untuk seluruh item (18 tool/weapon + semua Armor) yang wajib
     * ditahan agar durability-nya tidak pernah menyentuh 0.
     */
    public static boolean isProtectedItem(@Nullable ItemStack stack) {
        return isProtectedToolOrWeapon(stack) || isProtectedArmor(stack);
    }

    /**
     * Mengembalikan true bila sisa durability berada pada <= 1.
     */
    public static boolean isDurabilityAtOrBelowOne(int damageValue, int maxDamage) {
        return maxDamage > 0 && (maxDamage - damageValue) <= 1;
    }

    public static boolean isDurabilityAtOrBelowOne(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isDamageableItem()) {
            return false;
        }
        return isDurabilityAtOrBelowOne(stack.getDamageValue(), stack.getMaxDamage());
    }

    /**
     * Menahan damageValue baru agar sisa durability minimal 1 (tidak pernah hancur ke 0).
     */
    public static int clampDamageValue(int newDamage, int maxDamage) {
        if (maxDamage <= 0) {
            return newDamage;
        }
        int maxAllowedDamage = Math.max(0, maxDamage - 1);
        return Math.min(newDamage, maxAllowedDamage);
    }

    /**
     * True jika item adalah salah satu dari 18 tool/weapon yang dilindungi dan kini terkunci di durability <= 1.
     */
    public static boolean isLockedToolOrWeapon(@Nullable ItemStack stack) {
        return isProtectedToolOrWeapon(stack) && isDurabilityAtOrBelowOne(stack);
    }

    /**
     * True jika item adalah Armor yang dilindungi dan durability-nya berada di <= 1
     * sehingga seluruh pertahanan & enchantment-nya (kecuali Mending & Unbreaking) harus dinonaktifkan.
     */
    public static boolean isDepletedArmor(@Nullable ItemStack stack) {
        return isProtectedArmor(stack) && isDurabilityAtOrBelowOne(stack);
    }

    /**
     * Menentukan apakah efek suatu enchantment pada armor harus ditiadakan pada durability 1.
     * Mending dan Unbreaking SELALU dikecualikan agar perbaikan lewat XP orb tetap berfungsi.
     */
    public static boolean shouldSuppressArmorEnchantment(
        @Nullable ItemStack stack,
        @Nullable Holder<Enchantment> enchantment
    ) {
        return isDepletedArmor(stack) && !isMendingOrUnbreaking(enchantment);
    }

    /**
     * Versi murni (untuk unit test) dari shouldSuppressArmorEnchantment.
     */
    public static boolean shouldSuppressArmorEnchantmentKey(
        boolean isDepletedArmor,
        @Nullable ResourceKey<Enchantment> enchantmentKey
    ) {
        return isDepletedArmor && !isMendingOrUnbreakingKey(enchantmentKey);
    }

    /**
     * Menentukan apakah klik-kanan ItemStack.use harus diblokir untuk tool/weapon terkunci.
     * - Elytra tetap boleh di-klik kanan untuk dipakai/dilepas (gliding sudah diblokir vanilla di durability 1).
     * - Fishing Rod yang kailnya sudah terlempar (player.fishing != null) tetap boleh ditarik kembali
     *   agar kail tidak tersangkut (clamp di applyDamage menjamin tidak pecah).
     * - Armor tidak diblokir di sini agar tetap bisa dipakai untuk perbaikan Mending.
     */
    public static boolean isLockedForRightClickUse(@Nullable ItemStack stack, @Nullable Player player) {
        if (!isLockedToolOrWeapon(stack)) {
            return false;
        }
        if (stack.is(Items.ELYTRA) || stack.has(DataComponents.GLIDER)) {
            return false;
        }
        if ((stack.is(Items.FISHING_ROD) || stack.getItem() instanceof FishingRodItem)
            && player != null
            && player.fishing != null) {
            return false;
        }
        return true;
    }

    /**
     * Menentukan apakah interaksi klik-kanan langsung ke entitas (seperti Brush ke Armadillo,
     * Flint & Steel ke Creeper, dan Shears ke Sheep/Mooshroom/Snow Golem/Bogged/Wolf/Leash/Saddle)
     * harus diblokir sebelum Mob.mobInteract dijalankan.
     * Tool lain seperti Pickaxe/Sword tetap dibiarkan agar player bisa trade Villager / naik kuda.
     */
    public static boolean isLockedForEntityInteract(@Nullable ItemStack stack) {
        if (!isLockedToolOrWeapon(stack)) {
            return false;
        }
        Item item = stack.getItem();
        return stack.is(Items.BRUSH)
            || item instanceof BrushItem
            || stack.is(Items.FLINT_AND_STEEL)
            || item instanceof FlintAndSteelItem
            || stack.is(Items.SHEARS)
            || item instanceof ShearsItem;
    }

    public static boolean isExemptCreative(@Nullable Player player) {
        return player != null && player.hasInfiniteMaterials();
    }
}
