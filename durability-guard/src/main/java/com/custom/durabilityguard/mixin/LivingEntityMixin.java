package com.custom.durabilityguard.mixin;

import com.custom.durabilityguard.DurabilityGuardFeedback;
import com.custom.durabilityguard.DurabilityGuardLogic;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    /**
     * Mencegah Shield yang terkunci pada durability 1 menangkis serangan.
     */
    @Inject(method = "getItemBlockingWith", at = @At("RETURN"), cancellable = true)
    private void durabilityguard$blockDepletedShield(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack blockingItem = cir.getReturnValue();
        if (blockingItem == null) {
            return;
        }
        if ((Object) this instanceof Player player
            && !DurabilityGuardLogic.isExemptCreative(player)
            && DurabilityGuardLogic.isLockedToolOrWeapon(blockingItem)) {
            cir.setReturnValue(null);
        }
    }

    /**
     * Menghentikan segera penggunaan item yang sedang ditahan (Shield, Brush, Spear charge,
     * Bow, Crossbow, Trident) jika menyentuh durability 1 di tengah aksi.
     */
    @Inject(method = "updateUsingItem", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$stopUsingLockedItem(ItemStack stack, CallbackInfo ci) {
        if ((Object) this instanceof Player player
            && !DurabilityGuardLogic.isExemptCreative(player)
            && DurabilityGuardLogic.isLockedToolOrWeapon(stack)) {
            player.stopUsingItem();
            DurabilityGuardFeedback.notifyToolLocked(player, stack);
            ci.cancel();
        }
    }

    /**
     * Meniadakan seluruh atribut dasar & atribut enchantment armor (Armor, Armor Toughness,
     * Knockback Resistance, Respiration, Aqua Affinity, Depth Strider, Soul Speed, Swift Sneak,
     * Fire/Blast Protection attributes, serta location effects seperti Frost Walker) saat armor
     * menyentuh durability 1. Begitu diperbaiki via Mending/Anvil ke durability >= 2,
     * collectEquipmentChanges otomatis memulihkan seluruh atribut & HUD armor bar.
     */
    @Redirect(
        method = "collectEquipmentChanges",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBroken()Z")
    )
    private boolean durabilityguard$treatDepletedArmorAsBrokenForAttributes(ItemStack stack) {
        return stack.isBroken() || DurabilityGuardLogic.isDepletedArmor(stack);
    }

    /**
     * Meniadakan reduksi damage 25% dari falling block (Anvil/Stalactite) pada helm yang durability-nya 1.
     */
    @Redirect(
        method = "hurtServer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z")
    )
    private boolean durabilityguard$treatDepletedHelmetAsEmpty(ItemStack helmet) {
        return helmet.isEmpty() || DurabilityGuardLogic.isDepletedArmor(helmet);
    }

    /**
     * Melewati pengurangan durability berulang pada kepingan armor yang memang sudah berada
     * pada status nonaktif di durability 1 (sehingga tidak memicu spam kriteria/notifikasi).
     * Kepingan yang durability-nya >= 2 tetap terkena damage normal dan di-clamp aman di 1.
     */
    @Redirect(
        method = "doHurtEquipment",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"
        )
    )
    private void durabilityguard$skipDamageOnAlreadyDepletedArmor(
        ItemStack stack,
        int amount,
        LivingEntity entity,
        EquipmentSlot slot
    ) {
        if (DurabilityGuardLogic.isDepletedArmor(stack)) {
            return;
        }
        stack.hurtAndBreak(amount, entity, slot);
    }
}
