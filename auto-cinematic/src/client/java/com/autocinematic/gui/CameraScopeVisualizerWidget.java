package com.autocinematic.gui;

import com.autocinematic.camera.CameraPose;
import com.autocinematic.camera.CameraTrajectoryCalculator;
import com.autocinematic.config.AutoCinematicConfig;
import com.autocinematic.config.CameraMode;
import com.autocinematic.config.CutDirectionGroup;
import com.autocinematic.config.CutFocusMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

import java.util.Locale;

/**
 * Interactive real-time 3D / Side / Top camera movement scope visualizer and trajectory simulator
 * rendered directly inside the configuration screen.
 */
public class CameraScopeVisualizerWidget extends AbstractWidget {
	public enum ProjectionMode {
		VIEW_3D,
		SIDE,
		TOP
	}

	private static final double FOCUS_EYE_HEIGHT = 1.62 * 0.78; // ~1.26 blocks above player feet (Y=0)
	private static final double PLAYER_HEIGHT = 1.80;
	private static final int TRAIL_CAPACITY = 32;
	private static final int HEADER_HEIGHT = 14;

	private final AutoCinematicConfig draft;
	private final CameraTrajectoryCalculator simulator = new CameraTrajectoryCalculator();

	private ProjectionMode projectionMode = ProjectionMode.VIEW_3D;
	private float viewYawDeg = -36.0f;
	private float viewPitchDeg = 24.0f;
	private float zoomMultiplier = 1.0f;

	private long lastNanoTime = System.nanoTime();
	private final double[] trailX = new double[TRAIL_CAPACITY];
	private final double[] trailY = new double[TRAIL_CAPACITY];
	private final double[] trailZ = new double[TRAIL_CAPACITY];
	private int trailCount = 0;
	private int trailHead = 0;
	private double trailSampleAccum = 0.0;
	private int lastObservedShotIndex = -1;

	// Track key config changes to keep simulation responsive
	private CameraMode trackedMode = null;
	private CutDirectionGroup trackedCutDir = null;
	private CutFocusMode trackedFocusMode = null;

	public CameraScopeVisualizerWidget(int x, int y, int width, int height, AutoCinematicConfig draft) {
		super(x, y, width, height, Component.translatable("autocinematic.visualizer.title"));
		this.draft = draft;
		this.simulator.reset(0.0f, draft);
	}

	public void triggerTestCut() {
		if (draft.cameraMode == CameraMode.RANDOM_CUT) {
			simulator.forceNextRandomCut();
		} else {
			simulator.reset(0.0f, draft);
		}
		clearTrail();
	}

