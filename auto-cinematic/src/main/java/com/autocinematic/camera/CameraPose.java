package com.autocinematic.camera;

/**
 * Immutable camera position and orientation in Minecraft world coordinates.
 */
public record CameraPose(double x, double y, double z, float yaw, float pitch) {

	/**
	 * Normalizes an angle in degrees to {@code [-180, 180)}.
	 */
	public static float wrapDegrees(float degrees) {
		float wrapped = degrees % 360.0f;
		if (wrapped >= 180.0f) {
			wrapped -= 360.0f;
		}
		if (wrapped < -180.0f) {
			wrapped += 360.0f;
		}
		return wrapped;
	}

	/**
	 * Interpolates between two angles along the shortest angular arc.
	 */
	public static float lerpAngle(float startDeg, float endDeg, float t) {
		float delta = wrapDegrees(endDeg - startDeg);
		return startDeg + delta * t;
	}

	/**
	 * Smoothly blends two camera poses using shortest-path angular interpolation.
	 */
	public static CameraPose lerp(CameraPose from, CameraPose to, float t) {
		float clampedT = Math.clamp(t, 0.0f, 1.0f);
		double x = from.x + (to.x - from.x) * clampedT;
		double y = from.y + (to.y - from.y) * clampedT;
		double z = from.z + (to.z - from.z) * clampedT;
		float yaw = lerpAngle(from.yaw, to.yaw, clampedT);
		float pitch = from.pitch + (to.pitch - from.pitch) * clampedT;
		return new CameraPose(x, y, z, yaw, pitch);
	}

	/**
	 * Computes a camera pose placed at {@code (camX, camY, camZ)} looking directly at {@code (targetX, targetY, targetZ)}.
	 * Uses Minecraft's convention: yaw 0 = +Z (south), +90 = -X (west), +pitch = looking down.
	 */
	public static CameraPose lookAt(
			double camX, double camY, double camZ,
			double targetX, double targetY, double targetZ
	) {
		double dx = targetX - camX;
		double dy = targetY - camY;
		double dz = targetZ - camZ;
		double horizontalDist = Math.hypot(dx, dz);

		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) Math.toDegrees(Math.atan2(-dy, Math.max(horizontalDist, 1.0e-5)));
		pitch = Math.clamp(pitch, -89.0f, 89.0f);
		return new CameraPose(camX, camY, camZ, wrapDegrees(yaw), pitch);
	}
}
