package com.custom.dynamicthirdperson.mixin;

import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mengubah vektor input WASD menjadi pergerakan 360° relatif terhadap kamera
 * ketika berada di mode Action-RPG.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick()V", at = @At("TAIL"))
    private void dynamicthirdperson$applyActionRpgInput(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) {
            return;
        }

        float forwardImpulse = (this.keyPresses.forward() == this.keyPresses.backward())
            ? 0.0f
            : (this.keyPresses.forward() ? 1.0f : -1.0f);
        float leftImpulse = (this.keyPresses.left() == this.keyPresses.right())
            ? 0.0f
            : (this.keyPresses.left() ? 1.0f : -1.0f);

        this.moveVector = DynamicCameraController.getInstance().applyActionRpgMovement(
            player,
            this.moveVector,
            forwardImpulse,
            leftImpulse
        );
    }
}
