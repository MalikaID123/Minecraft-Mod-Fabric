package com.autocinematic.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Persistent client-side configuration for Auto Cinematic Camera.
 * Stored as JSON at {@code config/autocinematic.json}.
 */
public class AutoCinematicConfig {
	public static final String MOD_ID = "autocinematic";
	private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public static final int MIN_AFK_DELAY_SECONDS = 5;
	public static final int MAX_AFK_DELAY_SECONDS = 600;
	public static final float MIN_ORBIT_SPEED = 2.0f;
	public static final float MAX_ORBIT_SPEED = 60.0f;
	public static final float MIN_ORBIT_RADIUS = 2.0f;
	public static final float MAX_ORBIT_RADIUS = 15.0f;
	public static final float MIN_VERTICAL_OFFSET = -6.0f;
	public static final float MAX_VERTICAL_OFFSET = 6.0f;
	public static final float MIN_SCOPE_VERTICAL_EXTENT = 0.5f;
	public static final float MAX_SCOPE_VERTICAL_EXTENT = 8.0f;
	public static final float MIN_RANDOM_CUT_SPEED = 0.0f;
	public static final float MAX_RANDOM_CUT_SPEED = 5.0f;
	public static final float MIN_RANDOM_CUT_ACCEL = -2.5f;
	public static final float MAX_RANDOM_CUT_ACCEL = 2.5f;
	public static final float MIN_TRANSITION_SECONDS = 0.2f;
	public static final float MAX_TRANSITION_SECONDS = 5.0f;
	public static final int MIN_DYNAMIC_SWITCH_SECONDS = 5;
	public static final int MAX_DYNAMIC_SWITCH_SECONDS = 60;
	public static final int MIN_LETTERBOX_PERCENT = 5;
	public static final int MAX_LETTERBOX_PERCENT = 20;
	public static final float MIN_FOV_OFFSET = -25.0f;
	public static final float MAX_FOV_OFFSET = 0.0f;

	// General
	public boolean enabled = true;
	public int afkDelaySeconds = 30;

	// Camera behavior
	public CameraMode cameraMode = CameraMode.WAVE_ORBIT;
	public OrbitDirection orbitDirection = OrbitDirection.CLOCKWISE;
	public float orbitSpeed = 14.0f;
	public float orbitRadius = 4.5f;
	public float verticalOffset = 1.2f;
	public float upperScopeBlocks = 3.0f;
	public float lowerScopeBlocks = 3.0f;
	public CutDirectionGroup randomCutDirection = CutDirectionGroup.ALL;
	public CutFocusMode randomCutFocusMode = CutFocusMode.TRACK_PLAYER;
	public float randomCutSpeed = 1.0f;
	public float randomCutAcceleration = 0.0f;
	public float transitionDurationSeconds = 1.5f;
	public int dynamicSwitchSeconds = 12;
	public CollisionMode collisionMode = CollisionMode.PASS_BEHIND;
	public boolean smartCollision = true;

	// Visual effects
	public boolean letterboxEnabled = true;
	public int letterboxHeightPercent = 11;
	public boolean autoHideHud = true;
	public float cinematicFovOffset = -10.0f;
	public boolean showSubtleHint = true;

	// Safety & ergonomics
	public boolean exitOnDamage = true;
	public boolean pauseTimerWhenScreenOpen = true;

	public AutoCinematicConfig() {
	}

	/**
	 * Resolves the active collision mode while honoring both {@link #collisionMode}
	 * and legacy {@link #smartCollision} mutations.
	 */
	public CollisionMode effectiveCollisionMode() {
		if (!smartCollision || collisionMode == CollisionMode.OFF) {
			return CollisionMode.OFF;
		}
		return collisionMode != null ? collisionMode : CollisionMode.PASS_BEHIND;
	}