	private void clearTrail() {
		trailCount = 0;
		trailHead = 0;
		trailSampleAccum = 0.0;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		long now = System.nanoTime();
		double dt = Math.clamp((now - lastNanoTime) / 1_000_000_000.0, 0.0, 0.08);
		lastNanoTime = now;

		checkDraftTransitions();

		CameraPose simPose = simulator.updateAndCompute(dt, 0.0, FOCUS_EYE_HEIGHT, 0.0, draft, (CameraTrajectoryCalculator.CollisionDistanceResolver) null);
		int shotIdx = simulator.getCurrentShotIndex();
		if (shotIdx != lastObservedShotIndex) {
			lastObservedShotIndex = shotIdx;
			clearTrail();
		}

		trailSampleAccum += dt;
		if (trailCount == 0 || trailSampleAccum >= 0.045) {
			trailSampleAccum = 0.0;
			pushTrailPoint(simPose.x(), simPose.y(), simPose.z());
		}

		int x0 = getX();
		int y0 = getY();
		int w = getWidth();
		int h = getHeight();

		// Outer panel background and border
		graphics.fillGradient(x0, y0, x0 + w, y0 + h, ARGB.color(235, 10, 15, 24), ARGB.color(235, 16, 25, 38));
		int borderCol = isHovered() ? ARGB.color(255, 92, 158, 235) : ARGB.color(220, 52, 74, 104);
		graphics.outline(x0, y0, w, h, borderCol);

		// Top mini-toolbar background
		graphics.fill(x0 + 1, y0 + 1, x0 + w - 1, y0 + HEADER_HEIGHT, ARGB.color(200, 20, 30, 46));

		Font font = Minecraft.getInstance().font;
		drawToolbarButtons(graphics, font, mouseX, mouseY, x0, y0, w);

		// Scissored viewport area
		int vx0 = x0 + 2;
		int vy0 = y0 + HEADER_HEIGHT + 1;
		int vx1 = x0 + w - 2;
		int vy1 = y0 + h - 2;
		int vw = Math.max(10, vx1 - vx0);
		int vh = Math.max(10, vy1 - vy0);

		graphics.enableScissor(vx0, vy0, vx1, vy1);

		CameraTrajectoryCalculator.ScopeBounds bounds = CameraTrajectoryCalculator.computeScopeBounds(draft);
		double maxR = Math.max(2.0, bounds.maxHorizRadius());
		double minWorldY = FOCUS_EYE_HEIGHT + bounds.minOffsetY();
		double maxWorldY = FOCUS_EYE_HEIGHT + bounds.maxOffsetY();
		double focusBaseWorldY = FOCUS_EYE_HEIGHT + draft.verticalOffset;

		double maxAbsY = Math.max(Math.abs(minWorldY - 0.5), Math.max(Math.abs(maxWorldY), 2.5));
		double worldSpan = Math.max(maxR * 2.25, maxAbsY * 2.35);
		double scale = (Math.min(vw, vh - 12) / worldSpan) * zoomMultiplier;

		int cx = vx0 + vw / 2;
		int cy = vy0 + (vh - 10) / 2 + 2;

		// 1. Reference ground grid at player feet (Y = 0)
		drawGroundGrid(graphics, cx, cy, scale, maxR);

		// 2. Scope bounds envelope (upper sky-blue, base gold, lower cyan/teal below player)
		drawScopeEnvelope(graphics, cx, cy, scale, bounds.minHorizRadius(), maxR, minWorldY, focusBaseWorldY, maxWorldY);

		// 3. Player figure standing at (0, 0..1.80, 0)
		drawPlayerFigure(graphics, cx, cy, scale);

		// 4. Active trajectory rail (for Random Cut) + breadcrumb motion trail
		if (draft.cameraMode == CameraMode.RANDOM_CUT) {
			drawRandomCutRail(graphics, cx, cy, scale);
		}
		drawMotionTrail(graphics, cx, cy, scale);

		// 5. Simulated live camera + FOV viewing cone
		drawSimulatedCameraAndCone(graphics, cx, cy, scale, simPose);

		// 6. Compact bottom telemetry overlay
		String spanInfo = String.format(
				Locale.ROOT,
				"R:%.1f-%.1fm  Y:%+.1f..%+.1fm",
				bounds.minHorizRadius(),
				bounds.maxHorizRadius(),
				minWorldY,
				maxWorldY
		);
		graphics.fill(vx0, vy1 - 11, vx1, vy1, ARGB.color(165, 8, 12, 20));
		graphics.centeredText(font, spanInfo, vx0 + vw / 2, vy1 - 10, ARGB.color(230, 190, 215, 240));

		graphics.disableScissor();
	}

	private void checkDraftTransitions() {
		if (trackedMode != draft.cameraMode
				|| trackedCutDir != draft.randomCutDirection
				|| trackedFocusMode != draft.randomCutFocusMode) {
			trackedMode = draft.cameraMode;
			trackedCutDir = draft.randomCutDirection;
			trackedFocusMode = draft.randomCutFocusMode;
			simulator.reset(0.0f, draft);
			clearTrail();
		}
	}

	private void pushTrailPoint(double x, double y, double z) {
		trailX[trailHead] = x;
		trailY[trailHead] = y;
		trailZ[trailHead] = z;
		trailHead = (trailHead + 1) % TRAIL_CAPACITY;
		if (trailCount < TRAIL_CAPACITY) {
			trailCount++;
		}
	}

	private void drawToolbarButtons(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, int x0, int y0, int w) {
		int btnY = y0 + 2;
		int btnH = HEADER_HEIGHT - 3;
		int curX = x0 + 3;

		curX = drawMiniPill(graphics, font, curX, btnY, 24, btnH, "3D", projectionMode == ProjectionMode.VIEW_3D, mouseX, mouseY);
		curX = drawMiniPill(graphics, font, curX + 2, btnY, 34, btnH,
				Component.translatable("autocinematic.visualizer.side").getString(),
				projectionMode == ProjectionMode.SIDE, mouseX, mouseY);
		drawMiniPill(graphics, font, curX + 2, btnY, 28, btnH,
				Component.translatable("autocinematic.visualizer.top").getString(),
				projectionMode == ProjectionMode.TOP, mouseX, mouseY);

		// Right-aligned "Cut" test trigger pill
		int cutW = 36;
		int cutX = x0 + w - cutW - 3;
		boolean cutHover = mouseX >= cutX && mouseX < cutX + cutW && mouseY >= btnY && mouseY < btnY + btnH;
		int cutBg = cutHover ? ARGB.color(235, 215, 130, 40) : ARGB.color(200, 150, 88, 24);
		graphics.fill(cutX, btnY, cutX + cutW, btnY + btnH, cutBg);
		graphics.centeredText(
				font,
				Component.translatable("autocinematic.visualizer.cut"),
				cutX + cutW / 2,
				btnY + 1,
				ARGB.opaque(0xFFFFFF)
		);
	}

