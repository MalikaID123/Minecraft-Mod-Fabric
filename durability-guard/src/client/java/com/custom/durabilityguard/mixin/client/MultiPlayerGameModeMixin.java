package com.custom.durabilityguard.mixin.client;

import com.custom.durabilityguard.DurabilityGuardFeedback;
import com.custom.durabilityguard.DurabilityGuardLogic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    public abstract void stopDestroyBlock();

    /**
     * Mencegah animasi tusuk, suara, dan pengiriman paket STAB ketika Spear sudah terkunci di durability 1.
     */
    @Inject(method = "piercingAttack", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockClientPiercingAttack(
        SwingAnimation swingAnimation,
        PiercingWeapon piercingWeapon,
        CallbackInfo ci
    ) {
        if (this.minecraft.player == null || DurabilityGuardLogic.isExemptCreative(this.minecraft.player)) {
            return;
        }
        ItemStack mainHand = this.minecraft.player.getMainHandItem();
        if (DurabilityGuardLogic.isLockedToolOrWeapon(mainHand)) {
            DurabilityGuardFeedback.notifyToolLocked(this.minecraft.player, mainHand);
            ci.cancel();
        }
    }

    /**
     * Menghentikan penambangan berkelanjutan di client saat pemain menahan klik-kiri
     * dan tool baru saja menyentuh durability 1.
     */
    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$stopClientContinueDestroy(
        BlockPos pos,
        Direction direction,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (this.minecraft.player == null || DurabilityGuardLogic.isExemptCreative(this.minecraft.player)) {
            return;
        }
        ItemStack mainHand = this.minecraft.player.getMainHandItem();
        if (DurabilityGuardLogic.isLockedToolOrWeapon(mainHand)) {
            this.stopDestroyBlock();
            DurabilityGuardFeedback.notifyToolLocked(this.minecraft.player, mainHand);
            cir.setReturnValue(false);
        }
    }
}
