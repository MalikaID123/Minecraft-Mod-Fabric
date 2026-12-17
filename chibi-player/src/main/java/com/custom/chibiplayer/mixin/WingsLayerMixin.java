package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menyesuaikan posisi dan skala Elytra ({@link WingsLayer}) agar menempel pas di punggung Chibi.
 */
@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin<S extends HumanoidRenderState> {
    @Inject(
        method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V",
            shift = At.Shift.AFTER
        )
    )
    private void chibiplayer$scaleElytra(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        S state,
        float yRot,
        float xRot,
        CallbackInfo ci
    ) {
        if (!(state instanceof ChibiRenderStateAccess access) || !access.chibiplayer$isChibiActive()) {
            return;
        }

        ChibiTransformMetrics m = access.chibiplayer$getMetrics();
        float sB = m.bodyScale();
        // Batalkan z = +0.125f bawaan lalu pindahkan ke bahu/punggung Chibi dan skalakan seragam
        poseStack.translate(0.0f, m.bodyY() / 16.0f, 0.125f * (sB - 1.0f));
        poseStack.scale(sB, sB, sB);
    }
}
