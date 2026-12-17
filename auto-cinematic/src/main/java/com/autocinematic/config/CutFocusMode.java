package com.autocinematic.config;

import java.util.Locale;

/**
 * Controls how the camera aims during straight-line travel in {@link CameraMode#RANDOM_CUT}.
 */
public enum CutFocusMode {
	TRACK_PLAYER("track"),
	PARALLEL_PAN("parallel"),
	MIXED("mixed");

	private final String id;

	CutFocusMode(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String translationKey() {
		return "autocinematic.cut_focus." + id;
	}

	public static CutFocusMode fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return TRACK_PLAYER;
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		for (CutFocusMode mode : values()) {
			if (mode.id.equals(normalized) || mode.name().toLowerCase(Locale.ROOT).equals(normalized)) {
				return mode;
			}
		}
		return switch (normalized) {
			case "follow", "player" -> TRACK_PLAYER;
			case "straight", "locked", "pan" -> PARALLEL_PAN;
			case "auto", "random" -> MIXED;
			default -> null;
		};
	}
}