	private int drawMiniPill(
			GuiGraphicsExtractor graphics, Font font,
			int x, int y, int w, int h,
			String label, boolean selected,
			int mouseX, int mouseY
	) {
		boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		int bg = selected
				? ARGB.color(235, 48, 118, 198)
				: (hover ? ARGB.color(210, 42, 62, 88) : ARGB.color(160, 28, 40, 58));
		graphics.fill(x, y, x + w, y + h, bg);
		int textCol = selected ? ARGB.opaque(0xFFFFFF) : ARGB.color(220, 185, 200, 220);
		graphics.centeredText(font, label, x + w / 2, y + 1, textCol);
		return x + w;
	}

	private void drawGroundGrid(GuiGraphicsExtractor graphics, int cx, int cy, double scale, double maxR) {
		int gridCol = ARGB.color(70, 110, 135, 165);
		int axisCol = ARGB.color(120, 135, 165, 195);

		if (projectionMode == ProjectionMode.SIDE) {
			// Ground level Y = 0 horizontal reference line
			int[] left = project(-maxR * 1.15, 0.0, 0.0, cx, cy, scale);
			int[] right = project(maxR * 1.15, 0.0, 0.0, cx, cy, scale);
			drawLine(graphics, left[0], left[1], right[0], right[1], axisCol);
			return;
		}

		int lines = 4;
		double extent = maxR;
		for (int i = -lines; i <= lines; i++) {
			double offset = (extent * i) / lines;
			int col = (i == 0) ? axisCol : gridCol;
			int[] a1 = project(-extent, 0.0, offset, cx, cy, scale);
			int[] a2 = project(extent, 0.0, offset, cx, cy, scale);
			drawLine(graphics, a1[0], a1[1], a2[0], a2[1], col);

			int[] b1 = project(offset, 0.0, -extent, cx, cy, scale);
			int[] b2 = project(offset, 0.0, extent, cx, cy, scale);
			drawLine(graphics, b1[0], b1[1], b2[0], b2[1], col);
		}
	}

	private void drawScopeEnvelope(
			GuiGraphicsExtractor graphics,
			int cx, int cy, double scale,
			double minR, double maxR,
			double minWorldY, double baseWorldY, double maxWorldY
	) {
		int upperCol = ARGB.color(185, 82, 188, 255);    // Sky-blue upper ceiling
		int baseCol = ARGB.color(130, 255, 214, 102);    // Soft gold base height
		int lowerCol = ARGB.color(205, 38, 230, 195);    // Bright teal/cyan lower bound (below player!)
		int innerCol = ARGB.color(105, 255, 165, 82);    // Inner safety radius
		int ribCol = ARGB.color(95, 72, 175, 215);

		int segments = projectionMode == ProjectionMode.SIDE ? 12 : 24;
		drawHorizontalRing(graphics, cx, cy, scale, maxR, maxWorldY, segments, upperCol);
		if (Math.abs(maxWorldY - minWorldY) > 0.08) {
			drawHorizontalRing(graphics, cx, cy, scale, maxR, minWorldY, segments, lowerCol);
			drawHorizontalRing(graphics, cx, cy, scale, maxR, baseWorldY, segments, baseCol);
		}
		if (Math.abs(maxR - minR) > 0.15) {
			drawHorizontalRing(graphics, cx, cy, scale, minR, baseWorldY, 16, innerCol);
		}

		// Vertical ribs connecting upper scope and lower scope (clearly highlights volume below Y=0)
		if (Math.abs(maxWorldY - minWorldY) > 0.08 && projectionMode != ProjectionMode.TOP) {
			int ribs = projectionMode == ProjectionMode.SIDE ? 2 : 6;
			for (int i = 0; i < ribs; i++) {
				double ang = (Math.PI * 2.0 * i) / ribs;
				double rx = Math.cos(ang) * maxR;
				double rz = Math.sin(ang) * maxR;
				// Color below ground Y=0 distinctly in bright cyan so below-player range stands out
				if (minWorldY < 0.0 && maxWorldY > 0.0) {
					int[] topPt = project(rx, maxWorldY, rz, cx, cy, scale);
					int[] zeroPt = project(rx, 0.0, rz, cx, cy, scale);
					int[] botPt = project(rx, minWorldY, rz, cx, cy, scale);
					drawLine(graphics, topPt[0], topPt[1], zeroPt[0], zeroPt[1], ribCol);
					drawLine(graphics, zeroPt[0], zeroPt[1], botPt[0], botPt[1], lowerCol);
				} else {
					int[] topPt = project(rx, maxWorldY, rz, cx, cy, scale);
					int[] botPt = project(rx, minWorldY, rz, cx, cy, scale);
					drawLine(graphics, topPt[0], topPt[1], botPt[0], botPt[1], minWorldY < 0.0 ? lowerCol : ribCol);
				}
			}
		}
	}

