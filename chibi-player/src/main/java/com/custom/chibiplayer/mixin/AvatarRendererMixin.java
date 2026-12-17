package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.ChibiPlayerClient;
import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiModelPartAccess;
import com.custom.chibiplayer.render.ChibiRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Menentukan apakah suatu {@link Avatar} dirender sebagai Chibi, menyesuaikan posisi visual
 * NameTag (tanpa menyentuh hitbox), menjaga posisi kaki saat jongkok/duduk, serta
 * menerapkan skala tangan Chibi opsional pada First-Person.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin<AvatarlikeEntity extends Avatar & ClientAvatarEntity> {
    @Unique
    private static final float FP_HAND_ANCHOR_X = 5.75f / 16.0f;

    @Unique
    private static final float FP_HAND_ANCHOR_Y = 10.0f / 16.0f;

    @Unique
    private boolean chibiplayer$firstPersonHandPosePushed;
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
        at = @At("TAIL")
    )
    private void chibiplayer$extractChibiState(
        AvatarlikeEntity entity,
        AvatarRenderState state,
        float partialTick,
        CallbackInfo ci
    ) {
        if (!(state instanceof ChibiRenderStateAccess access)) {
            return;
        }

        boolean active = ChibiPlayerClient.shouldApplyChibi(entity);
        ChibiTransformMetrics metrics = active ? ChibiPlayerClient.getMetrics() : null;
        access.chibiplayer$setChibiState(active, metrics);

        if (active && metrics != null && metrics.adjustNameTagHeight() && state.nameTagAttachment != null) {
            Vec3 current = state.nameTagAttachment;
            double adjustedY = metrics.computeNameTagY(state.isCrouching, state.scale);
            state.nameTagAttachment = new Vec3(current.x, adjustedY, current.z);
        }
    }

    @Inject(
        method = "getRenderOffset(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/world/phys/Vec3;",
        at = @At("RETURN"),
        cancellable = true
    )
    private void chibiplayer$adjustRenderOffset(
        AvatarRenderState state,
        CallbackInfoReturnable<Vec3> cir
    ) {
        if (!(state instanceof ChibiRenderStateAccess access) || !access.chibiplayer$isChibiActive()) {
            return;
        }

        ChibiTransformMetrics metrics = access.chibiplayer$getMetrics();
        double dy = 0.0;

        if (state.isCrouching) {
            dy += state.scale * metrics.crouchCompensationY();
        }
        if (state.isPassenger && metrics.adjustSittingHeight()) {
            dy += state.scale * metrics.passengerOffsetY();
        }

        if (dy != 0.0) {
            cir.setReturnValue(cir.getReturnValue().add(0.0, dy, 0.0));
        }
    }

    @Inject(
        method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Lnet/minecraft/client/model/geom/ModelPart;Z)V",
        at = @At("HEAD")
    )
    private void chibiplayer$prepareFirstPersonHand(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        Identifier skinTexture,
        ModelPart arm,
        boolean showSleeve,
        CallbackInfo ci
    ) {
        this.chibiplayer$firstPersonHandPosePushed = false;
        if ((Object) arm instanceof ChibiModelPartAccess access) {
            access.chibiplayer$clearChibiTag();
        }

        if (!ChibiPlayerClient.shouldApplyFirstPersonHand()) {
            return;
        }

        float handScale = ChibiPlayerClient.getMetrics().computeFirstPersonHandScale();
        if (Math.abs(handScale - 1.0f) < 1e-4f) {
            return;
        }

        AvatarRenderer<?> self = (AvatarRenderer<?>) (Object) this;
        boolean isLeftArm = (arm == self.getModel().leftArm);
        float anchorX = isLeftArm ? FP_HAND_ANCHOR_X : -FP_HAND_ANCHOR_X;

        // Skalakan PoseStack di sekitar poros pergelangan tangan agar tangan tetap pas di sudut layar
        // (dan juga tetap memegang tepi Map dengan rapi) tanpa mengganggu state ModelPart third-person.
        poseStack.pushPose();
        poseStack.translate(anchorX, FP_HAND_ANCHOR_Y, 0.0f);
        poseStack.scale(handScale, handScale, handScale);
        poseStack.translate(-anchorX, -FP_HAND_ANCHOR_Y, 0.0f);
        this.chibiplayer$firstPersonHandPosePushed = true;
    }

    @Inject(
        method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Lnet/minecraft/client/model/geom/ModelPart;Z)V",
        at = @At("RETURN")
    )
    private void chibiplayer$finishFirstPersonHand(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        Identifier skinTexture,
        ModelPart arm,
        boolean showSleeve,
        CallbackInfo ci
    ) {
        if (this.chibiplayer$firstPersonHandPosePushed) {
            poseStack.popPose();
            this.chibiplayer$firstPersonHandPosePushed = false;
        }
    }
}
