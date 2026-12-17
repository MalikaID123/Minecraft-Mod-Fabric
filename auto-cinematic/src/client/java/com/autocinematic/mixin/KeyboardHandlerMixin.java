package com.autocinematic.mixin;

import com.autocinematic.AutoCinematicClient;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("HEAD"))
	private void autocinematic$onKeyPress(long window, int action, KeyEvent keyEvent, CallbackInfo ci) {
		if (window == 0L || window != this.minecraft.getWindow().handle()) {
			return;
		}
		if (action != InputConstants.PRESS && action != InputConstants.REPEAT) {
			return;
		}
		if (AutoCinematicClient.isModKey(keyEvent)) {
			return;
		}
		AutoCinematicClient.getController().onKeyPress();
	}
}
