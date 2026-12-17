package com.autocinematic.camera;

import com.autocinematic.config.AutoCinematicConfig;
import com.autocinematic.config.CameraMode;
import com.autocinematic.config.CollisionMode;
import com.autocinematic.config.CutDirectionGroup;
import com.autocinematic.config.CutFocusMode;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Pure trajectory calculator for all cinematic camera modes, dynamic shot blending,
 * single-direction linear dolly/crane instant cuts with acceleration, and 3D safe-space collision solving.
 */
public class CameraTrajectoryCalculator {
	/**
	 * Legacy single-method line-of-sight resolver preserved for convenience and testing.
	 */
	@FunctionalInterface
	public interface CollisionDistanceResolver {
		double resolveMaxDistance(
				double focusX, double focusY, double focusZ,
				double desiredX, double desiredY, double desiredZ,
				double desiredDistance
		);
	}

	/**
	 * Camera movement envelope relative to the player's focus point, shared between trajectory math and GUI preview.
	 */
	public record ScopeBounds(
			double minHorizRadius,
			double maxHorizRadius,
			double minOffsetY,
			double maxOffsetY
	) {
	}

	private record DynamicShotProfile(
			double radiusMultiplier,
			double heightOffsetDelta,
			double speedMultiplier,
			double directionSign,
			double lookYOffset
	) {
	}

	private static final DynamicShotProfile[] DYNAMIC_SHOTS = {
			new DynamicShotProfile(1.00, 0.25, 1.00, 1.0, 0.05),   // Classic hero medium orbit
			new DynamicShotProfile(1.55, 2.40, 0.70, 1.0, -0.15),  // High crane sweeping shot
			new DynamicShotProfile(0.82, -0.85, 0.85, -1.0, 0.25), // Low dramatic upward reverse close-up
			new DynamicShotProfile(1.30, 1.15, 1.15, -1.0, 0.00)   // Wide horizon pan
	};

	private static final double DYNAMIC_BLEND_SECONDS = 2.5;
	public static final double MIN_CAMERA_DISTANCE = 0.65;
	public static final double MIN_RANDOM_CUT_DISTANCE = 1.30;
	private static final double MIN_RANDOM_CUT_ANGLE_SEP_DEG = 55.0;
	private static final float MAX_RANDOM_CUT_FOV_DELTA = 4.0f;
	private static final int RANDOM_CUT_CANDIDATE_SAMPLES = 18;

	private static final double COLLISION_SHRINK_RATE = 18.0;
	private static final double COLLISION_EXPAND_RATE = 4.0;

	private static final double DIAG = 1.0 / Math.sqrt(2.0);
	private static final double[][] PUSH_OUT_DIRECTIONS = {
			// 6 cardinal axes
			{1.0, 0.0, 0.0}, {-1.0, 0.0, 0.0},
			{0.0, 1.0, 0.0}, {0.0, -1.0, 0.0},
			{0.0, 0.0, 1.0}, {0.0, 0.0, -1.0},
			// 12 face diagonals
			{DIAG, DIAG, 0.0}, {DIAG, -DIAG, 0.0}, {-DIAG, DIAG, 0.0}, {-DIAG, -DIAG, 0.0},
			{DIAG, 0.0, DIAG}, {DIAG, 0.0, -DIAG}, {-DIAG, 0.0, DIAG}, {-DIAG, 0.0, -DIAG},
			{0.0, DIAG, DIAG}, {0.0, DIAG, -DIAG}, {0.0, -DIAG, DIAG}, {0.0, -DIAG, -DIAG}
	};
	private static final double[] LOCAL_PUSH_RADII = {0.16, 0.32, 0.50, 0.70, 0.92, 1.15};

	private final RandomGenerator random;

	private double orbitAngleDeg = 180.0;
	private float initialPlayerYawDeg = 0.0f;
	private double elapsedSeconds = 0.0;
	private double smoothedDistance = -1.0;

	private int previousShotIndex = 0;
	private int currentShotIndex = 0;
	private double shotElapsedSeconds = 0.0;

	// Pass-behind collision continuity state
	private boolean hasPrevSafeCam = false;
	private double prevSafeCamX = 0.0;
	private double prevSafeCamY = 0.0;
	private double prevSafeCamZ = 0.0;
	private double pushOffsetX = 0.0;
	private double pushOffsetY = 0.0;
	private double pushOffsetZ = 0.0;

	// Random Cut (single-direction straight rail + acceleration + instant cut) state
	private CameraMode lastActiveMode = null;
	private boolean randomCutInitialized = false;
	private double railStartOffsetX = 0.0;
	private double railStartOffsetY = 1.2;
	private double railStartOffsetZ = 4.5;
	private double roamOffsetX = 0.0;
	private double roamOffsetY = 1.2;
	private double roamOffsetZ = 4.5;
	private double railDirX = 1.0;
	private double railDirY = 0.0;
	private double railDirZ = 0.0;
	private double railTravelDistance = 0.0;

	private boolean activeShotParallelPan = false;
	private float lockedParallelYaw = 0.0f;
	private float lockedParallelPitch = 0.0f;
	private double roamLookOffsetX = 0.0;
	private double roamLookOffsetY = 0.0;
	private double roamLookOffsetZ = 0.0;
	private double currentCutSwitchDuration = 12.0;
	private float currentShotFovDelta = 0.0f;

	public CameraTrajectoryCalculator() {
		this(new SplittableRandom());
	}

	public CameraTrajectoryCalculator(RandomGenerator random) {
		this.random = random;
	}

