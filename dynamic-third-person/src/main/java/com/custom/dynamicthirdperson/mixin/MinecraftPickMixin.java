package com.custom.dynamicthirdperson.mixin;

import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Menyelaraskan raycast blok/entitas (Minecraft.pick) serta aksi interaksi cepat
 * (startUseItem, startAttack, continueAttack, pickBlockOrEntity) dengan arah pandang
 * kamera pada mode 360° Action RPG agar penempatan blok, arah blok, dan Block Outline
 * selalu 100% sesuai dengan posisi Dynamic Crosshair bahkan saat karakter membelakangi kamera.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftPickMixin {
    @Unique
    private boolean dynamicthirdperson$inInteractionSync;

    @WrapOperation(
        method = "pick(F)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;"
        )
    )
    private HitResult dynamicthirdperson$raycastAlongCameraInRpg(
        LocalPlayer localPlayer,
        float partialTick,
        Entity cameraEntity,
        Operation<HitResult> original
    ) {
        Minecraft self = (Minecraft) (Object) this;
        DynamicCameraController controller = DynamicCameraController.getInstance();
        if (cameraEntity == null || !controller.shouldPickAlongCamera(self)) {
            return original.call(localPlayer, partialTick, cameraEntity);
        }

        float savedYRot = cameraEntity.getYRot();
        float savedYRotO = cameraEntity.yRotO;
        float savedXRot = cameraEntity.getXRot();
        float savedXRotO = cameraEntity.xRotO;

        float savedHeadRot = 0.0f;
        float savedHeadRotO = 0.0f;
        LivingEntity livingCamera = (cameraEntity instanceof LivingEntity living) ? living : null;
        if (livingCamera != null) {
            savedHeadRot = livingCamera.yHeadRot;
            savedHeadRotO = livingCamera.yHeadRotO;
        }

        float camYaw = controller.getCameraYaw();
        float camPitch = controller.getCameraPitch();
        cameraEntity.setYRot(camYaw);
        cameraEntity.yRotO = camYaw;
        cameraEntity.setXRot(camPitch);
        cameraEntity.xRotO = camPitch;
        if (livingCamera != null) {
            livingCamera.yHeadRot = camYaw;
            livingCamera.yHeadRotO = camYaw;
        }

        try {
            return original.call(localPlayer, partialTick, cameraEntity);
        } finally {
            cameraEntity.setYRot(savedYRot);
            cameraEntity.yRotO = savedYRotO;
            cameraEntity.setXRot(savedXRot);
            cameraEntity.xRotO = savedXRotO;
            if (livingCamera != null) {
                livingCamera.yHeadRot = savedHeadRot;
                livingCamera.yHeadRotO = savedHeadRotO;
            }
        }
    }

    @Inject(method = "startUseItem()V", at = @At("HEAD"))
    private void dynamicthirdperson$alignBeforeUseItem(CallbackInfo ci) {
        this.dynamicthirdperson$syncBeforeInteraction(true);
    }

    @Inject(method = "startAttack()Z", at = @At("HEAD"))
    private void dynamicthirdperson$alignBeforeAttack(CallbackInfoReturnable<Boolean> cir) {
        this.dynamicthirdperson$syncBeforeInteraction(false);
    }

    @Inject(method = "continueAttack(Z)V", at = @At("HEAD"))
    private void dynamicthirdperson$alignBeforeContinueAttack(boolean leftClick, CallbackInfo ci) {
        if (leftClick) {
            this.dynamicthirdperson$syncBeforeInteraction(false);
        }
    }

    @Inject(method = "pickBlockOrEntity()V", at = @At("HEAD"))
    private void dynamicthirdperson$alignBeforePickBlock(CallbackInfo ci) {
        this.dynamicthirdperson$syncBeforeInteraction(false);
    }

    @Unique
    private void dynamicthirdperson$syncBeforeInteraction(boolean syncServerRotation) {
        if (this.dynamicthirdperson$inInteractionSync) {
            return;
        }
        this.dynamicthirdperson$inInteractionSync = true;
        try {
            Minecraft self = (Minecraft) (Object) this;
            if (DynamicCameraController.getInstance().prepareInteractionAlignment(self, syncServerRotation)) {
                dynamicthirdperson$refreshHitResultDirectly(self);
            }
        } finally {
            this.dynamicthirdperson$inInteractionSync = false;
        }
    }

    /**
     * Memperbarui hitResult dan crosshairPickEntity langsung via LocalPlayer.raycastHitResult
     * tanpa memanggil ulang Minecraft.pick(float), sehingga tidak memicu siklus rekursi
     * dengan mod lain yang menyuntik di akhir Minecraft.pick (seperti Accurate Block Placement).
     */
    @Unique
    private static void dynamicthirdperson$refreshHitResultDirectly(Minecraft client) {
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null || client.level == null || client.player == null) {
            return;
        }
        HitResult updated = client.player.raycastHitResult(1.0f, cameraEntity);
        client.hitResult = updated;
        client.crosshairPickEntity = (updated instanceof EntityHitResult entityHit)
            ? entityHit.getEntity()
            : null;
    }
}
