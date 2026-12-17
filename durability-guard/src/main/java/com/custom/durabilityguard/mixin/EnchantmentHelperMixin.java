package com.custom.durabilityguard.mixin;

import com.custom.durabilityguard.DurabilityGuardLogic;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {

    @Unique
    private static EnchantmentHelper.EnchantmentInSlotVisitor durabilityguard$wrapVisitor(
        EnchantmentHelper.EnchantmentInSlotVisitor original
    ) {
        return (enchantment, level, itemInUse) -> {
            if (DurabilityGuardLogic.shouldSuppressArmorEnchantment(itemInUse.itemStack(), enchantment)) {
                return;
            }
            original.accept(enchantment, level, itemInUse);
        };
    }

    /**
     * Menonaktifkan semua efek enchantment pada armor durability 1 (Protection, Fire/Blast/Projectile
     * Protection, Feather Falling, Thorns, Frost Walker, Soul Speed, damage immunity, tick effects)
     * KECUALI Mending dan Unbreaking.
     * Tidak menyentuh stopLocationBasedEffects, getRandomItemWith (Mending), modifyDurabilityToRepairFromXp,
     * maupun processDurabilityChange (Unbreaking).
     */
    @ModifyArg(
        method = {
            "getDamageProtection",
            "isImmuneToDamage",
            "doPostAttackEffectsWithItemSourceOnBreak",
            "runLocationChangedEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)V",
            "tickEffects"
        },
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;runIterationOnEquipment(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V"
        ),
        index = 1
    )
    private static EnchantmentHelper.EnchantmentInSlotVisitor durabilityguard$filterEquipmentEffects(
        EnchantmentHelper.EnchantmentInSlotVisitor visitor
    ) {
        return durabilityguard$wrapVisitor(visitor);
    }

    @ModifyArg(
        method = "runLocationChangedEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V"
        ),
        index = 3
    )
    private static EnchantmentHelper.EnchantmentInSlotVisitor durabilityguard$filterSingleSlotLocationEffects(
        EnchantmentHelper.EnchantmentInSlotVisitor visitor
    ) {
        return durabilityguard$wrapVisitor(visitor);
    }

    /**
     * Memastikan pemanggilan EnchantmentHelper.getEnchantmentLevel(enchantment, entity)
     * mengabaikan kepingan armor durability 1 untuk semua enchantment kecuali Mending & Unbreaking.
     */
    @Redirect(
        method = "getEnchantmentLevel",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/core/Holder;Lnet/minecraft/world/item/ItemInstance;)I"
        )
    )
    private static int durabilityguard$filterGetEnchantmentLevel(
        Holder<Enchantment> enchantment,
        ItemInstance itemInstance
    ) {
        if (itemInstance instanceof ItemStack stack
            && DurabilityGuardLogic.shouldSuppressArmorEnchantment(stack, enchantment)) {
            return 0;
        }
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, itemInstance);
    }
}
