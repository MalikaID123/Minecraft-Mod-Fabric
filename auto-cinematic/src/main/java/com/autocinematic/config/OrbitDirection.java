package com.autocinematic.config;

/**
 * Orbit rotation direction around the player.
 */
public enum OrbitDirection {
	CLOCKWISE("clockwise", 1.0),
	COUNTER_CLOCKWISE("counter_clockwise", -1.0);

	private final String id;
	private final double sign;

	OrbitDirection(String id, double sign) {
		this.id = id;
		this.sign = sign;
	}

	public String id() {
		return id;
	}

	public double sign() {
		return sign;
	}

	public String translationKey() {
		return "autocinematic.orbit_direction." + id;
	}
}
