package com.autocinematic.mixin;

import com.autocinematic.AutoCinematicClient;
import com.autocinematic.camera.CameraPose;
import com.autocinematic.camera.CameraTrajectoryCalculator;
import com.autocinematic.camera.CinematicController;
import com.autocinematic.config.AutoCinematicConfig;
import com.autocinematic.config.CollisionMode;
import com.autocinematic.render.ClientCameraCollision;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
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
	private float eyeHeight;

	@Shadow
	private float eyeHeightOld;

	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void autocinematic$applyOrbitCamera(float partialTicks, CallbackInfo ci) {
		if (this.entity == null || this.level == null) {
			return;
		}

		AutoCinematicConfig config = AutoCinematicClient.getConfig();
		CinematicController controller = AutoCinematicClient.getController();
		double dt = controller.stepFrame(config, this.minecraft.isPaused());

		if (!controller.isCinematicActiveOrTransitioning()) {
			return;
		}

		CameraPose baseline = new CameraPose(
				this.position.x,
				this.position.y,
				this.position.z,
				this.yRot,
				this.xRot
		);

		double focusX = Mth.lerp(partialTicks, this.entity.xo, this.entity.getX());
		double focusY = Mth.lerp(partialTicks, this.entity.yo, this.entity.getY())
				+ Mth.lerp(partialTicks, this.eyeHeightOld, this.eyeHeight) * 0.78;
		double focusZ = Mth.lerp(partialTicks, this.entity.zo, this.entity.getZ());

		ClientCameraCollision collisionResolver = new ClientCameraCollision(this.level, this.entity);
		CameraPose targetPose = controller.getTrajectoryCalculator().updateAndCompute(
				dt,
				focusX, focusY, focusZ,
				config,
				collisionResolver
		);

		float weight = controller.getTransitionWeight();
		CameraPose blended = CameraPose.lerp(baseline, targetPose, weight);

		double renderX = blended.x();
		double renderY = blended.y();
		double renderZ = blended.z();
		if (weight > 0.02f && weight < 0.999f && config.effectiveCollisionMode() != CollisionMode.OFF) {
			double[] safeBlend = CameraTrajectoryCalculator.resolveSafePassBehindPosition(
					focusX, focusY, focusZ,
					renderX, renderY, renderZ,
					false, 0.0, 0.0, 0.0,
					collisionResolver
			);
			renderX = safeBlend[0];
			renderY = safeBlend[1];
			renderZ = safeBlend[2];
		}

		this.setPosition(renderX, renderY, renderZ);
		this.setRotation(blended.yaw(), blended.pitch());

		if (weight > 0.05f) {
			this.detached = true;
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void autocinematic$applyCinematicFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
		CinematicController controller = AutoCinematicClient.getController();
		float weight = controller.getTransitionWeight();
		if (weight <= 0.001f) {
			return;
		}
		float shotFovDelta = controller.getTrajectoryCalculator().getCurrentShotFovDelta();
		float fovOffset = (AutoCinematicClient.getConfig().cinematicFovOffset + shotFovDelta) * weight;
		if (Math.abs(fovOffset) > 0.001f) {
			float adjusted = Math.clamp(cir.getReturnValue() + fovOffset, 30.0f, 130.0f);
			cir.setReturnValue(adjusted);
		}
	}
}
