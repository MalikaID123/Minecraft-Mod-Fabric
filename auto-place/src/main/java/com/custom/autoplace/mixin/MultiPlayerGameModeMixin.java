package com.custom.autoplace.mixin;

import com.custom.autoplace.runtime.AutoPlaceController;
import com.custom.autoplace.runtime.RandomBlockController;
import com.custom.autoplace.runtime.RandomBlockController.ManualPlaceSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Unique
    private Direction autoplace$lastDestroyDirection = Direction.UP;

    @Unique
    private BlockState autoplace$destroyingBlockState;

    @Unique
    private ManualPlaceSnapshot autoplace$manualPlaceSnapshot;

    /**
     * Menangkap arah permukaan block yang mulai ditambang serta menahan re-break
     * pada block yang baru saja dipasang oleh Auto Place.
     */
    @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void autoplace$beforeStartDestroyBlock(
        BlockPos pos,
        Direction direction,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (direction != null) {
            this.autoplace$lastDestroyDirection = direction;
        }
        if (AutoPlaceController.shouldBlockReBreak(pos, this.minecraft)) {
            cir.setReturnValue(false);
        }
    }

    /**
     * Memperbarui arah permukaan dan menahan penambangan lanjutan pada block yang baru di-Auto Place.
     */
    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void autoplace$beforeContinueDestroyBlock(
        BlockPos pos,
        Direction direction,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (direction != null) {
            this.autoplace$lastDestroyDirection = direction;
        }
        if (AutoPlaceController.shouldBlockReBreak(pos, this.minecraft)) {
            cir.setReturnValue(false);
        }
    }

    /**
     * Menyimpan BlockState sebelum block benar-benar dihapus oleh destroyBlock.
     */
    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void autoplace$beforeDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (this.minecraft != null && this.minecraft.level != null && pos != null) {
            this.autoplace$destroyingBlockState = this.minecraft.level.getBlockState(pos);
        } else {
            this.autoplace$destroyingBlockState = null;
        }
    }

    /**
     * Mengantrekan Auto Place setelah destroyBlock berhasil agar dieksekusi setelah paket
     * STOP_DESTROY_BLOCK / START_DESTROY_BLOCK terkirim dengan urutan protokol yang aman.
     */
    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void autoplace$afterDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        BlockState brokenState = this.autoplace$destroyingBlockState;
        this.autoplace$destroyingBlockState = null;

        if (Boolean.TRUE.equals(cir.getReturnValue()) && this.minecraft != null && this.minecraft.player != null) {
            AutoPlaceController.onBlockDestroyed(
                this.minecraft,
                pos,
                this.autoplace$lastDestroyDirection,
                brokenState
            );
        }
    }

    /**
     * Menangkap pemasangan block manual (klik kanan) sebelum dieksekusi untuk Random Block Place.
     */
    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void autoplace$beforeUseItemOn(
        LocalPlayer player,
        InteractionHand hand,
        BlockHitResult hitResult,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (this.minecraft != null
            && player == this.minecraft.player
            && !AutoPlaceController.isExecutingInternalPlacement()) {
            this.autoplace$manualPlaceSnapshot = RandomBlockController.captureBeforePlace(player, hand);
        } else {
            this.autoplace$manualPlaceSnapshot = null;
        }
    }

    /**
     * Memicu perpindahan slot hotbar acak setelah pemasangan block manual berhasil.
     */
    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void autoplace$afterUseItemOn(
        LocalPlayer player,
        InteractionHand hand,
        BlockHitResult hitResult,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        ManualPlaceSnapshot snapshot = this.autoplace$manualPlaceSnapshot;
        this.autoplace$manualPlaceSnapshot = null;

        if (snapshot != null && this.minecraft != null && player == this.minecraft.player) {
            RandomBlockController.handleAfterPlace(this.minecraft, player, snapshot, cir.getReturnValue());
        }
    }
}
