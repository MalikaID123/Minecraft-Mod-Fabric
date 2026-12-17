package com.autocinematic.config;

import java.util.Locale;

/**
 * Straight-line rail direction categories for {@link CameraMode#RANDOM_CUT}.
 */
public enum CutDirectionGroup {
	ALL("all"),
	SIDEWAYS("sideways"),
	VERTICAL("vertical"),
	DIAGONAL("diagonal"),
	DEPTH("depth");

	private final String id;

	CutDirectionGroup(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String translationKey() {
		return "autocinematic.cut_direction." + id;
	}

	public static CutDirectionGroup fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return ALL;
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		for (CutDirectionGroup group : values()) {
			if (group.id.equals(normalized) || group.name().toLowerCase(Locale.ROOT).equals(normalized)) {
				return group;
			}
		}
		return switch (normalized) {
			case "auto", "any" -> ALL;
			case "horizontal", "truck", "samping" -> SIDEWAYS;
			case "crane", "pedestal", "up_down" -> VERTICAL;
			case "serong", "diag" -> DIAGONAL;
			case "dolly", "zoom", "push_pull" -> DEPTH;
			default -> null;
		};
	}
}