	/**
	 * Computes the active horizontal and vertical scope bounds relative to the player's focus point.
	 */
	public static ScopeBounds computeScopeBounds(AutoCinematicConfig config) {
		CameraMode mode = config.cameraMode != null ? config.cameraMode : CameraMode.WAVE_ORBIT;
		double r = Math.max(AutoCinematicConfig.MIN_ORBIT_RADIUS, config.orbitRadius);
		double h = config.verticalOffset;
		double up = Math.max(AutoCinematicConfig.MIN_SCOPE_VERTICAL_EXTENT, config.upperScopeBlocks);
		double down = Math.max(AutoCinematicConfig.MIN_SCOPE_VERTICAL_EXTENT, config.lowerScopeBlocks);

		return switch (mode) {
			case CLASSIC_ORBIT -> new ScopeBounds(r, r, h, h);
			case WAVE_ORBIT -> new ScopeBounds(
					Math.max(MIN_CAMERA_DISTANCE + 0.5, r * 0.86),
					r * 1.14,
					h - 0.28 * down,
					h + 0.28 * up
			);
			case AERIAL_SHOWCASE -> new ScopeBounds(r * 1.45, r * 1.45, h + 3.2, h + 3.2);
			case DYNAMIC_SHOWCASE -> new ScopeBounds(
					Math.max(MIN_CAMERA_DISTANCE + 0.5, r * 0.82),
					r * 1.55,
					h - Math.min(down * 0.45, 2.8) - 0.25,
					h + Math.max(2.40, up * 0.80) + 0.25
			);
			case RANDOM_CUT -> {
				double minR = Math.max(MIN_RANDOM_CUT_DISTANCE, r * 0.55);
				double maxR = Math.max(minR + 0.8, r * 1.60);
				yield new ScopeBounds(minR, maxR, h - down, h + up);
			}
		};
	}

	/**
	 * Computes the instantaneous straight-line rail speed (blocks/s) at {@code shotElapsedSeconds}
	 * given base speed and signed acceleration.
	 */
	public static double computeInstantRailSpeed(
			double shotElapsedSeconds,
			double shotDurationSeconds,
			float baseSpeed,
			float acceleration
	) {
		double t = Math.max(0.0, shotElapsedSeconds);
		double vBase = Math.max(0.0, baseSpeed);
		if (Math.abs(acceleration) < 1.0e-4f) {
			return vBase;
		}
		if (acceleration > 0.0f) {
			double vStart = vBase * 0.35;
			return Math.min(8.0, vStart + acceleration * t);
		} else {
			double rampSpan = Math.min(Math.max(1.0, shotDurationSeconds * 0.65), 3.5);
			double vStart = vBase + Math.abs(acceleration) * rampSpan;
			double vFloor = vBase * 0.15;
			return Math.max(vFloor, vStart + acceleration * t);
		}
	}

	/**
	 * Resets the trajectory state when entering cinematic mode.
	 */
	public void reset(float playerYawDeg, AutoCinematicConfig config) {
		this.initialPlayerYawDeg = playerYawDeg;
		this.orbitAngleDeg = CameraPose.wrapDegrees(playerYawDeg + 180.0f);
		this.elapsedSeconds = 0.0;
		this.smoothedDistance = config.orbitRadius;
		this.previousShotIndex = 0;
		this.currentShotIndex = 0;
		this.shotElapsedSeconds = 0.0;
		this.hasPrevSafeCam = false;
		this.pushOffsetX = 0.0;
		this.pushOffsetY = 0.0;
		this.pushOffsetZ = 0.0;
		this.lastActiveMode = null;
		this.randomCutInitialized = false;
		this.railTravelDistance = 0.0;
		this.currentShotFovDelta = 0.0f;
	}

	/**
	 * Triggers an immediate new cut on the next update when running {@link CameraMode#RANDOM_CUT}.
	 */
	public void forceNextRandomCut() {
		if (this.randomCutInitialized) {
			this.shotElapsedSeconds = this.currentCutSwitchDuration + 0.01;
		}
	}

	/**
	 * Overload accepting the legacy line-of-sight resolver.
	 */
	public CameraPose updateAndCompute(
			double deltaSeconds,
			double focusX, double focusY, double focusZ,
			AutoCinematicConfig config,
			CollisionDistanceResolver distanceResolver
	) {
		CameraCollisionResolver wrapped = distanceResolver == null ? null : new CameraCollisionResolver() {
			@Override
			public double resolveLineOfSightDistance(
					double fx, double fy, double fz,
					double dx, double dy, double dz,
					double dist
			) {
				return distanceResolver.resolveMaxDistance(fx, fy, fz, dx, dy, dz, dist);
			}

			@Override
			public boolean isCameraInsideBlock(double camX, double camY, double camZ) {
				return false;
			}
		};
		return updateAndCompute(deltaSeconds, focusX, focusY, focusZ, config, wrapped);
	}

