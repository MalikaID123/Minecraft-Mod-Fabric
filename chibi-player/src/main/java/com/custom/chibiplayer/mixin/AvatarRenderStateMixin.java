package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiRenderStateAccess;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Menyimpan snapshot status & metrik Chibi langsung di {@link AvatarRenderState}
 * agar tetap konsisten saat batch deferred rendering dijalankan oleh {@code ModelFeatureRenderer}.
 */
@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements ChibiRenderStateAccess {
    @Unique
    private boolean chibiplayer$active;

    @Unique
    private ChibiTransformMetrics chibiplayer$metrics;

    @Override
    public boolean chibiplayer$isChibiActive() {
        return this.chibiplayer$active && this.chibiplayer$metrics != null;
    }

    @Override
    public ChibiTransformMetrics chibiplayer$getMetrics() {
        return this.chibiplayer$metrics;
    }

    @Override
    public void chibiplayer$setChibiState(boolean active, ChibiTransformMetrics metrics) {
        this.chibiplayer$active = active && metrics != null;
        this.chibiplayer$metrics = this.chibiplayer$active ? metrics : null;
    }
}
