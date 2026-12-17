package com.custom.gravestone.client.render;

import com.custom.gravestone.block.GraveStoneBlock;
import com.custom.gravestone.block.entity.GraveStoneBlockEntity;
import com.custom.gravestone.config.GravestoneConfig;
import com.custom.gravestone.death.DeathRecord;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.skull.SkullModel;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Renderer BlockEntity untuk blok Gravestone pada Minecraft 26.3:
 * 1. Merender nama pemilik/kustom di sisi depan batu nisan (auto-scale & warna hex config).
 * 2. Merender kepala/skull 3D skin pemain yang miring di atas gundukan tanah bila ada blok solid di bawahnya.
 */
public class GravestoneBlockEntityRenderer
    implements BlockEntityRenderer<GraveStoneBlockEntity, GravestoneBlockEntityRenderState> {

    private final Font font;
    private final SkullModel skullModel;
    private final PlayerSkinRenderCache skinRenderCache;

    public GravestoneBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.skullModel = new SkullModel(context.bakeLayer(ModelLayers.PLAYER_HEAD));
        this.skinRenderCache = context.playerSkinRenderCache();
    }

    @Override
    public GravestoneBlockEntityRenderState createRenderState() {
        return new GravestoneBlockEntityRenderState();
    }

    @Override
    public void extractRenderState(
        GraveStoneBlockEntity blockEntity,
        GravestoneBlockEntityRenderState state,
        float partialTick,
        Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPosition, breakProgress);

        state.graveName = blockEntity.getGraveName();
        state.facing = blockEntity.getBlockState().getValue(GraveStoneBlock.FACING);
        GravestoneConfig config = GravestoneConfig.get();
        state.textColorArgb = config.getGraveTextColorArgb();
        state.renderSkull = false;
        state.skullRenderType = null;

        if (state.graveName == null || !config.renderSkull) {
            return;
        }

        UUID playerUuid = blockEntity.getDeath().getPlayerUuid();
        if (playerUuid == null || DeathRecord.EMPTY_UUID.equals(playerUuid)) {
            return;
        }

        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        BlockPos belowPos = blockEntity.getBlockPos().below();
        BlockState belowState = level.getBlockState(belowPos);
        if (!belowState.isRedstoneConductor(level, belowPos)) {
            return;
        }

        ResolvableProfile profile = ResolvableProfile.createUnresolved(playerUuid);
        PlayerSkinRenderCache.RenderInfo renderInfo = this.skinRenderCache.getOrDefault(profile);
        state.skullRenderType = renderInfo.renderType();
        state.renderSkull = state.skullRenderType != null;
    }

    @Override
    public void submit(
        GravestoneBlockEntityRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraRenderState
    ) {
        if (state.graveName == null) {
            return;
        }

        // 1. Render teks nama di sisi depan batu nisan
        poseStack.pushPose();
        poseStack.translate(0.5, 1.0, 0.5);
        poseStack.rotateDegrees(Axis.XP, 180.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F + state.facing.toYRot());

        int textWidth = Math.max(1, this.font.width(state.graveName));
        double textScale = Math.min(0.8 / (double) textWidth, 0.02);

        poseStack.translate(0.0, 0.3, 0.37);
        poseStack.scale((float) textScale, (float) textScale, (float) textScale);

        float left = -textWidth / 2.0F;
        collector.submitText(
            poseStack,
            left,
            0.0F,
            state.graveName.getVisualOrderText(),
            false,
            Font.DisplayMode.NORMAL,
            state.lightCoords,
            state.textColorArgb,
            0,
            0
        );
        poseStack.popPose();

        // 2. Render kepala 3D skin pemain miring di gundukan tanah
        if (state.renderSkull && state.skullRenderType != null) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.0, 0.5);
            poseStack.rotateDegrees(Axis.YP, 180.0F - state.facing.toYRot());
            poseStack.rotateDegrees(Axis.YP, -26.0F);
            poseStack.translate(0.0, -0.14, 0.18);
            poseStack.rotateDegrees(Axis.XP, 180.0F);
            poseStack.rotateDegrees(Axis.XP, -61.0F);

            SkullBlockRenderer.submitSkull(
                0.0F,
                poseStack,
                collector,
                state.lightCoords,
                this.skullModel,
                state.skullRenderType,
                0,
                state.breakProgress
            );
            poseStack.popPose();
        }
    }
}