	/**
	 * Advances the trajectory clock by {@code deltaSeconds} and computes the target cinematic pose.
	 */
	public CameraPose updateAndCompute(
			double deltaSeconds,
			double focusX, double focusY, double focusZ,
			AutoCinematicConfig config,
			CameraCollisionResolver collisionResolver
	) {
		double dt = Math.clamp(deltaSeconds, 0.0, 0.1);
		elapsedSeconds += dt;

		CameraMode mode = config.cameraMode != null ? config.cameraMode : CameraMode.WAVE_ORBIT;
		CollisionMode collisionMode = config.effectiveCollisionMode();

		if (mode != lastActiveMode) {
			if (mode == CameraMode.RANDOM_CUT) {
				randomCutInitialized = false;
			} else {
				currentShotFovDelta = 0.0f;
			}
			lastActiveMode = mode;
		}

		if (mode == CameraMode.RANDOM_CUT) {
			return updateAndComputeRandomCut(dt, focusX, focusY, focusZ, config, collisionMode, collisionResolver);
		}

		currentShotFovDelta = 0.0f;
		double baseDirSign = config.orbitDirection != null ? config.orbitDirection.sign() : 1.0;
		double upScope = Math.max(AutoCinematicConfig.MIN_SCOPE_VERTICAL_EXTENT, config.upperScopeBlocks);
		double downScope = Math.max(AutoCinematicConfig.MIN_SCOPE_VERTICAL_EXTENT, config.lowerScopeBlocks);

		double radius;
		double heightOffset;
		double speedDegPerSec;
		double lookYOffset = 0.0;

		switch (mode) {
			case CLASSIC_ORBIT -> {
				radius = config.orbitRadius;
				heightOffset = config.verticalOffset;
				speedDegPerSec = config.orbitSpeed * baseDirSign;
			}
			case WAVE_ORBIT -> {
				double wave = Math.sin(elapsedSeconds * 0.45);
				double breathe = Math.sin(elapsedSeconds * 0.30);
				double vertAmp = wave >= 0.0 ? 0.28 * upScope : 0.28 * downScope;
				radius = Math.max(MIN_CAMERA_DISTANCE + 0.5, config.orbitRadius * (1.0 + 0.14 * breathe));
				heightOffset = config.verticalOffset + vertAmp * wave;
				speedDegPerSec = config.orbitSpeed * baseDirSign;
				lookYOffset = 0.12 * Math.cos(elapsedSeconds * 0.45);
			}
			case AERIAL_SHOWCASE -> {
				radius = config.orbitRadius * 1.45;
				heightOffset = config.verticalOffset + 3.2;
				speedDegPerSec = config.orbitSpeed * 0.65 * baseDirSign;
				lookYOffset = -0.15;
			}
			case DYNAMIC_SHOWCASE -> {
				shotElapsedSeconds += dt;
				double switchInterval = Math.max(AutoCinematicConfig.MIN_DYNAMIC_SWITCH_SECONDS, config.dynamicSwitchSeconds);
				if (shotElapsedSeconds >= switchInterval) {
					shotElapsedSeconds -= switchInterval;
					previousShotIndex = currentShotIndex;
					currentShotIndex = (currentShotIndex + 1) % DYNAMIC_SHOTS.length;
				}
				double blendT = smoothstep(Math.clamp(shotElapsedSeconds / DYNAMIC_BLEND_SECONDS, 0.0, 1.0));
				DynamicShotProfile prev = DYNAMIC_SHOTS[previousShotIndex];
				DynamicShotProfile curr = DYNAMIC_SHOTS[currentShotIndex];

				double prevH = adjustDynamicHeight(prev.heightOffsetDelta, upScope, downScope);
				double currH = adjustDynamicHeight(curr.heightOffsetDelta, upScope, downScope);

				double radiusMult = lerp(prev.radiusMultiplier, curr.radiusMultiplier, blendT);
				double heightDelta = lerp(prevH, currH, blendT);
				double speedMult = lerp(prev.speedMultiplier, curr.speedMultiplier, blendT);
				double dirMult = lerp(prev.directionSign, curr.directionSign, blendT);

				radius = Math.max(MIN_CAMERA_DISTANCE + 0.5, config.orbitRadius * radiusMult);
				heightOffset = config.verticalOffset + heightDelta + 0.25 * Math.sin(elapsedSeconds * 0.35);
				speedDegPerSec = config.orbitSpeed * speedMult * baseDirSign * dirMult;
				lookYOffset = lerp(prev.lookYOffset, curr.lookYOffset, blendT);
			}
			default -> {
				radius = config.orbitRadius;
				heightOffset = config.verticalOffset;
				speedDegPerSec = config.orbitSpeed * baseDirSign;
			}
		}

		orbitAngleDeg = CameraPose.wrapDegrees((float) (orbitAngleDeg + speedDegPerSec * dt));
		double rad = Math.toRadians(orbitAngleDeg);

		double dirX = -Math.sin(rad) * radius;
		double dirY = heightOffset;
		double dirZ = Math.cos(rad) * radius;
		double desiredDistance = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
		if (desiredDistance < 1.0e-4) {
			desiredDistance = MIN_CAMERA_DISTANCE;
			dirZ = -desiredDistance;
		}

		double nx = dirX / desiredDistance;
		double ny = dirY / desiredDistance;
		double nz = dirZ / desiredDistance;

		double desiredCamX = focusX + dirX;
		double desiredCamY = focusY + dirY;
		double desiredCamZ = focusZ + dirZ;

		double finalCamX;
		double finalCamY;
		double finalCamZ;

		if (collisionMode == CollisionMode.PULL_IN && collisionResolver != null) {
			double allowedDistance = collisionResolver.resolveLineOfSightDistance(
					focusX, focusY, focusZ,
					desiredCamX, desiredCamY, desiredCamZ,
					desiredDistance
			);
			allowedDistance = Math.clamp(allowedDistance, MIN_CAMERA_DISTANCE, desiredDistance);
			updateSmoothedDistance(allowedDistance, dt);
			finalCamX = focusX + nx * smoothedDistance;
			finalCamY = focusY + ny * smoothedDistance;
			finalCamZ = focusZ + nz * smoothedDistance;
			double[] safe = resolveSafePassBehindPosition(
					focusX, focusY, focusZ,
					finalCamX, finalCamY, finalCamZ,
					hasPrevSafeCam, prevSafeCamX, prevSafeCamY, prevSafeCamZ,
					collisionResolver
			);
			finalCamX = safe[0];
			finalCamY = safe[1];
			finalCamZ = safe[2];
		} else if (collisionMode == CollisionMode.PASS_BEHIND && collisionResolver != null) {
			smoothedDistance = desiredDistance;
			double[] safeTarget = resolveSafePassBehindPosition(
					focusX, focusY, focusZ,
					desiredCamX, desiredCamY, desiredCamZ,
					hasPrevSafeCam, prevSafeCamX, prevSafeCamY, prevSafeCamZ,
					collisionResolver
			);
			double targetPushX = safeTarget[0] - desiredCamX;
			double targetPushY = safeTarget[1] - desiredCamY;
			double targetPushZ = safeTarget[2] - desiredCamZ;
			double targetPushMag = Math.hypot(targetPushX, Math.hypot(targetPushY, targetPushZ));
			double currentPushMag = Math.hypot(pushOffsetX, Math.hypot(pushOffsetY, pushOffsetZ));

			if (dt <= 0.0) {
				pushOffsetX = targetPushX;
				pushOffsetY = targetPushY;
				pushOffsetZ = targetPushZ;
			} else {
				double rate = targetPushMag > currentPushMag ? COLLISION_SHRINK_RATE : COLLISION_EXPAND_RATE;
				double alpha = 1.0 - Math.exp(-rate * dt);
				pushOffsetX += (targetPushX - pushOffsetX) * alpha;
				pushOffsetY += (targetPushY - pushOffsetY) * alpha;
				pushOffsetZ += (targetPushZ - pushOffsetZ) * alpha;
			}

			double candX = desiredCamX + pushOffsetX;
			double candY = desiredCamY + pushOffsetY;
			double candZ = desiredCamZ + pushOffsetZ;

			double[] guaranteedSafe = resolveSafePassBehindPosition(
					focusX, focusY, focusZ,
					candX, candY, candZ,
					hasPrevSafeCam, prevSafeCamX, prevSafeCamY, prevSafeCamZ,
					collisionResolver
			);
			finalCamX = guaranteedSafe[0];
			finalCamY = guaranteedSafe[1];
			finalCamZ = guaranteedSafe[2];
			pushOffsetX = finalCamX - desiredCamX;
			pushOffsetY = finalCamY - desiredCamY;
			pushOffsetZ = finalCamZ - desiredCamZ;
			smoothedDistance = Math.hypot(finalCamX - focusX, Math.hypot(finalCamY - focusY, finalCamZ - focusZ));
		} else {
			updateSmoothedDistance(desiredDistance, dt);
			finalCamX = focusX + nx * smoothedDistance;
			finalCamY = focusY + ny * smoothedDistance;
			finalCamZ = focusZ + nz * smoothedDistance;
		}

		recordSafeCam(finalCamX, finalCamY, finalCamZ);
		return CameraPose.lookAt(
				finalCamX, finalCamY, finalCamZ,
				focusX, focusY + lookYOffset, focusZ
		);
	}

