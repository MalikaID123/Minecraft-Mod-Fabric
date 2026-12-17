package com.autocinematic.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AutoCinematicConfigTest {

	@Test
	void defaultsMatchExpectedValues() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		assertTrue(config.enabled);
		assertEquals(30, config.afkDelaySeconds);
		assertEquals(CameraMode.WAVE_ORBIT, config.cameraMode);
		assertEquals(OrbitDirection.CLOCKWISE, config.orbitDirection);
		assertEquals(CollisionMode.PASS_BEHIND, config.collisionMode);
		assertEquals(CollisionMode.PASS_BEHIND, config.effectiveCollisionMode());
		assertEquals(CutDirectionGroup.ALL, config.randomCutDirection);
		assertEquals(CutFocusMode.TRACK_PLAYER, config.randomCutFocusMode);
		assertEquals(3.0f, config.upperScopeBlocks, 1.0e-4f);
		assertEquals(3.0f, config.lowerScopeBlocks, 1.0e-4f);
		assertEquals(1.0f, config.randomCutSpeed, 1.0e-4f);
		assertEquals(0.0f, config.randomCutAcceleration, 1.0e-4f);
		assertTrue(config.smartCollision);
		assertTrue(config.letterboxEnabled);
		assertTrue(config.autoHideHud);
		assertTrue(config.exitOnDamage);
		assertTrue(config.pauseTimerWhenScreenOpen);
	}

	@Test
	void clampSanitizesOutOfRangeAndInvalidValues() {
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.afkDelaySeconds = -50;
		config.cameraMode = null;
		config.orbitDirection = null;
		config.collisionMode = null;
		config.randomCutDirection = null;
		config.randomCutFocusMode = null;
		config.orbitSpeed = Float.NaN;
		config.orbitRadius = 999.0f;
		config.verticalOffset = -20.0f;
		config.upperScopeBlocks = 50.0f;
		config.lowerScopeBlocks = -3.0f;
		config.randomCutSpeed = 99.0f;
		config.randomCutAcceleration = -50.0f;
		config.transitionDurationSeconds = 0.0f;
		config.dynamicSwitchSeconds = 500;
		config.letterboxHeightPercent = 80;
		config.cinematicFovOffset = 15.0f;

		config.clamp();

		assertEquals(AutoCinematicConfig.MIN_AFK_DELAY_SECONDS, config.afkDelaySeconds);
		assertEquals(CameraMode.WAVE_ORBIT, config.cameraMode);
		assertEquals(OrbitDirection.CLOCKWISE, config.orbitDirection);
		assertEquals(CollisionMode.PASS_BEHIND, config.collisionMode);
		assertEquals(CutDirectionGroup.ALL, config.randomCutDirection);
		assertEquals(CutFocusMode.TRACK_PLAYER, config.randomCutFocusMode);
		assertEquals(14.0f, config.orbitSpeed);
		assertEquals(AutoCinematicConfig.MAX_ORBIT_RADIUS, config.orbitRadius);
		assertEquals(-6.0f, config.verticalOffset);
		assertEquals(AutoCinematicConfig.MAX_SCOPE_VERTICAL_EXTENT, config.upperScopeBlocks);
		assertEquals(AutoCinematicConfig.MIN_SCOPE_VERTICAL_EXTENT, config.lowerScopeBlocks);
		assertEquals(AutoCinematicConfig.MAX_RANDOM_CUT_SPEED, config.randomCutSpeed);
		assertEquals(AutoCinematicConfig.MIN_RANDOM_CUT_ACCEL, config.randomCutAcceleration);
		assertEquals(AutoCinematicConfig.MIN_TRANSITION_SECONDS, config.transitionDurationSeconds);
		assertEquals(AutoCinematicConfig.MAX_DYNAMIC_SWITCH_SECONDS, config.dynamicSwitchSeconds);
		assertEquals(AutoCinematicConfig.MAX_LETTERBOX_PERCENT, config.letterboxHeightPercent);
		assertEquals(AutoCinematicConfig.MAX_FOV_OFFSET, config.cinematicFovOffset);
	}

	@Test
	void saveAndLoadRoundTrip(@TempDir Path tempDir) {
		Path file = tempDir.resolve("autocinematic.json");
		AutoCinematicConfig config = new AutoCinematicConfig();
		config.afkDelaySeconds = 90;
		config.cameraMode = CameraMode.RANDOM_CUT;
		config.orbitDirection = OrbitDirection.COUNTER_CLOCKWISE;
		config.collisionMode = CollisionMode.PULL_IN;
		config.randomCutDirection = CutDirectionGroup.DIAGONAL;
		config.randomCutFocusMode = CutFocusMode.PARALLEL_PAN;
		config.verticalOffset = -2.5f;
		config.upperScopeBlocks = 4.5f;
		config.lowerScopeBlocks = 5.5f;
		config.randomCutSpeed = 2.2f;
		config.randomCutAcceleration = -0.7f;
		config.orbitRadius = 7.5f;
		config.letterboxEnabled = false;
		config.cinematicFovOffset = -15.0f;

		config.save(file);
		assertTrue(Files.exists(file));

		AutoCinematicConfig reloaded = AutoCinematicConfig.load(file);
		assertEquals(90, reloaded.afkDelaySeconds);
		assertEquals(CameraMode.RANDOM_CUT, reloaded.cameraMode);
		assertEquals(OrbitDirection.COUNTER_CLOCKWISE, reloaded.orbitDirection);
		assertEquals(CollisionMode.PULL_IN, reloaded.collisionMode);
		assertEquals(CutDirectionGroup.DIAGONAL, reloaded.randomCutDirection);
		assertEquals(CutFocusMode.PARALLEL_PAN, reloaded.randomCutFocusMode);
		assertEquals(-2.5f, reloaded.verticalOffset, 0.001f);
		assertEquals(4.5f, reloaded.upperScopeBlocks, 0.001f);
		assertEquals(5.5f, reloaded.lowerScopeBlocks, 0.001f);
		assertEquals(2.2f, reloaded.randomCutSpeed, 0.001f);
		assertEquals(-0.7f, reloaded.randomCutAcceleration, 0.001f);
		assertTrue(reloaded.smartCollision);
		assertEquals(7.5f, reloaded.orbitRadius, 0.001f);
		assertFalse(reloaded.letterboxEnabled);
		assertEquals(-15.0f, reloaded.cinematicFovOffset, 0.001f);
	}

	@Test
	void loadMigratesLegacySmartCollisionJsonCleanly(@TempDir Path tempDir) throws Exception {
		Path disabledFile = tempDir.resolve("legacy_off.json");
		Files.writeString(disabledFile, "{\"smartCollision\": false, \"afkDelaySeconds\": 25}", StandardCharsets.UTF_8);

		AutoCinematicConfig loadedOff = AutoCinematicConfig.load(disabledFile);
		assertEquals(CollisionMode.OFF, loadedOff.collisionMode);
		assertEquals(CollisionMode.OFF, loadedOff.effectiveCollisionMode());
		assertFalse(loadedOff.smartCollision);
		assertEquals(25, loadedOff.afkDelaySeconds);

		Path enabledFile = tempDir.resolve("legacy_on.json");
		Files.writeString(enabledFile, "{\"smartCollision\": true}", StandardCharsets.UTF_8);

		AutoCinematicConfig loadedOn = AutoCinematicConfig.load(enabledFile);
		assertEquals(CollisionMode.PASS_BEHIND, loadedOn.collisionMode);
		assertTrue(loadedOn.smartCollision);
	}

	@Test
	void loadRecoversSafelyFromCorruptJson(@TempDir Path tempDir) throws Exception {
		Path file = tempDir.resolve("corrupt.json");
		Files.writeString(file, "{not valid json", StandardCharsets.UTF_8);

		AutoCinematicConfig loaded = AutoCinematicConfig.load(file);
		assertEquals(30, loaded.afkDelaySeconds);
		assertEquals(CameraMode.WAVE_ORBIT, loaded.cameraMode);
	}

	@Test
	void formatDurationFormatsSecondsAndMinutesCleanly() {
		assertEquals("5s", AutoCinematicConfig.formatDuration(5));
		assertEquals("30s", AutoCinematicConfig.formatDuration(30));
		assertEquals("1m", AutoCinematicConfig.formatDuration(60));
		assertEquals("1m 30s", AutoCinematicConfig.formatDuration(90));
		assertEquals("10m", AutoCinematicConfig.formatDuration(600));
	}

	@Test
	void enumsParseCaseInsensitivelyWithAliases() {
		assertEquals(CameraMode.CLASSIC_ORBIT, CameraMode.fromId("classic"));
		assertEquals(CameraMode.WAVE_ORBIT, CameraMode.fromId("WAVE"));
		assertEquals(CameraMode.AERIAL_SHOWCASE, CameraMode.fromId("aerial"));
		assertEquals(CameraMode.DYNAMIC_SHOWCASE, CameraMode.fromId("dynamic_showcase"));
		assertEquals(CameraMode.RANDOM_CUT, CameraMode.fromId("random"));
		assertEquals(CameraMode.RANDOM_CUT, CameraMode.fromId("freestyle"));
		assertNull(CameraMode.fromId("unknown_mode"));

		assertEquals(CollisionMode.PASS_BEHIND, CollisionMode.fromId("pass_behind"));
		assertEquals(CollisionMode.PULL_IN, CollisionMode.fromId("PULL_IN"));
		assertEquals(CollisionMode.OFF, CollisionMode.fromId("off"));
		assertNull(CollisionMode.fromId("invalid_collision"));

		assertEquals(CutDirectionGroup.SIDEWAYS, CutDirectionGroup.fromId("sideways"));
		assertEquals(CutDirectionGroup.VERTICAL, CutDirectionGroup.fromId("crane"));
		assertEquals(CutDirectionGroup.DIAGONAL, CutDirectionGroup.fromId("serong"));
		assertEquals(CutDirectionGroup.DEPTH, CutDirectionGroup.fromId("dolly"));
		assertNull(CutDirectionGroup.fromId("bad_dir"));

		assertEquals(CutFocusMode.TRACK_PLAYER, CutFocusMode.fromId("track"));
		assertEquals(CutFocusMode.PARALLEL_PAN, CutFocusMode.fromId("parallel"));
		assertEquals(CutFocusMode.MIXED, CutFocusMode.fromId("mixed"));
		assertNull(CutFocusMode.fromId("bad_focus"));
	}
}
