package com.autocinematic.camera;

/**
 * World-space collision queries for camera anti-clipping.
 * Kept free of Minecraft classes so all camera trajectory and safe-space math can be unit-tested directly.
 */
public interface CameraCollisionResolver {
	/**
	 * Resolves the maximum unobstructed line-of-sight distance from the focus point toward the desired camera point.
	 */
	double resolveLineOfSightDistance(
			double focusX, double focusY, double focusZ,
			double desiredX, double desiredY, double desiredZ,
			double desiredDistance
	);

	/**
	 * Returns {@code true} if placing the camera (including its near-plane safety margin)
	 * at {@code (camX, camY, camZ)} would intersect or sit inside a solid/occluding block.
	 */
	boolean isCameraInsideBlock(double camX, double camY, double camZ);
}