	private static double adjustDynamicHeight(double profileDelta, double upScope, double downScope) {
		if (profileDelta < 0.0) {
			return -Math.min(downScope * 0.45, 2.8);
		}
		if (profileDelta > 2.0) {
			return Math.max(2.40, upScope * 0.80);
		}
		return profileDelta;
	}

	private CameraPose updateAndComputeRandomCut(
			double dt,
			double focusX, double focusY, double focusZ,
			AutoCinematicConfig config,
			CollisionMode collisionMode,
			CameraCollisionResolver collisionResolver
	) {
		boolean performedCut = false;
		if (!randomCutInitialized) {
			selectNextRandomCutShot(focusX, focusY, focusZ, config, collisionMode, collisionResolver, true);
			randomCutInitialized = true;
			performedCut = true;
		} else {
			shotElapsedSeconds += dt;
			if (shotElapsedSeconds >= currentCutSwitchDuration) {
				shotElapsedSeconds = 0.0;
				previousShotIndex = currentShotIndex;
				currentShotIndex++;
				selectNextRandomCutShot(focusX, focusY, focusZ, config, collisionMode, collisionResolver, false);
				performedCut = true;
			}
		}

		if (!performedCut && dt > 0.0) {
			double midTime = Math.max(0.0, shotElapsedSeconds - 0.5 * dt);
			double speed = computeInstantRailSpeed(
					midTime,
					currentCutSwitchDuration,
					config.randomCutSpeed,
					config.randomCutAcceleration
			);
			double deltaS = speed * dt;
			if (deltaS > 0.0) {
				double nextTravel = railTravelDistance + deltaS;
				double candOffX = railStartOffsetX + railDirX * nextTravel;
				double candOffY = railStartOffsetY + railDirY * nextTravel;
				double candOffZ = railStartOffsetZ + railDirZ * nextTravel;

				// Prevent push-in rail from crossing inside minimum player clearance without swerving off-line
				double candDist = Math.hypot(candOffX, Math.hypot(candOffY, candOffZ));
				double prevDist = Math.hypot(roamOffsetX, Math.hypot(roamOffsetY, roamOffsetZ));
				if (candDist < MIN_RANDOM_CUT_DISTANCE && candDist < prevDist) {
					nextTravel = clampRailTravelToSphereOutside(
							railStartOffsetX, railStartOffsetY, railStartOffsetZ,
							railDirX, railDirY, railDirZ,
							railTravelDistance, nextTravel,
							MIN_RANDOM_CUT_DISTANCE
					);
					candOffX = railStartOffsetX + railDirX * nextTravel;
					candOffY = railStartOffsetY + railDirY * nextTravel;
					candOffZ = railStartOffsetZ + railDirZ * nextTravel;
				}

				// In PASS_BEHIND mode, if the straight rail touches a solid block near the end of travel,
				// stop cleanly along the exact same straight rail line right before the block surface.
				if (collisionMode == CollisionMode.PASS_BEHIND
						&& collisionResolver != null
						&& collisionResolver.isCameraInsideBlock(focusX + candOffX, focusY + candOffY, focusZ + candOffZ)) {
					double lo = railTravelDistance;
					double hi = nextTravel;
					for (int step = 0; step < 8; step++) {
						double mid = 0.5 * (lo + hi);
						double mx = focusX + railStartOffsetX + railDirX * mid;
						double my = focusY + railStartOffsetY + railDirY * mid;
						double mz = focusZ + railStartOffsetZ + railDirZ * mid;
						if (!collisionResolver.isCameraInsideBlock(mx, my, mz)) {
							lo = mid;
						} else {
							hi = mid;
						}
					}
					nextTravel = lo;
					candOffX = railStartOffsetX + railDirX * nextTravel;
					candOffY = railStartOffsetY + railDirY * nextTravel;
					candOffZ = railStartOffsetZ + railDirZ * nextTravel;
				}

				railTravelDistance = nextTravel;
				roamOffsetX = candOffX;
				roamOffsetY = candOffY;
				roamOffsetZ = candOffZ;
			}
		}

		double desiredCamX = focusX + roamOffsetX;
		double desiredCamY = focusY + roamOffsetY;
		double desiredCamZ = focusZ + roamOffsetZ;
		double desiredDistance = Math.hypot(roamOffsetX, Math.hypot(roamOffsetY, roamOffsetZ));
		if (desiredDistance < 1.0e-4) {
			desiredDistance = MIN_RANDOM_CUT_DISTANCE;
			roamOffsetZ = desiredDistance;
			desiredCamZ = focusZ + desiredDistance;
		}

		double finalCamX = desiredCamX;
		double finalCamY = desiredCamY;
		double finalCamZ = desiredCamZ;

		if (collisionMode == CollisionMode.PULL_IN && collisionResolver != null) {
			double allowedDist = collisionResolver.resolveLineOfSightDistance(
					focusX, focusY, focusZ,
					desiredCamX, desiredCamY, desiredCamZ,
					desiredDistance
			);
			allowedDist = Math.clamp(allowedDist, MIN_CAMERA_DISTANCE, desiredDistance);
			if (performedCut || dt <= 0.0 || smoothedDistance < 0.0) {
				smoothedDistance = allowedDist;
			} else {
				updateSmoothedDistance(allowedDist, dt);
			}
			double scale = smoothedDistance / desiredDistance;
			finalCamX = focusX + roamOffsetX * scale;
			finalCamY = focusY + roamOffsetY * scale;
			finalCamZ = focusZ + roamOffsetZ * scale;

			double[] safe = resolveSafePassBehindPosition(
					focusX, focusY, focusZ,
					finalCamX, finalCamY, finalCamZ,
					!performedCut && hasPrevSafeCam, prevSafeCamX, prevSafeCamY, prevSafeCamZ,
					collisionResolver
			);
			finalCamX = safe[0];
			finalCamY = safe[1];
			finalCamZ = safe[2];
		} else if (collisionMode == CollisionMode.PASS_BEHIND && collisionResolver != null) {
			double[] safe = resolveSafePassBehindPosition(
					focusX, focusY, focusZ,
					desiredCamX, desiredCamY, desiredCamZ,
					!performedCut && hasPrevSafeCam, prevSafeCamX, prevSafeCamY, prevSafeCamZ,
					collisionResolver
			);
			finalCamX = safe[0];
			finalCamY = safe[1];
			finalCamZ = safe[2];
			smoothedDistance = Math.hypot(finalCamX - focusX, Math.hypot(finalCamY - focusY, finalCamZ - focusZ));
		} else {
			smoothedDistance = desiredDistance;
		}

		recordSafeCam(finalCamX, finalCamY, finalCamZ);

		if (activeShotParallelPan) {
			return new CameraPose(finalCamX, finalCamY, finalCamZ, lockedParallelYaw, lockedParallelPitch);
		}
		return CameraPose.lookAt(
				finalCamX, finalCamY, finalCamZ,
				focusX + roamLookOffsetX,
				focusY + roamLookOffsetY,
				focusZ + roamLookOffsetZ
		);
	}

