package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiRenderStateAccess;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Menyesuaikan radius bayangan di tanah secara visual agar proporsional dengan tubuh Chibi.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(
        method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)F",
        at = @At("RETURN"),
        cancellable = true
    )
    private void chibiplayer$scaleShadowRadius(
        LivingEntityRenderState state,
        CallbackInfoReturnable<Float> cir
    ) {
        if (state instanceof ChibiRenderStateAccess access && access.chibiplayer$isChibiActive()) {
            ChibiTransformMetrics metrics = access.chibiplayer$getMetrics();
            if (metrics != null && metrics.adjustShadowSize()) {
                cir.setReturnValue(cir.getReturnValue() * metrics.shadowScale());
            }
        }
    }
}
