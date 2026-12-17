package com.custom.durabilityguard.mixin;

import com.custom.durabilityguard.DurabilityGuardFeedback;
import com.custom.durabilityguard.DurabilityGuardLogic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {

    /**
     * Memblokir semua serangan melee, sweep, maupun Mace smash attack saat weapon di mainhand terkunci.
     */
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockMeleeAttack(Entity target, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (DurabilityGuardLogic.isExemptCreative(self)) {
            return;
        }
        ItemStack weapon = self.getWeaponItem();
        if (DurabilityGuardLogic.isLockedToolOrWeapon(weapon)) {
            DurabilityGuardFeedback.notifyToolLocked(self, weapon);
            ci.cancel();
        }
    }

    /**
     * Memblokir serangan tusuk & charge Spear (PiercingWeapon & KineticWeapon) pada durability 1.
     */
    @Inject(method = "stabAttack", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockStabAttack(
        EquipmentSlot slot,
        Entity target,
        float damage,
        boolean dealDamage,
        boolean knockback,
        boolean dismount,
        CallbackInfoReturnable<Boolean> cir
    ) {
        Player self = (Player) (Object) this;
        if (DurabilityGuardLogic.isExemptCreative(self)) {
            return;
        }
        ItemStack weapon = self.getItemBySlot(slot);
        if (DurabilityGuardLogic.isLockedToolOrWeapon(weapon)) {
            DurabilityGuardFeedback.notifyToolLocked(self, weapon);
            cir.setReturnValue(false);
        }
    }

    /**
     * Menonaktifkan efek Water Breathing dari Turtle Helmet ketika durability-nya menyentuh 1.
     */
    @Inject(method = "turtleHelmetTick", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$disableDepletedTurtleHelmet(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        ItemStack helmet = self.getItemBySlot(EquipmentSlot.HEAD);
        if (DurabilityGuardLogic.isDepletedArmor(helmet)) {
            ci.cancel();
        }
    }
}