	private static double clampRailTravelToSphereOutside(
			double startX, double startY, double startZ,
			double dirX, double dirY, double dirZ,
			double safeLo, double blockedHi,
			double minRadius
	) {
		double minSq = minRadius * minRadius;
		double lo = safeLo;
		double hi = blockedHi;
		for (int i = 0; i < 8; i++) {
			double mid = 0.5 * (lo + hi);
			double x = startX + dirX * mid;
			double y = startY + dirY * mid;
			double z = startZ + dirZ * mid;
			if (x * x + y * y + z * z >= minSq) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		return lo;
	}

	private void selectNextRandomCutShot(
			double focusX, double focusY, double focusZ,
			AutoCinematicConfig config,
			CollisionMode collisionMode,
			CameraCollisionResolver resolver,
			boolean firstShot
	) {
		double baseSwitch = Math.max(AutoCinematicConfig.MIN_DYNAMIC_SWITCH_SECONDS, config.dynamicSwitchSeconds);
		this.currentCutSwitchDuration = Math.max(2.5, baseSwitch * randomRange(0.75, 1.25));

		ScopeBounds bounds = computeScopeBounds(config);

		double refAngleRad;
		if (firstShot) {
			double behindDeg = CameraPose.wrapDegrees(initialPlayerYawDeg + 180.0f);
			refAngleRad = Math.toRadians(behindDeg);
		} else {
			refAngleRad = Math.atan2(roamOffsetZ, roamOffsetX);
		}

		boolean hasTier2 = false;
		double bestTier2X = 0.0, bestTier2Y = 0.0, bestTier2Z = 0.0, bestTier2Dist = -1.0;
		boolean hasTier3 = false;
		double bestTier3X = 0.0, bestTier3Y = 0.0, bestTier3Z = 0.0;

		double chosenOffX = 0.0;
		double chosenOffY = config.verticalOffset;
		double chosenOffZ = config.orbitRadius;
		boolean foundTier1 = false;

		for (int i = 0; i < RANDOM_CUT_CANDIDATE_SAMPLES; i++) {
			double azimuthRad = firstShot
					? randomRange(0.0, Math.PI * 2.0)
					: refAngleRad + Math.toRadians(randomRange(MIN_RANDOM_CUT_ANGLE_SEP_DEG, 360.0 - MIN_RANDOM_CUT_ANGLE_SEP_DEG));

			double horizRadius = randomRange(bounds.minHorizRadius(), bounds.maxHorizRadius());
			double yOff = randomRange(bounds.minOffsetY(), bounds.maxOffsetY());

			double candOffX = Math.cos(azimuthRad) * horizRadius;
			double candOffY = yOff;
			double candOffZ = Math.sin(azimuthRad) * horizRadius;
			double candDist = Math.hypot(candOffX, Math.hypot(candOffY, candOffZ));
			if (candDist < MIN_RANDOM_CUT_DISTANCE) {
				double boost = MIN_RANDOM_CUT_DISTANCE / Math.max(candDist, 1.0e-4);
				candOffX *= boost;
				candOffY *= boost;
				candOffZ *= boost;
				candDist = MIN_RANDOM_CUT_DISTANCE;
			}

			chosenOffX = candOffX;
			chosenOffY = candOffY;
			chosenOffZ = candOffZ;

			if (resolver == null || collisionMode == CollisionMode.OFF) {
				foundTier1 = true;
				break;
			}

			double worldX = focusX + candOffX;
			double worldY = focusY + candOffY;
			double worldZ = focusZ + candOffZ;

			boolean freeAtTarget = !resolver.isCameraInsideBlock(worldX, worldY, worldZ);
			double losDist = resolver.resolveLineOfSightDistance(
					focusX, focusY, focusZ,
					worldX, worldY, worldZ,
					candDist
			);

			// Tier 1: Free of blocks AND direct initial line-of-sight to player
			if (freeAtTarget && losDist >= candDist - 0.35) {
				foundTier1 = true;
				break;
			}

			// Tier 2: Enclosed room/cave pull-in that still directly sees the player
			if (losDist >= MIN_RANDOM_CUT_DISTANCE) {
				double pullDist = Math.min(candDist, losDist);
				double scale = pullDist / candDist;
				double px = candOffX * scale;
				double py = candOffY * scale;
				double pz = candOffZ * scale;
				if (!resolver.isCameraInsideBlock(focusX + px, focusY + py, focusZ + pz) && pullDist > bestTier2Dist) {
					hasTier2 = true;
					bestTier2Dist = pullDist;
					bestTier2X = px;
					bestTier2Y = py;
					bestTier2Z = pz;
				}
			}

			// Tier 3: Unobstructed space behind thin obstacle
			if (freeAtTarget && !hasTier3) {
				hasTier3 = true;
				bestTier3X = candOffX;
				bestTier3Y = candOffY;
				bestTier3Z = candOffZ;
			}
		}

		if (!foundTier1) {
			if (hasTier2) {
				chosenOffX = bestTier2X;
				chosenOffY = bestTier2Y;
				chosenOffZ = bestTier2Z;
			} else if (hasTier3) {
				chosenOffX = bestTier3X;
				chosenOffY = bestTier3Y;
				chosenOffZ = bestTier3Z;
			} else if (resolver != null && collisionMode != CollisionMode.OFF) {
				double[] safe = resolveSafePassBehindPosition(
						focusX, focusY, focusZ,
						focusX + chosenOffX, focusY + chosenOffY, focusZ + chosenOffZ,
						false, 0.0, 0.0, 0.0,
						resolver
				);
				chosenOffX = safe[0] - focusX;
				chosenOffY = safe[1] - focusY;
				chosenOffZ = safe[2] - focusZ;
			}
		}

		this.railStartOffsetX = chosenOffX;
		this.railStartOffsetY = chosenOffY;
		this.railStartOffsetZ = chosenOffZ;
		this.roamOffsetX = chosenOffX;
		this.roamOffsetY = chosenOffY;
		this.roamOffsetZ = chosenOffZ;
		this.railTravelDistance = 0.0;

		double expectedTravel = estimateExpectedRailTravel(
				currentCutSwitchDuration,
				config.randomCutSpeed,
				config.randomCutAcceleration
		);
		double[] selectedRail = selectCleanStraightRailDirection(
				focusX, focusY, focusZ,
				chosenOffX, chosenOffY, chosenOffZ,
				expectedTravel,
				bounds,
				config.randomCutDirection != null ? config.randomCutDirection : CutDirectionGroup.ALL,
				collisionMode,
				resolver
		);
		this.railDirX = selectedRail[0];
		this.railDirY = selectedRail[1];
		this.railDirZ = selectedRail[2];

		this.roamLookOffsetX = randomRange(-0.18, 0.18);
		this.roamLookOffsetY = randomRange(-0.12, 0.18);
		this.roamLookOffsetZ = randomRange(-0.18, 0.18);

		CutFocusMode focusMode = config.randomCutFocusMode != null
				? config.randomCutFocusMode
				: CutFocusMode.TRACK_PLAYER;
		this.activeShotParallelPan = switch (focusMode) {
			case TRACK_PLAYER -> false;
			case PARALLEL_PAN -> true;
			case MIXED -> random.nextDouble() < 0.45;
		};

		if (this.activeShotParallelPan) {
			double chosenDist = Math.hypot(chosenOffX, Math.hypot(chosenOffY, chosenOffZ));
			double leadDist = Math.min(expectedTravel * 0.40, chosenDist * 0.40);
			CameraPose lockedPose = CameraPose.lookAt(
					focusX + chosenOffX + railDirX * leadDist,
					focusY + chosenOffY + railDirY * leadDist,
					focusZ + chosenOffZ + railDirZ * leadDist,
					focusX,
					focusY + 0.05,
					focusZ
			);
			this.lockedParallelYaw = lockedPose.yaw();
			this.lockedParallelPitch = lockedPose.pitch();
		}

		// Subtle per-cut micro-FOV variation in [-4.0, +4.0] degrees
		double chosenDist = Math.hypot(chosenOffX, Math.hypot(chosenOffY, chosenOffZ));
		double distRatio = chosenDist / Math.max(1.0, config.orbitRadius);
		double fovBias = Math.clamp((distRatio - 1.0) * 2.2, -1.8, 1.8);
		double rawFovDelta = fovBias + randomRange(-2.6, 2.6);
		this.currentShotFovDelta = (float) Math.clamp(rawFovDelta, -MAX_RANDOM_CUT_FOV_DELTA, MAX_RANDOM_CUT_FOV_DELTA);

		this.hasPrevSafeCam = false;
		this.smoothedDistance = chosenDist;
	}

	private static double estimateExpectedRailTravel(double duration, float baseSpeed, float accel) {
		int samples = 8;
		double dt = duration / samples;
		double sum = 0.0;
		for (int i = 0; i < samples; i++) {
			sum += computeInstantRailSpeed((i + 0.5) * dt, duration, baseSpeed, accel) * dt;
		}
		return Math.clamp(sum, 1.2, 10.0);
	}

	private double[] selectCleanStraightRailDirection(
			double focusX, double focusY, double focusZ,
			double startOffX, double startOffY, double startOffZ,
			double expectedTravel,
			ScopeBounds bounds,
			CutDirectionGroup group,
			CollisionMode collisionMode,
			CameraCollisionResolver resolver
	) {
		// Camera-relative basis looking at player (0, 0, 0)
		double fx = -startOffX;
		double fy = -startOffY;
		double fz = -startOffZ;
		double dist3d = Math.hypot(fx, Math.hypot(fy, fz));
		double dx = dist3d > 1.0e-4 ? fx / dist3d : 0.0;
		double dy = dist3d > 1.0e-4 ? fy / dist3d : 0.0;
		double dz = dist3d > 1.0e-4 ? fz / dist3d : -1.0;

		double horizLen = Math.hypot(fx, fz);
		double rx;
		double rz;
		if (horizLen > 1.0e-4) {
			double hfx = fx / horizLen;
			double hfz = fz / horizLen;
			// Screen-right in Minecraft coordinates: forward_horiz x (0, 1, 0) = (-hfz, 0, hfx)
			rx = -hfz;
			rz = hfx;
		} else {
			rx = 1.0;
			rz = 0.0;
		}

		List<double[]> candidates = new ArrayList<>(12);
		if (group == CutDirectionGroup.ALL || group == CutDirectionGroup.SIDEWAYS) {
			candidates.add(new double[]{rx, 0.0, rz});   // Truck Right
			candidates.add(new double[]{-rx, 0.0, -rz}); // Truck Left
		}
		if (group == CutDirectionGroup.ALL || group == CutDirectionGroup.VERTICAL) {
			candidates.add(new double[]{0.0, 1.0, 0.0});  // Pedestal / Crane Up
			candidates.add(new double[]{0.0, -1.0, 0.0}); // Pedestal / Crane Down
		}
		if (group == CutDirectionGroup.ALL || group == CutDirectionGroup.DIAGONAL) {
			candidates.add(normalize3(rx, 0.70, rz));     // Diagonal Up-Right
			candidates.add(normalize3(-rx, 0.70, -rz));   // Diagonal Up-Left
			candidates.add(normalize3(rx, -0.70, rz));    // Diagonal Down-Right
			candidates.add(normalize3(-rx, -0.70, -rz));  // Diagonal Down-Left
			candidates.add(normalize3(0.65 * dx + 0.76 * rx, 0.15, 0.65 * dz + 0.76 * rz));   // Fly-by Right
			candidates.add(normalize3(0.65 * dx - 0.76 * rx, -0.15, 0.65 * dz - 0.76 * rz));  // Fly-by Left
			candidates.add(normalize3(-0.72 * dx + 0.40 * rx, 0.56, -0.72 * dz + 0.40 * rz)); // Heroic Pull-Up Reveal
			candidates.add(normalize3(-0.72 * dx - 0.40 * rx, -0.50, -0.72 * dz - 0.40 * rz));// Low Pull-Down Reveal
		}
		if (group == CutDirectionGroup.ALL || group == CutDirectionGroup.DEPTH) {
			candidates.add(new double[]{dx, dy, dz});     // Dolly Push-In
			candidates.add(new double[]{-dx, -dy, -dz});  // Dolly Pull-Out
		}

		List<double[]> fullyClear = new ArrayList<>();
		double bestClearScore = -1.0;
		List<double[]> bestPartial = new ArrayList<>();

		double minScopeY = bounds.minOffsetY() - 1.5;
		double maxScopeY = bounds.maxOffsetY() + 1.5;
		int checkSteps = 5;

		for (double[] dir : candidates) {
			int validSteps = 0;
			for (int step = 1; step <= checkSteps; step++) {
				double s = expectedTravel * ((double) step / checkSteps);
				double ox = startOffX + dir[0] * s;
				double oy = startOffY + dir[1] * s;
				double oz = startOffZ + dir[2] * s;

				double dFocus = Math.hypot(ox, Math.hypot(oy, oz));
				if (dFocus < MIN_RANDOM_CUT_DISTANCE + 0.15) {
					break;
				}
				if (oy < minScopeY || oy > maxScopeY) {
					break;
				}
				if (resolver != null
						&& collisionMode != CollisionMode.OFF
						&& resolver.isCameraInsideBlock(focusX + ox, focusY + oy, focusZ + oz)) {
					break;
				}
				validSteps = step;
			}

			if (validSteps == checkSteps) {
				fullyClear.add(dir);
			} else if (validSteps > bestClearScore) {
				bestClearScore = validSteps;
				bestPartial.clear();
				bestPartial.add(dir);
			} else if (validSteps == bestClearScore) {
				bestPartial.add(dir);
			}
		}

		if (!fullyClear.isEmpty()) {
			return fullyClear.get(random.nextInt(fullyClear.size()));
		}
		if (!bestPartial.isEmpty()) {
			return bestPartial.get(random.nextInt(bestPartial.size()));
		}
		return candidates.get(0);
	}

	private static double[] normalize3(double x, double y, double z) {
		double len = Math.hypot(x, Math.hypot(y, z));
		if (len < 1.0e-6) {
			return new double[]{1.0, 0.0, 0.0};
		}
		return new double[]{x / len, y / len, z / len};
	}

	/**
	 * Resolves a camera position that is allowed to sit in open space behind obstacles,
	 * while guaranteeing that the camera itself never enters inside a solid/occluding block.
	 */
	public static double[] resolveSafePassBehindPosition(
			double focusX, double focusY, double focusZ,
			double desiredX, double desiredY, double desiredZ,
			boolean hasPrevSafe, double prevSafeX, double prevSafeY, double prevSafeZ,
			CameraCollisionResolver resolver
	) {
		if (resolver == null || !resolver.isCameraInsideBlock(desiredX, desiredY, desiredZ)) {
			return new double[]{desiredX, desiredY, desiredZ};
		}

		double minFocusDistSq = MIN_CAMERA_DISTANCE * MIN_CAMERA_DISTANCE;
		double desiredFocusDistSq = sqrDist(desiredX, desiredY, desiredZ, focusX, focusY, focusZ);
		double enforceMinDistSq = Math.min(minFocusDistSq, desiredFocusDistSq);

		// Stage 1: Local 3D 18-direction surface escape with binary surface refinement
		for (double radius : LOCAL_PUSH_RADII) {
			boolean foundInRing = false;
			double bestX = desiredX;
			double bestY = desiredY;
			double bestZ = desiredZ;
			double bestScore = Double.POSITIVE_INFINITY;

			for (double[] dir : PUSH_OUT_DIRECTIONS) {
				double ux = dir[0];
				double uy = dir[1];
				double uz = dir[2];
				double testX = desiredX + ux * radius;
				double testY = desiredY + uy * radius;
				double testZ = desiredZ + uz * radius;

				if (sqrDist(testX, testY, testZ, focusX, focusY, focusZ) < enforceMinDistSq) {
					continue;
				}
				if (resolver.isCameraInsideBlock(testX, testY, testZ)) {
					continue;
				}

				double lo = 0.0;
				double hi = radius;
				for (int step = 0; step < 6; step++) {
					double mid = 0.5 * (lo + hi);
					double mx = desiredX + ux * mid;
					double my = desiredY + uy * mid;
					double mz = desiredZ + uz * mid;
					if (!resolver.isCameraInsideBlock(mx, my, mz)
							&& sqrDist(mx, my, mz, focusX, focusY, focusZ) >= enforceMinDistSq) {
						hi = mid;
					} else {
						lo = mid;
					}
				}

				double refinedX = desiredX + ux * hi;
				double refinedY = desiredY + uy * hi;
				double refinedZ = desiredZ + uz * hi;

				double continuityCost = hasPrevSafe
						? 0.25 * Math.sqrt(sqrDist(refinedX, refinedY, refinedZ, prevSafeX, prevSafeY, prevSafeZ))
						: 0.0;
				double score = hi + continuityCost;
				if (score < bestScore) {
					bestScore = score;
					bestX = refinedX;
					bestY = refinedY;
					bestZ = refinedZ;
					foundInRing = true;
				}
			}

			if (foundInRing) {
				return new double[]{bestX, bestY, bestZ};
			}
		}

		// Stage 2: Backward radial search from desired toward focus (with binary boundary refinement)
		double dx = desiredX - focusX;
		double dy = desiredY - focusY;
		double dz = desiredZ - focusZ;
		double totalDist = Math.hypot(dx, Math.hypot(dy, dz));
		if (totalDist > 1.0e-4) {
			double nx = dx / totalDist;
			double ny = dy / totalDist;
			double nz = dz / totalDist;
			double stepSize = 0.20;
			double minSearchDist = Math.min(MIN_CAMERA_DISTANCE, totalDist);

			for (double d = totalDist - stepSize; d >= minSearchDist - 1.0e-5; d -= stepSize) {
				double clampedD = Math.max(minSearchDist, d);
				double cx = focusX + nx * clampedD;
				double cy = focusY + ny * clampedD;
				double cz = focusZ + nz * clampedD;
				if (!resolver.isCameraInsideBlock(cx, cy, cz)) {
					double lo = clampedD;
					double hi = Math.min(totalDist, clampedD + stepSize);
					for (int i = 0; i < 8; i++) {
						double mid = 0.5 * (lo + hi);
						if (!resolver.isCameraInsideBlock(focusX + nx * mid, focusY + ny * mid, focusZ + nz * mid)) {
							lo = mid;
						} else {
							hi = mid;
						}
					}
					return new double[]{focusX + nx * lo, focusY + ny * lo, focusZ + nz * lo};
				}
				if (clampedD <= minSearchDist) {
					break;
				}
			}
		}

		// Stage 3: Emergency fallback near focus point
		if (!resolver.isCameraInsideBlock(focusX, focusY, focusZ)) {
			return new double[]{focusX, focusY, focusZ};
		}
		for (double[] dir : PUSH_OUT_DIRECTIONS) {
			double fx = focusX + dir[0] * MIN_CAMERA_DISTANCE;
			double fy = focusY + dir[1] * MIN_CAMERA_DISTANCE;
			double fz = focusZ + dir[2] * MIN_CAMERA_DISTANCE;
			if (!resolver.isCameraInsideBlock(fx, fy, fz)) {
				return new double[]{fx, fy, fz};
			}
		}

		return new double[]{focusX, focusY, focusZ};
	}

	private void updateSmoothedDistance(double allowedDistance, double dt) {
		if (smoothedDistance < 0.0 || dt <= 0.0) {
			smoothedDistance = allowedDistance;
		} else {
			double rate = allowedDistance < smoothedDistance ? COLLISION_SHRINK_RATE : COLLISION_EXPAND_RATE;
			double alpha = 1.0 - Math.exp(-rate * dt);
			smoothedDistance += (allowedDistance - smoothedDistance) * alpha;
		}
	}

	private void recordSafeCam(double x, double y, double z) {
		this.hasPrevSafeCam = true;
		this.prevSafeCamX = x;
		this.prevSafeCamY = y;
		this.prevSafeCamZ = z;
	}

	private double randomRange(double min, double max) {
		if (max <= min) {
			return min;
		}
		return min + random.nextDouble() * (max - min);
	}

	private static double sqrDist(double ax, double ay, double az, double bx, double by, double bz) {
		double dx = ax - bx;
		double dy = ay - by;
		double dz = az - bz;
		return dx * dx + dy * dy + dz * dz;
	}

	public double getOrbitAngleDeg() {
		return orbitAngleDeg;
	}

	public double getSmoothedDistance() {
		return smoothedDistance;
	}

	public int getCurrentShotIndex() {
		return currentShotIndex;
	}

	public float getCurrentShotFovDelta() {
		return currentShotFovDelta;
	}

	public double getCurrentCutSwitchDuration() {
		return currentCutSwitchDuration;
	}

	public double[] getRailStartOffset() {
		return new double[]{railStartOffsetX, railStartOffsetY, railStartOffsetZ};
	}

	public double[] getRailDirection() {
		return new double[]{railDirX, railDirY, railDirZ};
	}

	public double getRailTravelDistance() {
		return railTravelDistance;
	}

	public boolean isActiveShotParallelPan() {
		return activeShotParallelPan;
	}

	public static double smoothstep(double t) {
		double x = Math.clamp(t, 0.0, 1.0);
		return x * x * (3.0 - 2.0 * x);
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}
}
