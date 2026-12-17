package com.autocinematic.render;

import com.autocinematic.camera.CameraCollisionResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Client-side Minecraft world adapter for {@link CameraCollisionResolver}.
 * Supports both 8-corner line-of-sight raycasting and 3D solid/visual block volume checks.
 */
public final class ClientCameraCollision implements CameraCollisionResolver {
	private static final double RAYCAST_BOX_HALF_EXTENT = 0.14;
	private static final double RAYCAST_SAFETY_MARGIN = 0.08;
	/**
	 * Covers Camera.PROJECTION_Z_NEAR (0.05) plus wide-FOV frustum corners so the camera
	 * never clips into adjacent block faces when passing behind obstacles.
	 */
	private static final double SOLID_BOX_HALF_EXTENT = 0.22;

	private final Level level;
	private final Entity entity;

	public ClientCameraCollision(Level level, Entity entity) {
		this.level = level;
		this.entity = entity;
	}

	@Override
	public double resolveLineOfSightDistance(
			double focusX, double focusY, double focusZ,
			double desiredX, double desiredY, double desiredZ,
			double desiredDistance
	) {
		double minDistance = desiredDistance;
		for (int i = 0; i < 8; i++) {
			double ox = ((i & 1) * 2 - 1) * RAYCAST_BOX_HALF_EXTENT;
			double oy = (((i >> 1) & 1) * 2 - 1) * RAYCAST_BOX_HALF_EXTENT;
			double oz = (((i >> 2) & 1) * 2 - 1) * RAYCAST_BOX_HALF_EXTENT;

			Vec3 from = new Vec3(focusX + ox, focusY + oy, focusZ + oz);
			Vec3 to = new Vec3(desiredX + ox, desiredY + oy, desiredZ + oz);
			HitResult hit = this.level.clip(new ClipContext(
					from,
					to,
					ClipContext.Block.VISUAL,
					ClipContext.Fluid.NONE,
					this.entity
			));

			if (hit.getType() != HitResult.Type.MISS) {
				double hitDist = Math.max(0.0, hit.getLocation().distanceTo(from) - RAYCAST_SAFETY_MARGIN);
				if (hitDist < minDistance) {
					minDistance = hitDist;
				}
			}
		}
		return minDistance;
	}

	@Override
	public boolean isCameraInsideBlock(double camX, double camY, double camZ) {
		AABB camBox = new AABB(
				camX - SOLID_BOX_HALF_EXTENT,
				camY - SOLID_BOX_HALF_EXTENT,
				camZ - SOLID_BOX_HALF_EXTENT,
				camX + SOLID_BOX_HALF_EXTENT,
				camY + SOLID_BOX_HALF_EXTENT,
				camZ + SOLID_BOX_HALF_EXTENT
		);

		// Checks all solid block colliders (stone, wood, glass, leaves, stairs, slabs, fences, walls, etc.)
		if (!this.level.noBlockCollision(this.entity, camBox)) {
			return true;
		}

		// Also check visual shapes for blocks without solid entity colliders that still occlude vision (e.g. powder snow)
		int minBx = Mth.floor(camBox.minX);
		int minBy = Mth.floor(camBox.minY);
		int minBz = Mth.floor(camBox.minZ);
		int maxBx = Mth.floor(camBox.maxX);
		int maxBy = Mth.floor(camBox.maxY);
		int maxBz = Mth.floor(camBox.maxZ);

		CollisionContext context = this.entity != null
				? CollisionContext.of(this.entity)
				: CollisionContext.empty();
		VoxelShape camVoxel = null;

		for (BlockPos pos : BlockPos.betweenClosed(minBx, minBy, minBz, maxBx, maxBy, maxBz)) {
			BlockState state = this.level.getBlockState(pos);
			if (state.isAir()) {
				continue;
			}
			VoxelShape visualShape = ClipContext.Block.VISUAL.get(state, this.level, pos, context);
			if (!visualShape.isEmpty()) {
				if (camVoxel == null) {
					camVoxel = Shapes.create(camBox);
				}
				VoxelShape shifted = visualShape.move(pos.getX(), pos.getY(), pos.getZ());
				if (Shapes.joinIsNotEmpty(shifted, camVoxel, BooleanOp.AND)) {
					return true;
				}
			}
		}

		return false;
	}
}
