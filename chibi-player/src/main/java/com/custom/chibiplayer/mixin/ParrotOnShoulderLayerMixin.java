package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.animal.parrot.Parrot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menempatkan burung parrot di bahu tepat di bahu Chibi (bukan melayang di atas kepala).
 */
@Mixin(ParrotOnShoulderLayer.class)
public abstract class ParrotOnShoulderLayerMixin {
    @Inject(
        method = "submitOnShoulder",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V",
            shift = At.Shift.AFTER
        )
    )
    private void chibiplayer$alignShoulderParrot(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        AvatarRenderState state,
        Parrot.Variant variant,
        float yRot,
        float xRot,
        boolean leftShoulder,
        CallbackInfo ci
    ) {
        if (!(state instanceof ChibiRenderStateAccess access) || !access.chibiplayer$isChibiActive()) {
            return;
        }

        ChibiTransformMetrics m = access.chibiplayer$getMetrics();
        float dir = leftShoulder ? 1.0f : -1.0f;
        float vanillaY = state.isCrouching ? -1.3f : -1.5f;

        // Batalkan translasi vanilla
        poseStack.translate(-dir * 0.4f, -vanillaY, 0.0f);

        // Posisikan di atas bahu Chibi (sedikit keluar agar tidak menembus kepala Chibi yang besar)
        float shoulderX = dir * (0.36f * m.bodyScale() + 0.06f * m.headScale());
        float crouchOffsetUnits = state.isCrouching ? (3.2f * m.bodyScale()) : 0.0f;
        float shoulderY = (m.bodyY() + crouchOffsetUnits) / 16.0f;
        float parrotScale = m.computeParrotScale();

        poseStack.translate(shoulderX, shoulderY, 0.0f);
        poseStack.scale(parrotScale, parrotScale, parrotScale);
        // Kaki ParrotModel berada di +1.5 (model y = 24), sehingga geser -1.5 agar hinggap tepat di bahu
        poseStack.translate(0.0f, -1.5f, 0.0f);
    }
}
