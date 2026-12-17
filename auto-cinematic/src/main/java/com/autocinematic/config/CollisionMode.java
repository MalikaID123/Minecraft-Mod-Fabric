package com.autocinematic.config;

import java.util.Locale;

/**
 * Available camera obstacle collision behaviors for Smart Anti-Clip.
 */
public enum CollisionMode {
	PASS_BEHIND("pass_behind"),
	PULL_IN("pull_in"),
	OFF("off");

	private final String id;

	CollisionMode(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String translationKey() {
		return "autocinematic.collision_mode." + id;
	}

	public static CollisionMode fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return PASS_BEHIND;
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		for (CollisionMode mode : values()) {
			if (mode.id.equals(normalized) || mode.name().toLowerCase(Locale.ROOT).equals(normalized)) {
				return mode;
			}
		}
		return switch (normalized) {
			case "behind", "pass" -> PASS_BEHIND;
			case "pull", "raycast" -> PULL_IN;
			case "none", "disable", "disabled", "false" -> OFF;
			default -> null;
		};
	}
}
