package com.autocinematic.mixin;

import com.autocinematic.AutoCinematicClient;
import com.autocinematic.render.LetterboxOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class HudMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private boolean isHidden;

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void autocinematic$suppressHudAndDrawLetterbox(
			GuiGraphicsExtractor graphics,
			DeltaTracker deltaTracker,
			CallbackInfo ci
	) {
		if (this.minecraft.gui.screen() instanceof LevelLoadingScreen) {
			return;
		}
		boolean suppressForCinematic = AutoCinematicClient.shouldSuppressVanillaHud(this.minecraft);
		boolean manualF1WhileCinematic = this.isHidden
				&& this.minecraft.gui.screen() == null
				&& AutoCinematicClient.getController().getTransitionWeight() > 0.001f;

		if (suppressForCinematic || manualF1WhileCinematic) {
			this.minecraft.gameRenderer.gameRenderState().guiRenderState.isHudHidden = true;
			LetterboxOverlay.extract(graphics, deltaTracker);
			ci.cancel();
		}
	}
}
