package com.autocinematic.mixin;

import com.autocinematic.AutoCinematicClient;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void autocinematic$hideHandInCinematic(
			CameraRenderState cameraRenderState,
			PlayerRenderState playerRenderState,
			GpuTextureView depthTexture,
			CallbackInfo ci
	) {
		if (AutoCinematicClient.shouldHideFirstPersonHand()) {
			ci.cancel();
		}
	}
}
