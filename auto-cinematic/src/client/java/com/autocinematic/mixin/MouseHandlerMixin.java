package com.autocinematic.mixin;

import com.autocinematic.AutoCinematicClient;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private boolean ignoreFirstMove;

	@Shadow
	private boolean mouseGrabbed;

	@Shadow
	private double xpos;

	@Shadow
	private double ypos;

	@Inject(method = "onMove", at = @At("HEAD"))
	private void autocinematic$onMouseMove(
			long window, double newX, double newY, double relX, double relY, CallbackInfo ci
	) {
		if (window == 0L || window != this.minecraft.getWindow().handle()) {
			return;
		}
		if (this.ignoreFirstMove || !this.minecraft.isWindowActive()) {
			return;
		}
		if (this.mouseGrabbed) {
			AutoCinematicClient.getController().onMouseMove(relX, relY);
		} else if (this.minecraft.gui.screen() == null) {
			AutoCinematicClient.getController().onMouseMove(newX - this.xpos, newY - this.ypos);
		}
	}

	@Inject(method = "onButton", at = @At("HEAD"))
	private void autocinematic$onMouseButton(
			long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci
	) {
		if (window != 0L && window == this.minecraft.getWindow().handle() && action == InputConstants.PRESS) {
			AutoCinematicClient.getController().onMouseButton();
		}
	}

	@Inject(method = "onScroll", at = @At("HEAD"))
	private void autocinematic$onMouseScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		if (window != 0L && window == this.minecraft.getWindow().handle() && (xOffset != 0.0 || yOffset != 0.0)) {
			AutoCinematicClient.getController().onMouseScroll();
		}
	}
}
