package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menskalakan offset kecil Cape saat player memakai chestplate agar tetap menempel rapi di punggung Chibi.
 */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Inject(
        method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V",
            shift = At.Shift.AFTER
        )
    )
    private void chibiplayer$scaleChestplateCapeOffset(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        AvatarRenderState state,
        float yRot,
        float xRot,
        CallbackInfo ci
    ) {
        if (!(state instanceof ChibiRenderStateAccess access) || !access.chibiplayer$isChibiActive()) {
            return;
        }

        ChibiTransformMetrics m = access.chibiplayer$getMetrics();
        float factor = 1.0f - m.bodyScale();
        poseStack.translate(0.0f, 0.053125f * factor, -0.06875f * factor);
    }
}
