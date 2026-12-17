package com.custom.dynamicthirdperson.mixin;

import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import com.custom.dynamicthirdperson.render.PlayerFadeStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Memudarkan model LocalPlayer secara mulus (translucent ARGB) ketika kamera orang ketiga
 * terdesak mendekati tembok di dunia, sambil menjaga render karakter di GUI Inventory/Preview tetap 100% solid.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<
    T extends LivingEntity,
    S extends LivingEntityRenderState,
    M extends EntityModel<? super S>
> {
    @Unique
    private float dynamicthirdperson$activeAlpha = 1.0f;

    @Shadow
    public abstract Identifier getTextureLocation(S state);

    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void dynamicthirdperson$tagLocalPlayerState(
        T entity,
        S state,
        float partialTick,
        CallbackInfo ci
    ) {
        if (state instanceof PlayerFadeStateAccess access) {
            Minecraft client = Minecraft.getInstance();
            access.dynamicthirdperson$setLocalPlayer(client.player != null && entity == client.player);
        }
    }

    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void dynamicthirdperson$prepareCloseWallFade(
        S state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraRenderState,
        CallbackInfo ci
    ) {
        this.dynamicthirdperson$activeAlpha = 1.0f;

        // cameraRenderState.initialized bernilai false saat merender karakter di Inventory / Config Preview GUI
        if (cameraRenderState == null || !cameraRenderState.initialized) {
            return;
        }

        if (state instanceof PlayerFadeStateAccess access && access.dynamicthirdperson$isLocalPlayer()) {
            float alpha = DynamicCameraController.getInstance().computeRenderPlayerAlpha();
            if (alpha <= 0.05f) {
                ci.cancel();
                return;
            }
            if (alpha < 0.99f) {
                this.dynamicthirdperson$activeAlpha = alpha;
            }
        }
    }

    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("RETURN")
    )
    private void dynamicthirdperson$resetCloseWallFade(
        S state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraRenderState,
        CallbackInfo ci
    ) {
        this.dynamicthirdperson$activeAlpha = 1.0f;
    }

    @Inject(
        method = "getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void dynamicthirdperson$useTranslucentRenderTypeWhenFading(
        S state,
        boolean bodyVisible,
        boolean translucent,
        boolean glowing,
        CallbackInfoReturnable<RenderType> cir
    ) {
        if (this.dynamicthirdperson$activeAlpha < 0.99f && bodyVisible) {
            cir.setReturnValue(RenderTypes.entityTranslucentCull(this.getTextureLocation(state)));
        }
    }

    @Inject(
        method = "getModelTint(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)I",
        at = @At("RETURN"),
        cancellable = true
    )
    private void dynamicthirdperson$applyFadeTint(S state, CallbackInfoReturnable<Integer> cir) {
        if (this.dynamicthirdperson$activeAlpha < 0.99f) {
            cir.setReturnValue(ARGB.multiply(cir.getReturnValue(), ARGB.white(this.dynamicthirdperson$activeAlpha)));
        }
    }
}
