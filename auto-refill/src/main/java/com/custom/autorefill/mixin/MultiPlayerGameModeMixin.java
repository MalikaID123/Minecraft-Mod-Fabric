package com.custom.autorefill.mixin;

import com.custom.autorefill.runtime.AutoRefillController;
import com.custom.autorefill.runtime.AutoRefillController.HandActionSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Unique
    private HandActionSnapshot autorefill$useItemOnSnapshot;

    @Unique
    private HandActionSnapshot autorefill$useItemSnapshot;

    @Unique
    private HandActionSnapshot autorefill$interactSnapshot;

    /**
     * Menangkap aksi pasang block / interaksi item pada block sebelum dieksekusi.
     */
    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void autorefill$beforeUseItemOn(
        LocalPlayer player,
        InteractionHand hand,
        BlockHitResult hitResult,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (player == this.minecraft.player) {
            this.autorefill$useItemOnSnapshot = AutoRefillController.captureBeforeAction(player, hand);
        } else {
            this.autorefill$useItemOnSnapshot = null;
        }
    }

    /**
     * Memicu auto-refill jika block/item yang baru saja dipasang atau dipakai habis di tangan.
     */
    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void autorefill$afterUseItemOn(
        LocalPlayer player,
        InteractionHand hand,
        BlockHitResult hitResult,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        HandActionSnapshot snapshot = this.autorefill$useItemOnSnapshot;
        this.autorefill$useItemOnSnapshot = null;
        if (snapshot != null && player == this.minecraft.player) {
            AutoRefillController.handleAfterAction(player, snapshot, cir.getReturnValue());
        }
    }

    /**
     * Menangkap pemakaian item langsung (ender pearl, snowball, wind charge, splash potion, firework, dll.).
     */
    @Inject(method = "useItem", at = @At("HEAD"))
    private void autorefill$beforeUseItem(
        Player player,
        InteractionHand hand,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (player instanceof LocalPlayer localPlayer && localPlayer == this.minecraft.player) {
            this.autorefill$useItemSnapshot = AutoRefillController.captureBeforeAction(localPlayer, hand);
        } else {
            this.autorefill$useItemSnapshot = null;
        }
    }

    @Inject(method = "useItem", at = @At("RETURN"))
    private void autorefill$afterUseItem(
        Player player,
        InteractionHand hand,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        HandActionSnapshot snapshot = this.autorefill$useItemSnapshot;
        this.autorefill$useItemSnapshot = null;
        if (snapshot != null && player instanceof LocalPlayer localPlayer && localPlayer == this.minecraft.player) {
            AutoRefillController.handleAfterAction(localPlayer, snapshot, cir.getReturnValue());
        }
    }

    /**
     * Menangkap interaksi item ke entity (memberi makan hewan, item frame, lead, dll.).
     */
    @Inject(method = "interact", at = @At("HEAD"))
    private void autorefill$beforeInteract(
        Player player,
        Entity target,
        EntityHitResult hitResult,
        InteractionHand hand,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (player instanceof LocalPlayer localPlayer && localPlayer == this.minecraft.player) {
            this.autorefill$interactSnapshot = AutoRefillController.captureBeforeAction(localPlayer, hand);
        } else {
            this.autorefill$interactSnapshot = null;
        }
    }

    @Inject(method = "interact", at = @At("RETURN"))
    private void autorefill$afterInteract(
        Player player,
        Entity target,
        EntityHitResult hitResult,
        InteractionHand hand,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        HandActionSnapshot snapshot = this.autorefill$interactSnapshot;
        this.autorefill$interactSnapshot = null;
        if (snapshot != null && player instanceof LocalPlayer localPlayer && localPlayer == this.minecraft.player) {
            AutoRefillController.handleAfterAction(localPlayer, snapshot, cir.getReturnValue());
        }
    }

    /**
     * Mencegah tombol Q / Ctrl+Q (drop item) memicu auto-refill.
     */
    @Inject(method = "dropItem", at = @At("HEAD"))
    private void autorefill$onDropItem(LocalPlayer player, boolean dropAll, CallbackInfo ci) {
        if (player == this.minecraft.player) {
            AutoRefillController.onPlayerDropItem();
        }
    }
}