	/**
	 * Clamps all numeric values to valid ranges and replaces null enums with defaults.
	 */
	public void clamp() {
		afkDelaySeconds = Math.clamp(afkDelaySeconds, MIN_AFK_DELAY_SECONDS, MAX_AFK_DELAY_SECONDS);
		if (cameraMode == null) {
			cameraMode = CameraMode.WAVE_ORBIT;
		}
		if (orbitDirection == null) {
			orbitDirection = OrbitDirection.CLOCKWISE;
		}
		if (collisionMode == null) {
			collisionMode = smartCollision ? CollisionMode.PASS_BEHIND : CollisionMode.OFF;
		}
		smartCollision = collisionMode != CollisionMode.OFF;
		if (randomCutDirection == null) {
			randomCutDirection = CutDirectionGroup.ALL;
		}
		if (randomCutFocusMode == null) {
			randomCutFocusMode = CutFocusMode.TRACK_PLAYER;
		}
		orbitSpeed = clampFinite(orbitSpeed, MIN_ORBIT_SPEED, MAX_ORBIT_SPEED, 14.0f);
		orbitRadius = clampFinite(orbitRadius, MIN_ORBIT_RADIUS, MAX_ORBIT_RADIUS, 4.5f);
		verticalOffset = clampFinite(verticalOffset, MIN_VERTICAL_OFFSET, MAX_VERTICAL_OFFSET, 1.2f);
		upperScopeBlocks = clampFinite(upperScopeBlocks, MIN_SCOPE_VERTICAL_EXTENT, MAX_SCOPE_VERTICAL_EXTENT, 3.0f);
		lowerScopeBlocks = clampFinite(lowerScopeBlocks, MIN_SCOPE_VERTICAL_EXTENT, MAX_SCOPE_VERTICAL_EXTENT, 3.0f);
		randomCutSpeed = clampFinite(randomCutSpeed, MIN_RANDOM_CUT_SPEED, MAX_RANDOM_CUT_SPEED, 1.0f);
		randomCutAcceleration = clampFinite(randomCutAcceleration, MIN_RANDOM_CUT_ACCEL, MAX_RANDOM_CUT_ACCEL, 0.0f);
		transitionDurationSeconds = clampFinite(transitionDurationSeconds, MIN_TRANSITION_SECONDS, MAX_TRANSITION_SECONDS, 1.5f);
		dynamicSwitchSeconds = Math.clamp(dynamicSwitchSeconds, MIN_DYNAMIC_SWITCH_SECONDS, MAX_DYNAMIC_SWITCH_SECONDS);
		letterboxHeightPercent = Math.clamp(letterboxHeightPercent, MIN_LETTERBOX_PERCENT, MAX_LETTERBOX_PERCENT);
		cinematicFovOffset = clampFinite(cinematicFovOffset, MIN_FOV_OFFSET, MAX_FOV_OFFSET, -10.0f);
	}

	private static float clampFinite(float value, float min, float max, float fallback) {
		if (!Float.isFinite(value)) {
			return fallback;
		}
		return Math.clamp(value, min, max);
	}

	public AutoCinematicConfig copy() {
		AutoCinematicConfig copy = new AutoCinematicConfig();
		copy.copyFrom(this);
		return copy;
	}

	public void copyFrom(AutoCinematicConfig other) {
		this.enabled = other.enabled;
		this.afkDelaySeconds = other.afkDelaySeconds;
		this.cameraMode = other.cameraMode;
		this.orbitDirection = other.orbitDirection;
		this.orbitSpeed = other.orbitSpeed;
		this.orbitRadius = other.orbitRadius;
		this.verticalOffset = other.verticalOffset;
		this.upperScopeBlocks = other.upperScopeBlocks;
		this.lowerScopeBlocks = other.lowerScopeBlocks;
		this.randomCutDirection = other.randomCutDirection;
		this.randomCutFocusMode = other.randomCutFocusMode;
		this.randomCutSpeed = other.randomCutSpeed;
		this.randomCutAcceleration = other.randomCutAcceleration;
		this.transitionDurationSeconds = other.transitionDurationSeconds;
		this.dynamicSwitchSeconds = other.dynamicSwitchSeconds;
		this.collisionMode = other.collisionMode != null
				? (other.smartCollision ? other.collisionMode : CollisionMode.OFF)
				: (other.smartCollision ? CollisionMode.PASS_BEHIND : CollisionMode.OFF);
		this.smartCollision = this.collisionMode != CollisionMode.OFF;
		this.letterboxEnabled = other.letterboxEnabled;
		this.letterboxHeightPercent = other.letterboxHeightPercent;
		this.autoHideHud = other.autoHideHud;
		this.cinematicFovOffset = other.cinematicFovOffset;
		this.showSubtleHint = other.showSubtleHint;
		this.exitOnDamage = other.exitOnDamage;
		this.pauseTimerWhenScreenOpen = other.pauseTimerWhenScreenOpen;
		this.clamp();
	}

	public void resetToDefaults() {
		copyFrom(new AutoCinematicConfig());
	}

	/**
	 * Formats a delay in seconds as a human-friendly string (e.g. {@code 30s}, {@code 1m}, {@code 1m 30s}).
	 */
	public static String formatDuration(int seconds) {
		int clamped = Math.max(0, seconds);
		if (clamped < 60) {
			return clamped + "s";
		}
		int mins = clamped / 60;
		int secs = clamped % 60;
		return secs == 0 ? mins + "m" : mins + "m " + secs + "s";
	}

	public static AutoCinematicConfig load(Path path) {
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (parsed != null && parsed.isJsonObject()) {
					JsonObject jsonObject = parsed.getAsJsonObject();
					AutoCinematicConfig loaded = GSON.fromJson(jsonObject, AutoCinematicConfig.class);
					if (loaded != null) {
						if (!jsonObject.has("collisionMode") || jsonObject.get("collisionMode").isJsonNull()) {
							loaded.collisionMode = loaded.smartCollision
									? CollisionMode.PASS_BEHIND
									: CollisionMode.OFF;
						}
						loaded.clamp();
						return loaded;
					}
				}
			} catch (IOException | JsonParseException | IllegalStateException e) {
				LOGGER.warn("Failed to load Auto Cinematic Camera config from {}, resetting to defaults", path, e);
			}
		}

		AutoCinematicConfig defaults = new AutoCinematicConfig();
		defaults.save(path);
		return defaults;
	}

	public void save(Path path) {
		clamp();
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			LOGGER.error("Failed to save Auto Cinematic Camera config to {}", path, e);
		}
	}
}
