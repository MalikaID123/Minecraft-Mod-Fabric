package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.model.ChibiPartRole;
import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.custom.chibiplayer.render.ChibiModelPartAccess;
import com.custom.chibiplayer.render.ChibiRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mentransformasikan {@link PlayerModel} (meliputi skin utama + seluruh 2nd layer, 4 slot armor,
 * {@code PlayerCapeModel}, dan {@code PlayerEarsModel}) ke proporsi Chibi tanpa merusak animasi.
 *
 * <p>Prioritas {@code 10000} membuat {@code @At("TAIL")} berjalan paling akhir setelah mod animasi
 * pihak ketiga di {@code setupAnim}, serta menandai tiap {@link ModelPart} agar terlindungi
 * oleh {@link ModelPartMixin} bila ada mod yang mengubah pose saat {@code renderToBuffer}/{@code render}.
 */
@Mixin(value = PlayerModel.class, priority = 10000)
public abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> {
    protected PlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(
        method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
        at = @At("TAIL")
    )
    private void chibiplayer$applyChibiProportions(AvatarRenderState state, CallbackInfo ci) {
        if (!(state instanceof ChibiRenderStateAccess access) || !access.chibiplayer$isChibiActive()) {
            chibiplayer$clearPart(this.head);
            chibiplayer$clearPart(this.body);
            chibiplayer$clearPart(this.rightArm);
            chibiplayer$clearPart(this.leftArm);
            chibiplayer$clearPart(this.rightLeg);
            chibiplayer$clearPart(this.leftLeg);
            return;
        }

        ChibiTransformMetrics m = access.chibiplayer$getMetrics();
        chibiplayer$applyPart(this.head, ChibiPartRole.HEAD, m);
        chibiplayer$applyPart(this.body, ChibiPartRole.BODY, m);
        chibiplayer$applyPart(this.rightArm, ChibiPartRole.RIGHT_ARM, m);
        chibiplayer$applyPart(this.leftArm, ChibiPartRole.LEFT_ARM, m);
        chibiplayer$applyPart(this.rightLeg, ChibiPartRole.RIGHT_LEG, m);
        chibiplayer$applyPart(this.leftLeg, ChibiPartRole.LEFT_LEG, m);
    }

    @Inject(
        method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
        at = @At("HEAD")
    )
    private void chibiplayer$beginTranslateToHand(
        AvatarRenderState state,
        HumanoidArm arm,
        PoseStack poseStack,
        CallbackInfo ci
    ) {
        ModelPart armPart = this.getArm(arm);
        if ((Object) armPart instanceof ChibiModelPartAccess access) {
            access.chibiplayer$enforceBeforeRender();
            access.chibiplayer$setSuppressGuard(true);
        }
    }

    @Inject(
        method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
        at = @At("RETURN")
    )
    private void chibiplayer$endTranslateToHand(
        AvatarRenderState state,
        HumanoidArm arm,
        PoseStack poseStack,
        CallbackInfo ci
    ) {
        ModelPart armPart = this.getArm(arm);
        if ((Object) armPart instanceof ChibiModelPartAccess access) {
            access.chibiplayer$setSuppressGuard(false);
        }
    }

    @ModifyConstant(
        method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
        constant = @Constant(floatValue = 0.5F)
    )
    private float chibiplayer$scaleSlimHandOffset(
        float original,
        AvatarRenderState state,
        HumanoidArm arm,
        PoseStack poseStack
    ) {
        if (state instanceof ChibiRenderStateAccess access && access.chibiplayer$isChibiActive()) {
            return original * access.chibiplayer$getMetrics().bodyScale();
        }
        return original;
    }

    @Unique
    private static void chibiplayer$applyPart(ModelPart part, ChibiPartRole role, ChibiTransformMetrics metrics) {
        if ((Object) part instanceof ChibiModelPartAccess access) {
            access.chibiplayer$applyAndTag(role, metrics);
        } else {
            role.applyFromVanillaSpace(part, metrics);
        }
    }

    @Unique
    private static void chibiplayer$clearPart(ModelPart part) {
        if ((Object) part instanceof ChibiModelPartAccess access) {
            access.chibiplayer$clearChibiTag();
        }
    }
}
