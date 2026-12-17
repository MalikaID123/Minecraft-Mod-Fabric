package com.custom.chibiplayer.render;

import com.custom.chibiplayer.model.ChibiTransformMetrics;

/**
 * Duck interface pada {@code AvatarRenderState} untuk menyimpan status & metrik chibi
 * per frame secara aman melintasi deferred rendering {@code SubmitNodeCollector}.
 */
public interface ChibiRenderStateAccess {
    boolean chibiplayer$isChibiActive();

    ChibiTransformMetrics chibiplayer$getMetrics();

    void chibiplayer$setChibiState(boolean active, ChibiTransformMetrics metrics);
}