	private void drawHorizontalRing(
			GuiGraphicsExtractor graphics,
			int cx, int cy, double scale,
			double radius, double worldY,
			int segments, int color
	) {
		int[] prev = project(radius, worldY, 0.0, cx, cy, scale);
		for (int i = 1; i <= segments; i++) {
			double ang = (Math.PI * 2.0 * i) / segments;
			int[] curr = project(Math.cos(ang) * radius, worldY, Math.sin(ang) * radius, cx, cy, scale);
			drawLine(graphics, prev[0], prev[1], curr[0], curr[1], color);
			prev = curr;
		}
	}

	private void drawPlayerFigure(GuiGraphicsExtractor graphics, int cx, int cy, double scale) {
		int[] feet = project(0.0, 0.0, 0.0, cx, cy, scale);
		int[] neck = project(0.0, 1.40, 0.0, cx, cy, scale);
		int[] headTop = project(0.0, PLAYER_HEIGHT, 0.0, cx, cy, scale);
		int[] focus = project(0.0, FOCUS_EYE_HEIGHT, 0.0, cx, cy, scale);
		int[] facingTip = project(0.0, FOCUS_EYE_HEIGHT, 0.95, cx, cy, scale);

		// Body & head
		drawLine(graphics, feet[0], feet[1], neck[0], neck[1], ARGB.color(240, 120, 220, 140));
		int headHalf = Math.max(2, (int) Math.round(0.22 * scale));
		int headCy = (neck[1] + headTop[1]) / 2;
		graphics.fill(
				headTop[0] - headHalf, headCy - headHalf,
				headTop[0] + headHalf + 1, headCy + headHalf + 1,
				ARGB.color(245, 145, 245, 165)
		);

		// Facing arrow (+Z)
		drawLine(graphics, focus[0], focus[1], facingTip[0], facingTip[1], ARGB.color(190, 145, 245, 165));

		// Focus target dot
		graphics.fill(focus[0] - 1, focus[1] - 1, focus[0] + 2, focus[1] + 2, ARGB.opaque(0xFFF59D));
	}

	private void drawRandomCutRail(GuiGraphicsExtractor graphics, int cx, int cy, double scale) {
		double[] startOff = simulator.getRailStartOffset();
		double[] dir = simulator.getRailDirection();
		double sx = startOff[0];
		double sy = FOCUS_EYE_HEIGHT + startOff[1];
		double sz = startOff[2];

		double previewRailLen = Math.max(2.2, draft.orbitRadius * 0.85);
		double ex = sx + dir[0] * previewRailLen;
		double ey = sy + dir[1] * previewRailLen;
		double ez = sz + dir[2] * previewRailLen;

		int[] pStart = project(sx, sy, sz, cx, cy, scale);
		int[] pEnd = project(ex, ey, ez, cx, cy, scale);

		// Planned straight rail guide line + direction arrowhead
		drawLine(graphics, pStart[0], pStart[1], pEnd[0], pEnd[1], ARGB.color(160, 255, 180, 72));
		graphics.fill(pStart[0] - 1, pStart[1] - 1, pStart[0] + 2, pStart[1] + 2, ARGB.color(220, 255, 205, 110));
		drawArrowHead2D(graphics, pStart[0], pStart[1], pEnd[0], pEnd[1], ARGB.color(230, 255, 195, 85));
	}

