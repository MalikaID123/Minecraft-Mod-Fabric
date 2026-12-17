package com.custom.dynamicthirdperson.mixin;

import com.custom.dynamicthirdperson.DynamicThirdPersonClient;
import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mengarahkan rotasi mouse ke kamera independen pada mode Free-Look / Action-RPG 360°
 * serta menangani fitur Modifier + Scroll Mouse untuk mengatur jarak kamera langsung di dalam game.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapOperation(
        method = "turnPlayer(D)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"
        )
    )
    private void dynamicthirdperson$routeMouseTurn(
        LocalPlayer player,
        double yRotInput,
        double xRotInput,
        Operation<Void> original
    ) {
        if (!DynamicCameraController.getInstance().handleMouseTurn(player, yRotInput, xRotInput)) {
            original.call(player, yRotInput, xRotInput);
        }
    }

    @Inject(method = "onScroll(JDD)V", at = @At("HEAD"), cancellable = true)
    private void dynamicthirdperson$handleZoomScroll(
        long window,
        double horizontal,
        double vertical,
        CallbackInfo ci
    ) {
        if (window == 0L || window != this.minecraft.getWindow().handle()) {
            return;
        }
        if (DynamicThirdPersonClient.handleModifierScrollZoom(this.minecraft, vertical)) {
            ci.cancel();
        }
    }
}
