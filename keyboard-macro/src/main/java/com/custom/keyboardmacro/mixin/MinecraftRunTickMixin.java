package com.custom.keyboardmacro.mixin;

import com.custom.keyboardmacro.engine.MacroController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menjalankan update scheduler macro di setiap frame (sebelum tick) agar jeda milidetik presisi.
 */
@Mixin(Minecraft.class)
public class MinecraftRunTickMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void keyboardmacro$onRunTick(boolean renderLevel, CallbackInfo ci) {
        MacroController.getInstance().onFrameUpdate((Minecraft) (Object) this, System.nanoTime());
    }
}
