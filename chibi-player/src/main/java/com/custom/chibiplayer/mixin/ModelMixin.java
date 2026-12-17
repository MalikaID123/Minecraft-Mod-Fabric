package com.custom.chibiplayer.mixin;

import com.custom.chibiplayer.render.ChibiModelPartAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Guard tambahan tepat sebelum {@code Model#renderToBuffer} memanggil {@code root().render(...)},
 * memastikan seluruh bagian utama {@link HumanoidModel} tetap berada pada posisi Chibi apabila
 * ada mod animasi yang memodifikasi pose di antara {@code setupAnim} dan {@code renderToBuffer}.
 */
@Mixin(value = Model.class, priority = 500)
public abstract class ModelMixin {
    @Inject(
        method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
        at = @At("HEAD")
    )
    private void chibiplayer$enforceBeforeBufferRender(
        PoseStack poseStack,
        VertexConsumer vertexConsumer,
        int packedLight,
        int packedOverlay,
        int color,
        CallbackInfo ci
    ) {
        if ((Object) this instanceof HumanoidModel<?> humanoid) {
            chibiplayer$enforcePart(humanoid.head);
            chibiplayer$enforcePart(humanoid.body);
            chibiplayer$enforcePart(humanoid.rightArm);
            chibiplayer$enforcePart(humanoid.leftArm);
            chibiplayer$enforcePart(humanoid.rightLeg);
            chibiplayer$enforcePart(humanoid.leftLeg);
        }
    }

    @Unique
    private static void chibiplayer$enforcePart(ModelPart part) {
        if ((Object) part instanceof ChibiModelPartAccess access) {
            access.chibiplayer$enforceBeforeRender();
        }
    }
}
