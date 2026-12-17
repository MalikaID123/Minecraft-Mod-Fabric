package com.custom.keyboardmacro.mixin;

import com.custom.keyboardmacro.engine.MacroController;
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

/**
 * Menangkap input keyboard fisik di Minecraft 26.3 untuk memicu preset Keyboard Macro secara dinamis.
 */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void keyboardmacro$onKeyPress(long windowHandle, int action, KeyEvent keyEvent, CallbackInfo ci) {
        if (windowHandle == 0L || windowHandle != this.minecraft.getWindow().handle()) {
            return;
        }
        if (action != InputConstants.PRESS && action != InputConstants.RELEASE) {
            // Abaikan event auto-repeat OS (InputConstants.REPEAT = -1)
            return;
        }

        InputConstants.Key key = InputConstants.getKey(keyEvent);
        boolean consumed = MacroController.getInstance().handlePhysicalInput(
            this.minecraft,
            key,
            action == InputConstants.PRESS
        );
        if (consumed) {
            ci.cancel();
        }
    }
}
