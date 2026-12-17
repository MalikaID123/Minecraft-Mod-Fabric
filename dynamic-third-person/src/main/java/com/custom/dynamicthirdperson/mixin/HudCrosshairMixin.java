package com.custom.dynamicthirdperson.mixin;

import com.custom.dynamicthirdperson.DynamicThirdPersonClient;
import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import com.custom.dynamicthirdperson.compat.SpatialGuiCompat;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Merender crosshair adaptif (Dynamic Projected atau Centered) beserta indikator cooldown serangan
 * ketika berada di mode Third Person, serta otomatis menyembunyikannya saat layar GUI terbuka
 * atau Spatial GUI sedang aktif.
 */
@Mixin(value = Hud.class, priority = 1100)
public abstract class HudCrosshairMixin {
    @Shadow
    @Final
    private static Identifier CROSSHAIR_SPRITE;

    @Shadow
    @Final
    private static Identifier CROSSHAIR_ATTACK_INDICATOR_FULL_SPRITE;

    @Shadow
    @Final
    private static Identifier CROSSHAIR_ATTACK_INDICATOR_BACKGROUND_SPRITE;

    @Shadow
    @Final
    private static Identifier CROSSHAIR_ATTACK_INDICATOR_PROGRESS_SPRITE;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    protected abstract boolean canRenderCrosshairForSpectator(HitResult hitResult);

    @Inject(
        method = "extractCrosshair(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void dynamicthirdperson$renderThirdPersonCrosshair(
        GuiGraphicsExtractor graphics,
        DeltaTracker deltaTracker,
        CallbackInfo ci
    ) {
        CameraType cameraType = this.minecraft.options.getCameraType();
        if (cameraType.isFirstPerson()) {
            return;
        }
        // Jangan pernah menggambar crosshair di atas layar GUI terbuka (Inventory, Chest, Spatial GUI, dsb.)
        if (this.minecraft.gui.screen() != null || SpatialGuiCompat.shouldSuppressThirdPersonCrosshair()) {
            return;
        }
        if (!DynamicThirdPersonClient.shouldRenderThirdPersonCrosshair(cameraType)) {
            return;
        }
        if (this.minecraft.player == null || this.minecraft.gameMode == null) {
            return;
        }
        if (this.minecraft.gameMode.getPlayerMode() == GameType.SPECTATOR
            && !this.canRenderCrosshairForSpectator(this.minecraft.hitResult)) {
            ci.cancel();
            return;
        }
        if (this.minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR)) {
            ci.cancel();
            return;
        }

        Vec2 screenPos = DynamicCameraController.getInstance().computeCrosshairScreenPosition(
            this.minecraft,
            graphics.guiWidth(),
            graphics.guiHeight(),
            deltaTracker
        );

        int centerX = Math.round(screenPos.x);
        int centerY = Math.round(screenPos.y);

        graphics.nextStratum();
        graphics.blitSprite(
            RenderPipelines.CROSSHAIR,
            CROSSHAIR_SPRITE,
            centerX - 7,
            centerY - 7,
            15,
            15
        );

        if (this.minecraft.options.attackIndicator().get() == AttackIndicatorStatus.CROSSHAIR) {
            float strength = this.minecraft.player.getAttackStrengthScale(0.0f);
            boolean showFullTarget = false;

            if (this.minecraft.crosshairPickEntity instanceof LivingEntity
                && strength >= 1.0f
                && this.minecraft.player.getCurrentItemAttackStrengthDelay() > 5.0f
                && this.minecraft.crosshairPickEntity.isAlive()) {
                AttackRange range = this.minecraft.player.getActiveItem().get(DataComponents.ATTACK_RANGE);
                showFullTarget = (range == null)
                    || (this.minecraft.hitResult != null
                        && range.isInRange(this.minecraft.player, this.minecraft.hitResult.getLocation()));
            }

            int indX = centerX - 8;
            int indY = centerY + 9;
            if (showFullTarget) {
                graphics.blitSprite(
                    RenderPipelines.CROSSHAIR,
                    CROSSHAIR_ATTACK_INDICATOR_FULL_SPRITE,
                    indX,
                    indY,
                    16,
                    16
                );
            } else if (strength < 1.0f) {
                int progressW = (int) (strength * 17.0f);
                graphics.blitSprite(
                    RenderPipelines.CROSSHAIR,
                    CROSSHAIR_ATTACK_INDICATOR_BACKGROUND_SPRITE,
                    indX,
                    indY,
                    16,
                    4
                );
                graphics.blitSprite(
                    RenderPipelines.CROSSHAIR,
                    CROSSHAIR_ATTACK_INDICATOR_PROGRESS_SPRITE,
                    16,
                    4,
                    0,
                    0,
                    indX,
                    indY,
                    progressW,
                    4
                );
            }
        }

        ci.cancel();
    }
}