	private void drawMotionTrail(GuiGraphicsExtractor graphics, int cx, int cy, double scale) {
		if (trailCount < 2) {
			return;
		}
		int oldestIdx = (trailHead - trailCount + TRAIL_CAPACITY) % TRAIL_CAPACITY;
		int[] prev = project(trailX[oldestIdx], trailY[oldestIdx], trailZ[oldestIdx], cx, cy, scale);

		for (int i = 1; i < trailCount; i++) {
			int idx = (oldestIdx + i) % TRAIL_CAPACITY;
			int[] curr = project(trailX[idx], trailY[idx], trailZ[idx], cx, cy, scale);
			int alpha = 45 + (185 * i) / trailCount;
			drawLine(graphics, prev[0], prev[1], curr[0], curr[1], ARGB.color(alpha, 255, 125, 65));
			prev = curr;
		}
	}

	private void drawSimulatedCameraAndCone(GuiGraphicsExtractor graphics, int cx, int cy, double scale, CameraPose pose) {
		int[] camPt = project(pose.x(), pose.y(), pose.z(), cx, cy, scale);

		// Compute camera look unit vector from yaw & pitch (Minecraft convention)
		double yawRad = Math.toRadians(pose.yaw());
		double pitchRad = Math.toRadians(pose.pitch());
		double cosPitch = Math.cos(pitchRad);
		double lookX = -Math.sin(yawRad) * cosPitch;
		double lookY = -Math.sin(pitchRad);
		double lookZ = Math.cos(yawRad) * cosPitch;

		// Right vector perpendicular to look in XZ
		double rightX = -lookZ;
		double rightZ = lookX;
		double coneLen = Math.max(1.2, draft.orbitRadius * 0.42);
		double coneHalfWidth = coneLen * 0.36;

		int[] rayCenter = project(
				pose.x() + lookX * coneLen * 1.35,
				pose.y() + lookY * coneLen * 1.35,
				pose.z() + lookZ * coneLen * 1.35,
				cx, cy, scale
		);
		int[] rayLeft = project(
				pose.x() + lookX * coneLen - rightX * coneHalfWidth,
				pose.y() + lookY * coneLen,
				pose.z() + lookZ * coneLen - rightZ * coneHalfWidth,
				cx, cy, scale
		);
		int[] rayRight = project(
				pose.x() + lookX * coneLen + rightX * coneHalfWidth,
				pose.y() + lookY * coneLen,
				pose.z() + lookZ * coneLen + rightZ * coneHalfWidth,
				cx, cy, scale
		);

		int coneCol = (draft.cameraMode == CameraMode.RANDOM_CUT && simulator.isActiveShotParallelPan())
				? ARGB.color(195, 195, 130, 255) // Violet tint when Parallel Pan angle is locked
				: ARGB.color(185, 255, 238, 120); // Warm yellow frustum when tracking player
		drawLine(graphics, camPt[0], camPt[1], rayLeft[0], rayLeft[1], coneCol);
		drawLine(graphics, camPt[0], camPt[1], rayRight[0], rayRight[1], coneCol);
		drawLine(graphics, rayLeft[0], rayLeft[1], rayRight[0], rayRight[1], ARGB.color(110, 255, 238, 120));
		drawLine(graphics, camPt[0], camPt[1], rayCenter[0], rayCenter[1], ARGB.color(130, 255, 255, 255));

		// Glowing camera marker
		graphics.fill(camPt[0] - 3, camPt[1] - 3, camPt[0] + 4, camPt[1] + 4, ARGB.color(140, 255, 95, 55));
		graphics.fill(camPt[0] - 2, camPt[1] - 2, camPt[0] + 3, camPt[1] + 3, ARGB.opaque(0xFF6E40));
		graphics.fill(camPt[0] - 1, camPt[1] - 1, camPt[0] + 2, camPt[1] + 2, ARGB.opaque(0xFFFFFF));
	}

