package com.autocinematic.camera;

import com.autocinematic.config.AutoCinematicConfig;
import com.autocinematic.config.CameraMode;
import com.autocinematic.config.CollisionMode;
import com.autocinematic.config.CutDirectionGroup;
import com.autocinematic.config.CutFocusMode;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class CameraTrajectoryCalculatorTest {

	@Test
	void resetPlacesCameraDirectlyBehindPlayerLookingSameYaw() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.CLASSIC_ORBIT;
		config.orbitRadius = 5.0f;
		config.verticalOffset = 0.0f;
		config.smartCollision = false;

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator(new SplittableRandom(1234L));
		calc.reset(90.0f, config);

		CameraPose pose = calc.updateAndCompute(0.0, 10.0, 64.0, 20.0, config, (CameraCollisionResolver) null);
		assertEquals(15.0, pose.x(), 1.0e-3);
		assertEquals(64.0, pose.y(), 1.0e-3);
		assertEquals(20.0, pose.z(), 1.0e-3);
		assertEquals(90.0f, pose.yaw(), 0.1f);
		assertEquals(0.0f, pose.pitch(), 0.1f);
	}

	@Test
	void allCameraModesProduceFinitePosesPointingTowardPlayerRegion() {
		for (CameraMode mode : CameraMode.values()) {
			AutoCinematicConfig config = new AutoCinematicConfig();
			config.cameraMode = mode;
			config.dynamicSwitchSeconds = 5;
			config.smartCollision = false;

			CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator(new SplittableRandom(77L));
			calc.reset(0.0f, config);

			for (int step = 0; step < 150; step++) {
				CameraPose pose = calc.updateAndCompute(0.1, 0.0, 70.0, 0.0, config, (CameraCollisionResolver) null);
				assertTrue(Double.isFinite(pose.x()), "x finite for " + mode);
				assertTrue(Double.isFinite(pose.y()), "y finite for " + mode);
				assertTrue(Double.isFinite(pose.z()), "z finite for " + mode);
				assertTrue(Float.isFinite(pose.yaw()), "yaw finite for " + mode);
				assertTrue(Float.isFinite(pose.pitch()), "pitch finite for " + mode);
				assertTrue(pose.pitch() >= -89.0f && pose.pitch() <= 89.0f, "pitch clamped for " + mode);
			}
		}
	}

	@Test
	void dynamicShowcaseCyclesThroughShotsOverTime() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.DYNAMIC_SHOWCASE;
		config.dynamicSwitchSeconds = 5;
		config.smartCollision = false;

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator();
		calc.reset(0.0f, config);
		assertEquals(0, calc.getCurrentShotIndex());

		for (int i = 0; i < 60; i++) {
			calc.updateAndCompute(0.1, 0.0, 64.0, 0.0, config, (CameraCollisionResolver) null);
		}
		assertEquals(1, calc.getCurrentShotIndex());
	}

	@Test
	void pullInCollisionShrinksFasterThanItExpands() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.CLASSIC_ORBIT;
		config.orbitRadius = 6.0f;
		config.verticalOffset = 0.0f;
		config.collisionMode = CollisionMode.PULL_IN;
		config.smartCollision = true;

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator();
		calc.reset(0.0f, config);

		calc.updateAndCompute(0.05, 0.0, 64.0, 0.0, config, (fx, fy, fz, dx, dy, dz, dist) -> 2.0);
		double afterShrink = calc.getSmoothedDistance();
		double shrinkDelta = 6.0 - afterShrink;

		calc.updateAndCompute(0.05, 0.0, 64.0, 0.0, config, (fx, fy, fz, dx, dy, dz, dist) -> dist);
		double afterExpand = calc.getSmoothedDistance();
		double expandDelta = afterExpand - afterShrink;

		assertTrue(afterShrink < 4.5, "Should pull camera inward rapidly on collision");
		assertTrue(shrinkDelta > expandDelta, "Shrink speed should exceed recovery speed to avoid clipping");
	}

	@Test
	void passBehindAllowsCameraBehindObstacleWhenTargetSpaceIsFree() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.CLASSIC_ORBIT;
		config.orbitRadius = 5.0f;
		config.verticalOffset = 0.0f;
		config.collisionMode = CollisionMode.PASS_BEHIND;
		config.smartCollision = true;

		CameraCollisionResolver wallBetweenPlayerAndCam = new CameraCollisionResolver() {
			@Override
			public double resolveLineOfSightDistance(
					double fx, double fy, double fz,
					double dx, double dy, double dz,
					double dist
			) {
				return 1.7;
			}

			@Override
			public boolean isCameraInsideBlock(double camX, double camY, double camZ) {
				return camZ >= 1.8 && camZ <= 2.8;
			}
		};

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator();
		calc.reset(180.0f, config);

		CameraPose pose = calc.updateAndCompute(0.05, 0.0, 64.0, 0.0, config, wallBetweenPlayerAndCam);
		assertEquals(5.0, pose.z(), 0.05, "Camera should remain smoothly behind the intervening wall");
		assertFalse(wallBetweenPlayerAndCam.isCameraInsideBlock(pose.x(), pose.y(), pose.z()));
	}

	@Test
	void passBehindNeverAllowsCameraInsideThinOrThickSolidBlocks() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.CLASSIC_ORBIT;
		config.orbitRadius = 5.0f;
		config.orbitSpeed = 30.0f;
		config.verticalOffset = 0.0f;
		config.collisionMode = CollisionMode.PASS_BEHIND;
		config.smartCollision = true;

		CameraCollisionResolver complexWorld = new CameraCollisionResolver() {
			@Override
			public double resolveLineOfSightDistance(
					double fx, double fy, double fz,
					double dx, double dy, double dz,
					double dist
			) {
				return dist;
			}

			@Override
			public boolean isCameraInsideBlock(double camX, double camY, double camZ) {
				boolean inTreeOnRing = Math.abs(camX) <= 0.6 && camZ >= 4.4 && camZ <= 5.4;
				boolean inInteriorPillar = Math.abs(camX) <= 0.5 && camZ >= -1.8 && camZ <= -1.2;
				boolean inThickCaveWall = camZ <= -3.4;
				return inTreeOnRing || inInteriorPillar || inThickCaveWall;
			}
		};

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator();
		calc.reset(180.0f, config);

		for (int step = 0; step < 240; step++) {
			CameraPose pose = calc.updateAndCompute(0.05, 0.0, 64.0, 0.0, config, complexWorld);
			assertFalse(
					complexWorld.isCameraInsideBlock(pose.x(), pose.y(), pose.z()),
					"Camera must never sit inside a block at step " + step + " -> " + pose
			);
		}

		double[] caveResolved = CameraTrajectoryCalculator.resolveSafePassBehindPosition(
				0.0, 64.0, 0.0,
				0.0, 64.0, -5.0,
				false, 0.0, 0.0, 0.0,
				complexWorld
		);
		assertFalse(complexWorld.isCameraInsideBlock(caveResolved[0], caveResolved[1], caveResolved[2]));
		assertTrue(caveResolved[2] > -3.4 && caveResolved[2] < -1.8,
				"Should find valid air pocket in front of cave wall yet behind closer pillar: z=" + caveResolved[2]);
	}

	@Test
	void randomCutMovesStrictlyInSingleStraightDirectionPerShot() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.RANDOM_CUT;
		config.orbitRadius = 6.0f;
		config.randomCutSpeed = 1.2f;
		config.randomCutAcceleration = 0.0f;
		config.dynamicSwitchSeconds = 15;
		config.smartCollision = false;

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator(new SplittableRandom(303L));
		calc.reset(0.0f, config);

		CameraPose prev = calc.updateAndCompute(0.0, 0.0, 64.0, 0.0, config, (CameraCollisionResolver) null);
		double[] railDir = calc.getRailDirection();

		for (int step = 0; step < 50; step++) {
			CameraPose curr = calc.updateAndCompute(0.05, 0.0, 64.0, 0.0, config, (CameraCollisionResolver) null);
			assertEquals(0, calc.getCurrentShotIndex(), "Still inside first shot");

			double dx = curr.x() - prev.x();
			double dy = curr.y() - prev.y();
			double dz = curr.z() - prev.z();
			double stepLen = Math.hypot(dx, Math.hypot(dy, dz));
			assertEquals(0.06, stepLen, 1.0e-4, "Constant speed 1.2 b/s * 0.05s = 0.06 blocks per frame");

			double cosSim = (dx * railDir[0] + dy * railDir[1] + dz * railDir[2]) / stepLen;
			assertEquals(1.0, cosSim, 1.0e-5, "Movement must stay 100% collinear along single rail direction");
			prev = curr;
		}
	}

	@Test
	void randomCutPositiveAndNegativeAccelerationCurvesBehaveSmoothly() {
		// Positive acceleration increases speed monotonically
		double posEarly = CameraTrajectoryCalculator.computeInstantRailSpeed(0.2, 10.0, 1.0f, 0.8f);
		double posMid = CameraTrajectoryCalculator.computeInstantRailSpeed(2.0, 10.0, 1.0f, 0.8f);
		double posLate = CameraTrajectoryCalculator.computeInstantRailSpeed(5.0, 10.0, 1.0f, 0.8f);
		assertTrue(posEarly < posMid && posMid < posLate, "Positive acceleration must speed up over time");

		// Negative acceleration (speed-ramp ease-out) starts faster and decelerates smoothly without going negative
		double negStart = CameraTrajectoryCalculator.computeInstantRailSpeed(0.1, 10.0, 1.0f, -0.8f);
		double negMid = CameraTrajectoryCalculator.computeInstantRailSpeed(2.5, 10.0, 1.0f, -0.8f);
		double negLate = CameraTrajectoryCalculator.computeInstantRailSpeed(9.5, 10.0, 1.0f, -0.8f);
		assertTrue(negStart > negMid && negMid >= negLate, "Negative acceleration must decelerate smoothly");
		assertTrue(negLate >= 0.0, "Negative acceleration must never reverse direction");
	}

	@Test
	void randomCutFocusModesSupportBothParallelPanAndPlayerTracking() {
		// 1. PARALLEL_PAN locks yaw & pitch constant along sideways rail
		AutoCinematicConfig parallelCfg = new AutoCinematicConfig();
		parallelCfg.cameraMode = CameraMode.RANDOM_CUT;
		parallelCfg.randomCutDirection = CutDirectionGroup.SIDEWAYS;
		parallelCfg.randomCutFocusMode = CutFocusMode.PARALLEL_PAN;
		parallelCfg.randomCutSpeed = 1.5f;
		parallelCfg.dynamicSwitchSeconds = 12;
		parallelCfg.smartCollision = false;

		CameraTrajectoryCalculator parallelCalc = new CameraTrajectoryCalculator(new SplittableRandom(11L));
		parallelCalc.reset(0.0f, parallelCfg);
		CameraPose p0 = parallelCalc.updateAndCompute(0.0, 0.0, 64.0, 0.0, parallelCfg, (CameraCollisionResolver) null);
		CameraPose p1 = parallelCalc.updateAndCompute(0.1, 0.0, 64.0, 0.0, parallelCfg, (CameraCollisionResolver) null);
		CameraPose p2 = parallelCalc.updateAndCompute(0.1, 0.0, 64.0, 0.0, parallelCfg, (CameraCollisionResolver) null);

		assertTrue(parallelCalc.isActiveShotParallelPan());
		assertEquals(p0.yaw(), p1.yaw(), 1.0e-5f, "Parallel pan must lock camera yaw");
		assertEquals(p0.pitch(), p1.pitch(), 1.0e-5f, "Parallel pan must lock camera pitch");
		assertEquals(p1.yaw(), p2.yaw(), 1.0e-5f);
		assertEquals(0.0, p2.y() - p0.y(), 1.0e-5, "Sideways group must move purely horizontally");

		// 2. TRACK_PLAYER rotates yaw smoothly to keep player framed while sliding sideways
		AutoCinematicConfig trackCfg = parallelCfg.copy();
		trackCfg.randomCutFocusMode = CutFocusMode.TRACK_PLAYER;
		CameraTrajectoryCalculator trackCalc = new CameraTrajectoryCalculator(new SplittableRandom(11L));
		trackCalc.reset(0.0f, trackCfg);
		CameraPose t0 = trackCalc.updateAndCompute(0.0, 0.0, 64.0, 0.0, trackCfg, (CameraCollisionResolver) null);
		CameraPose t1 = trackCalc.updateAndCompute(0.1, 0.0, 64.0, 0.0, trackCfg, (CameraCollisionResolver) null);
		assertFalse(trackCalc.isActiveShotParallelPan());
		assertTrue(Math.abs(CameraPose.wrapDegrees(t1.yaw() - t0.yaw())) > 0.2f,
				"Track Player mode should rotate camera yaw as it slides sideways");
	}

	@Test
	void expandedLowerScopeAllowsCameraWellBelowPlayerFeetInOpenSpace() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.RANDOM_CUT;
		config.orbitRadius = 5.0f;
		config.verticalOffset = -2.0f;
		config.lowerScopeBlocks = 5.5f;
		config.upperScopeBlocks = 1.0f;
		config.dynamicSwitchSeconds = 5;
		config.smartCollision = false;

		CameraTrajectoryCalculator.ScopeBounds bounds = CameraTrajectoryCalculator.computeScopeBounds(config);
		assertEquals(-7.5, bounds.minOffsetY(), 1.0e-4);

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator(new SplittableRandom(555L));
		calc.reset(0.0f, config);

		double focusY = 70.0; // Player feet ~ 68.74
		double minObservedY = Double.POSITIVE_INFINITY;
		for (int i = 0; i < 12; i++) {
			CameraPose pose = calc.updateAndCompute(0.05, 0.0, focusY, 0.0, config, (CameraCollisionResolver) null);
			minObservedY = Math.min(minObservedY, pose.y());
			calc.forceNextRandomCut();
		}
		assertTrue(minObservedY < focusY - 3.5,
				"Expanded lower scope should place camera deep below player feet in open space, minObservedY=" + minObservedY);
	}

	@Test
	void randomCutJumpsInstantlyWithAngleSeparationMicroFovAndOrganicInterval() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.RANDOM_CUT;
		config.orbitRadius = 5.0f;
		config.randomCutSpeed = 1.0f;
		config.dynamicSwitchSeconds = 8;
		config.smartCollision = false;

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator(new SplittableRandom(2026L));
		calc.reset(0.0f, config);

		CameraPose prevPose = calc.updateAndCompute(0.0, 0.0, 64.0, 0.0, config, (CameraCollisionResolver) null);
		double firstDuration = calc.getCurrentCutSwitchDuration();
		assertTrue(firstDuration >= 6.0 && firstDuration <= 10.0,
				"Cut duration should vary within +-25% of 8s, got " + firstDuration);

		float firstFovDelta = calc.getCurrentShotFovDelta();
		assertTrue(firstFovDelta >= -4.0f && firstFovDelta <= 4.0f,
				"Micro-FOV delta must stay within [-4, +4], got " + firstFovDelta);

		boolean sawCut = false;
		for (int step = 0; step < 250; step++) {
			int beforeShot = calc.getCurrentShotIndex();
			CameraPose nextPose = calc.updateAndCompute(0.05, 0.0, 64.0, 0.0, config, (CameraCollisionResolver) null);
			int afterShot = calc.getCurrentShotIndex();

			double frameJumpDist = Math.hypot(
					nextPose.x() - prevPose.x(),
					Math.hypot(nextPose.y() - prevPose.y(), nextPose.z() - prevPose.z())
			);

			if (afterShot > beforeShot) {
				sawCut = true;
				double prevAzDeg = Math.toDegrees(Math.atan2(prevPose.z(), prevPose.x()));
				double nextAzDeg = Math.toDegrees(Math.atan2(nextPose.z(), nextPose.x()));
				double angleDiff = Math.abs(CameraPose.wrapDegrees((float) (nextAzDeg - prevAzDeg)));
				assertTrue(frameJumpDist > 1.5,
						"Instant cut should teleport immediately in 1 frame without blending, jumped " + frameJumpDist);
				assertTrue(angleDiff >= 45.0,
						"Instant cut should pick a noticeably distinct angle around player, diff=" + angleDiff);
				break;
			}
			prevPose = nextPose;
		}
		assertTrue(sawCut, "Should trigger an instant cut within expected interval");

		config.cameraMode = CameraMode.CLASSIC_ORBIT;
		calc.updateAndCompute(0.05, 0.0, 64.0, 0.0, config, (CameraCollisionResolver) null);
		assertEquals(0.0f, calc.getCurrentShotFovDelta(), 1.0e-5f);
	}

	@Test
	void randomCutPrioritizesLineOfSightToPlayerOnInitialCutSpawn() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.cameraMode = CameraMode.RANDOM_CUT;
		config.orbitRadius = 5.0f;
		config.dynamicSwitchSeconds = 5;
		config.collisionMode = CollisionMode.PASS_BEHIND;
		config.smartCollision = true;

		CameraCollisionResolver halfBlockedWorld = new CameraCollisionResolver() {
			@Override
			public double resolveLineOfSightDistance(
					double fx, double fy, double fz,
					double dx, double dy, double dz,
					double dist
			) {
				return dz < 0.5 ? 0.8 : dist;
			}

			@Override
			public boolean isCameraInsideBlock(double camX, double camY, double camZ) {
				return camZ >= -1.5 && camZ <= -0.8;
			}
		};

		CameraTrajectoryCalculator calc = new CameraTrajectoryCalculator(new SplittableRandom(99L));
		calc.reset(0.0f, config);

		CameraPose initialCutPose = calc.updateAndCompute(0.0, 0.0, 64.0, 0.0, config, halfBlockedWorld);
		assertTrue(initialCutPose.z() >= 0.5,
				"Initial cut spawn must prioritize clear line-of-sight to player (+Z), got z=" + initialCutPose.z());
		assertFalse(halfBlockedWorld.isCameraInsideBlock(initialCutPose.x(), initialCutPose.y(), initialCutPose.z()));
	}

	@Test
	void lerpAngleUsesShortestArcAcrossWrapBoundary() {
		float mid = CameraPose.lerpAngle(170.0f, -170.0f, 0.5f);
		assertEquals(180.0f, Math.abs(CameraPose.wrapDegrees(mid)), 0.01f);

		float quarter = CameraPose.lerpAngle(-175.0f, 175.0f, 0.5f);
		assertEquals(180.0f, Math.abs(CameraPose.wrapDegrees(quarter)), 0.01f);
	}
}
