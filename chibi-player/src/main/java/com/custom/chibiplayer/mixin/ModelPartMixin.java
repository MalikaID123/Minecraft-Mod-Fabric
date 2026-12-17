package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.model.ChibiPartRole;
import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiModelPartAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menjaga koordinat & skala Chibi pada {@link ModelPart} tetap utuh tepat sebelum
 * {@code translateAndRotate} dijalankan — bahkan jika mod animasi/model eksternal
 * (seperti EMF / Fresh Moves / Not Enough Animations / PlayerAnimator) menimpa
 * {@code x, y, z} kembali ke koordinat vanilla setelah {@code setupAnim}.
 *
 * <p>Prioritas {@code 500} membuat {@code @At("HEAD")} dijalankan paling akhir
 * (setelah mixin prioritas default {@code 1000}) tepat sebelum {@code poseStack.translate}.
 */
@Mixin(value = ModelPart.class, priority = 500)
public class ModelPartMixin implements ChibiModelPartAccess {
    @Shadow
    public float x;

    @Shadow
    public float y;

    @Shadow
    public float z;

    @Shadow
    public float xScale;

    @Shadow
    public float yScale;

    @Shadow
    public float zScale;

    @Unique
    private ChibiPartRole chibiplayer$role;

    @Unique
    private ChibiTransformMetrics chibiplayer$metrics;

    @Unique
    private float chibiplayer$appliedX;

    @Unique
    private float chibiplayer$appliedY;

    @Unique
    private float chibiplayer$appliedZ;

    @Unique
    private boolean chibiplayer$suppressGuard;

    @Override
    public void chibiplayer$applyAndTag(ChibiPartRole role, ChibiTransformMetrics metrics) {
        if (role == null || metrics == null) {
            chibiplayer$clearChibiTag();
            return;
        }
        ModelPart self = (ModelPart) (Object) this;
        role.applyFromVanillaSpace(self, metrics);
        this.chibiplayer$role = role;
        this.chibiplayer$metrics = metrics;
        this.chibiplayer$appliedX = this.x;
        this.chibiplayer$appliedY = this.y;
        this.chibiplayer$appliedZ = this.z;
    }

    @Override
    public void chibiplayer$enforceBeforeRender() {
        ChibiPartRole role = this.chibiplayer$role;
        ChibiTransformMetrics metrics = this.chibiplayer$metrics;
        if (role == null || metrics == null || this.chibiplayer$suppressGuard) {
            return;
        }

        if (role.looksOverwrittenToVanilla(this.x, this.y, this.chibiplayer$appliedX, this.chibiplayer$appliedY)) {
            ModelPart self = (ModelPart) (Object) this;
            role.applyFromVanillaSpace(self, metrics);
            this.chibiplayer$appliedX = this.x;
            this.chibiplayer$appliedY = this.y;
            this.chibiplayer$appliedZ = this.z;
        } else {
            // Pastikan skala tetap skala Chibi (jika mod lain hanya mereset skala)
            this.xScale = role.scaleX(metrics);
            this.yScale = role.scaleY(metrics);
            this.zScale = role.scaleZ(metrics);
        }
    }

    @Override
    public void chibiplayer$clearChibiTag() {
        this.chibiplayer$role = null;
        this.chibiplayer$metrics = null;
        this.chibiplayer$suppressGuard = false;
    }

    @Override
    public void chibiplayer$setSuppressGuard(boolean suppress) {
        this.chibiplayer$suppressGuard = suppress;
    }

    @Inject(
        method = "translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",
        at = @At("HEAD")
    )
    private void chibiplayer$guardBeforeTranslateAndRotate(PoseStack poseStack, CallbackInfo ci) {
        chibiplayer$enforceBeforeRender();
    }
}