	private int[] project(double wx, double wy, double wz, int cx, int cy, double scale) {
		return switch (projectionMode) {
			case SIDE -> new int[]{
					cx + (int) Math.round(wx * scale),
					cy - (int) Math.round((wy - 0.8) * scale)
			};
			case TOP -> new int[]{
					cx + (int) Math.round(wx * scale),
					cy + (int) Math.round(wz * scale)
			};
			case VIEW_3D -> {
				double yaw = Math.toRadians(viewYawDeg);
				double pitch = Math.toRadians(viewPitchDeg);
				double cosY = Math.cos(yaw);
				double sinY = Math.sin(yaw);
				double cosP = Math.cos(pitch);
				double sinP = Math.sin(pitch);

				double cyShift = wy - 0.85;
				double rx = wx * cosY - wz * sinY;
				double rz = wx * sinY + wz * cosY;
				double ry = cyShift * cosP - rz * sinP;
				yield new int[]{
						cx + (int) Math.round(rx * scale),
						cy - (int) Math.round(ry * scale)
				};
			}
		};
	}

	private static void drawArrowHead2D(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
		double dx = x1 - x0;
		double dy = y1 - y0;
		double len = Math.hypot(dx, dy);
		if (len < 4.0) {
			return;
		}
		double ux = dx / len;
		double uy = dy / len;
		double px = -uy;
		double py = ux;
		int wing1X = (int) Math.round(x1 - ux * 5.0 + px * 3.0);
		int wing1Y = (int) Math.round(y1 - uy * 5.0 + py * 3.0);
		int wing2X = (int) Math.round(x1 - ux * 5.0 - px * 3.0);
		int wing2Y = (int) Math.round(y1 - uy * 5.0 - py * 3.0);
		drawLine(graphics, x1, y1, wing1X, wing1Y, color);
		drawLine(graphics, x1, y1, wing2X, wing2Y, color);
	}

	/**
	 * Span-grouped integer Bresenham line renderer using {@link GuiGraphicsExtractor#fill}.
	 */
	private static void drawLine(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
		if (y0 == y1) {
			int minX = Math.min(x0, x1);
			int maxX = Math.max(x0, x1);
			graphics.fill(minX, y0, maxX + 1, y0 + 1, color);
			return;
		}
		if (x0 == x1) {
			int minY = Math.min(y0, y1);
			int maxY = Math.max(y0, y1);
			graphics.fill(x0, minY, x0 + 1, maxY + 1, color);
			return;
		}

		int dx = Math.abs(x1 - x0);
		int dy = Math.abs(y1 - y0);
		if (dx > 1200 || dy > 1200) {
			return;
		}

		int sx = x0 < x1 ? 1 : -1;
		int sy = y0 < y1 ? 1 : -1;
		int err = dx - dy;

		int curX = x0;
		int curY = y0;
		while (true) {
			graphics.fill(curX, curY, curX + 1, curY + 1, color);
			if (curX == x1 && curY == y1) {
				break;
			}
			int e2 = err * 2;
			if (e2 > -dy) {
				err -= dy;
				curX += sx;
			}
			if (e2 < dx) {
				err += dx;
				curY += sy;
			}
		}
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		int x0 = getX();
		int y0 = getY();
		int w = getWidth();
		int btnY = y0 + 2;
		int btnH = HEADER_HEIGHT - 3;

		if (my >= btnY && my < btnY + btnH) {
			int p1 = x0 + 3;
			int p2 = p1 + 24 + 2;
			int p3 = p2 + 34 + 2;
			int cutX = x0 + w - 36 - 3;

			if (mx >= p1 && mx < p1 + 24) {
				projectionMode = ProjectionMode.VIEW_3D;
				return;
			}
			if (mx >= p2 && mx < p2 + 34) {
				projectionMode = ProjectionMode.SIDE;
				return;
			}
			if (mx >= p3 && mx < p3 + 28) {
				projectionMode = ProjectionMode.TOP;
				return;
			}
			if (mx >= cutX && mx < cutX + 36) {
				triggerTestCut();
				return;
			}
		}
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		if (event.y() >= getY() + HEADER_HEIGHT) {
			if (projectionMode != ProjectionMode.VIEW_3D) {
				projectionMode = ProjectionMode.VIEW_3D;
			}
			viewYawDeg = CameraPose.wrapDegrees(viewYawDeg + (float) (dragX * 0.85));
			viewPitchDeg = Math.clamp(viewPitchDeg + (float) (dragY * 0.65), -78.0f, 78.0f);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (isMouseOver(mouseX, mouseY) && scrollY != 0.0) {
			zoomMultiplier = Math.clamp(zoomMultiplier + (float) (scrollY * 0.12), 0.55f, 2.4f);
			return true;
		}
		return false;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
