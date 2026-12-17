package com.custom.durabilityguard.mixin;

import com.custom.durabilityguard.DurabilityGuardFeedback;
import com.custom.durabilityguard.DurabilityGuardLogic;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PiercingWeapon.class)
public abstract class PiercingWeaponMixin {

    /**
     * Memblokir tusukan Spear beserta aktivasi enchantment Lunge ketika Spear terkunci di durability 1.
     */
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockPiercingAttack(LivingEntity attacker, EquipmentSlot slot, CallbackInfo ci) {
        if (!(attacker instanceof Player player) || DurabilityGuardLogic.isExemptCreative(player)) {
            return;
        }
        ItemStack weapon = attacker.getItemBySlot(slot);
        if (DurabilityGuardLogic.isLockedToolOrWeapon(weapon)) {
            DurabilityGuardFeedback.notifyToolLocked(player, weapon);
            ci.cancel();
        }
    }
}
