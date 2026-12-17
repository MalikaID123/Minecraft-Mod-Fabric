package com.custom.dynamicthirdperson.mixin;

import com.custom.dynamicthirdperson.DynamicThirdPersonClient;
import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import com.custom.dynamicthirdperson.compat.SpatialGuiCompat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mengaplikasikan sistem kamera orang ketiga dinamis (offset bahu, tinggi, pitch,
 * situational zoom, smoothing, dan 2-stage raycast anti-tembus tembok) pada Camera Minecraft 26.3.
 *
 * <p>Menggunakan priority 900 dan tidak pernah membatalkan alignWithEntity agar mod lain
 * yang menyuntik di TAIL (seperti Spatial GUI pada priority 1000) dapat membaca posisi kamera
 * akhir kita sebagai titik mulai/kembali transisi secara mulus.
 */
@Mixin(value = Camera.class, priority = 900)
public abstract class CameraMixin {
    @Shadow
    private Level level;

    @Shadow
    private Entity entity;

    @Shadow
    private Vec3 position;

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    private boolean detached;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Unique
    private boolean dynamicthirdperson$capturedDetached;

    @Unique
    private Vec3 dynamicthirdperson$eyeAnchor;

    @Unique
    private float dynamicthirdperson$baseYaw;

    @Unique
    private float dynamicthirdperson$basePitch;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void move(float forwards, float up, float left);

    @Shadow
    protected abstract float getMaxZoom(float maxZoom);

    @Inject(method = "alignWithEntity(F)V", at = @At("HEAD"))
    private void dynamicthirdperson$resetFrameCapture(float partialTick, CallbackInfo ci) {
        this.dynamicthirdperson$capturedDetached = false;
    }

    @Inject(
        method = "alignWithEntity(F)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;isMirrored()Z"
        )
    )
    private void dynamicthirdperson$captureEyeAnchor(float partialTick, CallbackInfo ci) {
        this.dynamicthirdperson$capturedDetached = true;
        this.dynamicthirdperson$eyeAnchor = this.position;
        this.dynamicthirdperson$baseYaw = this.yRot;
        this.dynamicthirdperson$basePitch = this.xRot;
    }

    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
    private void dynamicthirdperson$applyAtTail(float partialTick, CallbackInfo ci) {
        DynamicCameraController controller = DynamicCameraController.getInstance();
        if (!this.detached) {
            controller.notifyFirstPersonFrame();
            return;
        }

        if (!DynamicThirdPersonClient.isModEnabled()
            || !this.dynamicthirdperson$capturedDetached
            || this.dynamicthirdperson$eyeAnchor == null
            || this.entity == null
            || this.level == null) {
            return;
        }

        // Jika Spatial GUI dibuka dari kondisi First-Person (sementara mengubah CameraType ke Third-Person),
        // biarkan Spatial GUI mengatur transisi First-Person <-> GUI tanpa memicu kamera Third-Person kita.
        if (SpatialGuiCompat.isCameraControlledBySpatialGui() && !controller.isInitializedInThirdPerson()) {
            return;
        }

        boolean mirrored = this.minecraft.options.getCameraType().isMirrored();
        controller.applyThirdPersonCamera(
            this.minecraft,
            this.entity,
            this.level,
            this.dynamicthirdperson$eyeAnchor,
            this.dynamicthirdperson$baseYaw,
            this.dynamicthirdperson$basePitch,
            mirrored,
            this::setRotation,
            this::setPosition,
            this::getMaxZoom,
            this::move
        );
    }
}
