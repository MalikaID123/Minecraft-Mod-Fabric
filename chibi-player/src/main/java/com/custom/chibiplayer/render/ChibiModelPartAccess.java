package com.custom.chibiplayer.render;

import com.custom.chibiplayer.model.ChibiPartRole;
import com.custom.chibiplayer.model.ChibiTransformMetrics;

/**
 * Duck interface pada {@code ModelPart} untuk menandai bagian tubuh player yang sedang
 * dalam mode Chibi serta melindungi posisinya apabila ditimpa oleh mod animasi eksternal
 * (EMF / Fresh Moves / Not Enough Animations / PlayerAnimator) sebelum {@code translateAndRotate}.
 */
public interface ChibiModelPartAccess {
    void chibiplayer$applyAndTag(ChibiPartRole role, ChibiTransformMetrics metrics);

    void chibiplayer$enforceBeforeRender();

    void chibiplayer$clearChibiTag();

    void chibiplayer$setSuppressGuard(boolean suppress);
}
