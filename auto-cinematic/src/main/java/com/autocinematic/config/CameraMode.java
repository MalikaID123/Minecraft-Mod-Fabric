package com.autocinematic.config;

import java.util.Locale;

/**
 * Available cinematic camera motion profiles.
 */
public enum CameraMode {
	CLASSIC_ORBIT("classic"),
	WAVE_ORBIT("wave"),
	AERIAL_SHOWCASE("aerial"),
	DYNAMIC_SHOWCASE("dynamic"),
	RANDOM_CUT("random");

	private final String id;

	CameraMode(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String translationKey() {
		return "autocinematic.camera_mode." + id;
	}

	public static CameraMode fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return WAVE_ORBIT;
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		for (CameraMode mode : values()) {
			if (mode.id.equals(normalized) || mode.name().toLowerCase(Locale.ROOT).equals(normalized)) {
				return mode;
			}
		}
		if ("freestyle".equals(normalized) || "random_cut".equals(normalized)) {
			return RANDOM_CUT;
		}
		return null;
	}
}
