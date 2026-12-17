package com.custom.gravestone.client.render;

import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.entity.GhostPlayerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.UUID;

/**
 * Renderer untuk {@link GhostPlayerEntity} pada Minecraft 26.3:
 * mendukung model lengan normal (WIDE) & ramping (SLIM), seluruh layer skin luar,
 * armor, custom head, elytra/wings, dan item di tangan.
 */
public class PlayerGhostRenderer extends LivingEntityRenderer<GhostPlayerEntity, AvatarRenderState, PlayerModel> {
    private final PlayerModel wideModel;
    private final PlayerModel slimModel;
    private final PlayerSkinRenderCache skinRenderCache;
    private final ItemModelResolver itemModelResolver;

    public PlayerGhostRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.model;
        this.slimModel = new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.skinRenderCache = context.getPlayerSkinRenderCache();
        this.itemModelResolver = context.getItemModelResolver();

        this.addLayer(new HumanoidArmorLayer<>(
            this,
            ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
            context.getEquipmentRenderer()
        ));
        this.addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
        this.addLayer(new WingsLayer<>(this, context.getModelSet(), context.getEquipmentRenderer()));
        this.addLayer(new ItemInHandLayer<>(this));
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    @Override
    public void extractRenderState(GhostPlayerEntity entity, AvatarRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTick, this.itemModelResolver);

        UUID uuid = entity.getPlayerUuid();
        PlayerSkin skin;
        if (uuid != null && !DeathRecord.EMPTY_UUID.equals(uuid)) {
            skin = this.skinRenderCache.getOrDefault(ResolvableProfile.createUnresolved(uuid)).playerSkin();
        } else {
            skin = DefaultPlayerSkin.get(entity.getUUID());
        }
        state.skin = skin;

        state.showHat = entity.isWearing(PlayerModelPart.HAT);
        state.showJacket = entity.isWearing(PlayerModelPart.JACKET);
        state.showLeftPants = entity.isWearing(PlayerModelPart.LEFT_PANTS_LEG);
        state.showRightPants = entity.isWearing(PlayerModelPart.RIGHT_PANTS_LEG);
        state.showLeftSleeve = entity.isWearing(PlayerModelPart.LEFT_SLEEVE);
        state.showRightSleeve = entity.isWearing(PlayerModelPart.RIGHT_SLEEVE);
        state.showCape = false;
    }

    @Override
    public void submit(
        AvatarRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraRenderState
    ) {
        this.model = (state.skin != null && state.skin.model() == PlayerModelType.SLIM)
            ? this.slimModel
            : this.wideModel;
        super.submit(state, poseStack, collector, cameraRenderState);
    }

    @Override
    protected void scale(AvatarRenderState state, PoseStack poseStack) {
        float s = 0.9375F;
        poseStack.scale(s, s, s);
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        if (state.skin != null) {
            return state.skin.body().texturePath();
        }
        return DefaultPlayerSkin.getDefaultTexture();
    }
}
