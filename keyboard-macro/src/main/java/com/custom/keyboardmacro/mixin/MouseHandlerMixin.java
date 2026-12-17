package com.custom.keyboardmacro.mixin;

import com.custom.keyboardmacro.engine.MacroController;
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

/**
 * Menangkap input tombol mouse fisik (termasuk Mouse 4/5) untuk memicu preset Keyboard Macro.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void keyboardmacro$onMouseButton(long windowHandle, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
        if (windowHandle == 0L || windowHandle != this.minecraft.getWindow().handle()) {
            return;
        }
        if (action != InputConstants.PRESS && action != InputConstants.RELEASE) {
            return;
        }

        InputConstants.Key key = InputConstants.Type.MOUSE.getOrCreate(buttonInfo.button());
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
