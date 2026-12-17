package com.autocinematic.gui;

import com.autocinematic.AutoCinematicClient;
import com.autocinematic.config.AutoCinematicConfig;
import com.autocinematic.config.CameraMode;
import com.autocinematic.config.CollisionMode;
import com.autocinematic.config.CutDirectionGroup;
import com.autocinematic.config.CutFocusMode;
import com.autocinematic.config.OrbitDirection;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * Pure vanilla-styled 3-tab in-game configuration screen for Auto Cinematic Camera,
 * featuring an interactive real-time 3D/2D camera scope visualizer and live in-world preview.
 */
public class AutoCinematicConfigScreen extends Screen {
	private enum Tab {
		CAMERA,
		SCOPE,
		VISUALS
	}

	private static final int COL_WIDTH = 172;
	private static final int COL_GAP = 10;
	private static final int TOTAL_WIDTH = COL_WIDTH * 2 + COL_GAP; // 354px
	private static final int ROW_HEIGHT = 22;
	private static final int WIDGET_HEIGHT = 19;

	private final Screen parent;
	private final AutoCinematicConfig draft;
	private Tab activeTab = Tab.CAMERA;
	private boolean liveWorldPreview = false;

	public AutoCinematicConfigScreen(Screen parent) {
		super(Component.translatable("autocinematic.screen.title"));
		this.parent = parent;
		this.draft = AutoCinematicClient.getSavedConfig().copy();
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		int leftX = centerX - TOTAL_WIDTH / 2;
		int rightX = leftX + COL_WIDTH + COL_GAP;

		if (liveWorldPreview) {
			initLiveWorldPreviewBar(centerX);
			return;
		}

		// Top 3 category tabs (114 * 3 + 6 * 2 = 354px)
		int tabY = 23;
		int tabWidth = 114;
		int tabGap = 6;

		Button cameraTabBtn = Button.builder(
						Component.translatable("autocinematic.screen.tab.camera"),
						btn -> switchTab(Tab.CAMERA)
				)
				.bounds(leftX, tabY, tabWidth, 18)
				.build();
		cameraTabBtn.active = activeTab != Tab.CAMERA;
		addRenderableWidget(cameraTabBtn);

		Button scopeTabBtn = Button.builder(
						Component.translatable("autocinematic.screen.tab.scope"),
						btn -> switchTab(Tab.SCOPE)
				)
				.bounds(leftX + tabWidth + tabGap, tabY, tabWidth, 18)
				.build();
		scopeTabBtn.active = activeTab != Tab.SCOPE;
		addRenderableWidget(scopeTabBtn);

		Button visualsTabBtn = Button.builder(
						Component.translatable("autocinematic.screen.tab.visuals"),
						btn -> switchTab(Tab.VISUALS)
				)
				.bounds(leftX + (tabWidth + tabGap) * 2, tabY, tabWidth, 18)
				.build();
		visualsTabBtn.active = activeTab != Tab.VISUALS;
		addRenderableWidget(visualsTabBtn);

		int startY = 46;
		int footerY = Math.max(startY + ROW_HEIGHT * 7 + 4, this.height - 25);

		switch (activeTab) {
			case CAMERA -> initCameraTab(leftX, rightX, startY);
			case SCOPE -> initScopeAndCutTab(leftX, rightX, startY, footerY);
			case VISUALS -> initVisualsTab(leftX, rightX, startY);
		}

		// Footer buttons (84 * 4 + 6 * 3 = 354px)
		boolean inWorld = this.minecraft != null && this.minecraft.player != null && this.minecraft.level != null;
		int footerBtnWidth = 84;
		int footerGap = 6;

		addRenderableWidget(Button.builder(
						Component.translatable("autocinematic.screen.reset"),
						btn -> {
							draft.resetToDefaults();
							rebuildWidgets();
						}
				)
				.bounds(leftX, footerY, footerBtnWidth, WIDGET_HEIGHT)
				.build());

		Button previewBtn = Button.builder(
						Component.translatable("autocinematic.screen.live_preview"),
						btn -> startLiveWorldPreview()
				)
				.bounds(leftX + footerBtnWidth + footerGap, footerY, footerBtnWidth, WIDGET_HEIGHT)
				.build();
		previewBtn.active = inWorld;
		addRenderableWidget(previewBtn);

		addRenderableWidget(Button.builder(
						Component.translatable("autocinematic.screen.cancel"),
						btn -> onClose()
				)
				.bounds(leftX + (footerBtnWidth + footerGap) * 2, footerY, footerBtnWidth, WIDGET_HEIGHT)
				.build());

		addRenderableWidget(Button.builder(
						Component.translatable("autocinematic.screen.save"),
						btn -> saveAndClose()
				)
				.bounds(leftX + (footerBtnWidth + footerGap) * 3, footerY, footerBtnWidth, WIDGET_HEIGHT)
				.build());
	}

	private void initLiveWorldPreviewBar(int centerX) {
		int y = this.height - 26;
		int btnW = 110;
		int gap = 8;
		int startX = centerX - (btnW * 3 + gap * 2) / 2;

		addRenderableWidget(Button.builder(
						Component.translatable("autocinematic.screen.preview_back"),
						btn -> {
							stopLiveWorldPreview();
							rebuildWidgets();
						}
				)
				.bounds(startX, y, btnW, WIDGET_HEIGHT)
				.build());

		addRenderableWidget(Button.builder(
						Component.translatable("autocinematic.screen.test_cut"),
						btn -> {
							if (draft.cameraMode == CameraMode.RANDOM_CUT) {
								AutoCinematicClient.getController().getTrajectoryCalculator().forceNextRandomCut();
							} else if (this.minecraft != null && this.minecraft.player != null) {
								AutoCinematicClient.getController().getTrajectoryCalculator().reset(this.minecraft.player.getYRot(), draft);
							}
						}
				)
				.bounds(startX + btnW + gap, y, btnW, WIDGET_HEIGHT)
				.build());

		addRenderableWidget(Button.builder(
						Component.translatable("autocinematic.screen.save"),
						btn -> saveAndClose()
				)
				.bounds(startX + (btnW + gap) * 2, y, btnW, WIDGET_HEIGHT)
				.build());
	}

	private void initCameraTab(int leftX, int rightX, int startY) {
		int y = startY;

		// Row 1: Enabled | AFK Delay
		addRenderableWidget(CycleButton.onOffBuilder(draft.enabled)
				.create(
						leftX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.enabled"),
						(btn, value) -> draft.enabled = value
				));

		addRenderableWidget(new NumericSlider(
				rightX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_AFK_DELAY_SECONDS,
				AutoCinematicConfig.MAX_AFK_DELAY_SECONDS,
				5.0,
				draft.afkDelaySeconds,
				val -> draft.afkDelaySeconds = (int) Math.round(val),
				val -> Component.translatable(
						"autocinematic.option.afk_delay",
						AutoCinematicConfig.formatDuration((int) Math.round(val))
				)
		));

		// Row 2: Camera Mode | Contextual (Orbit Direction OR Random Cut Direction Filter)
		y += ROW_HEIGHT;
		addRenderableWidget(CycleButton.<CameraMode>builder(
						mode -> Component.translatable(mode.translationKey()),
						draft.cameraMode
				)
				.withValues(CameraMode.values())
				.create(
						leftX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.camera_mode"),
						(btn, value) -> {
							draft.cameraMode = value;
							rebuildWidgets();
						}
				));

		if (draft.cameraMode == CameraMode.RANDOM_CUT) {
			addRenderableWidget(CycleButton.<CutDirectionGroup>builder(
							dir -> Component.translatable(dir.translationKey()),
							draft.randomCutDirection
					)
					.withValues(CutDirectionGroup.values())
					.create(
							rightX, y, COL_WIDTH, WIDGET_HEIGHT,
							Component.translatable("autocinematic.option.cut_direction"),
							(btn, value) -> draft.randomCutDirection = value
					));
		} else {
			addRenderableWidget(CycleButton.<OrbitDirection>builder(
							dir -> Component.translatable(dir.translationKey()),
							draft.orbitDirection
					)
					.withValues(OrbitDirection.values())
					.create(
							rightX, y, COL_WIDTH, WIDGET_HEIGHT,
							Component.translatable("autocinematic.option.orbit_direction"),
							(btn, value) -> draft.orbitDirection = value
					));
		}

		// Row 3: Orbit Speed | Transition Duration
		y += ROW_HEIGHT;
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_ORBIT_SPEED,
				AutoCinematicConfig.MAX_ORBIT_SPEED,
				1.0,
				draft.orbitSpeed,
				val -> draft.orbitSpeed = (float) val,
				val -> Component.translatable(
						"autocinematic.option.orbit_speed",
						String.format(Locale.ROOT, "%.0f", val)
				)
		));

		addRenderableWidget(new NumericSlider(
				rightX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_TRANSITION_SECONDS,
				AutoCinematicConfig.MAX_TRANSITION_SECONDS,
				0.1,
				draft.transitionDurationSeconds,
				val -> draft.transitionDurationSeconds = (float) val,
				val -> Component.translatable(
						"autocinematic.option.transition_duration",
						String.format(Locale.ROOT, "%.1f", val)
				)
		));

		// Row 4: Shot Switch Interval | Smart Anti-Clip Mode
		y += ROW_HEIGHT;
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_DYNAMIC_SWITCH_SECONDS,
				AutoCinematicConfig.MAX_DYNAMIC_SWITCH_SECONDS,
				1.0,
				draft.dynamicSwitchSeconds,
				val -> draft.dynamicSwitchSeconds = (int) Math.round(val),
				val -> Component.translatable(
						"autocinematic.option.dynamic_switch",
						AutoCinematicConfig.formatDuration((int) Math.round(val))
				)
		));

		addRenderableWidget(CycleButton.<CollisionMode>builder(
						mode -> Component.translatable(mode.translationKey()),
						draft.effectiveCollisionMode()
				)
				.withValues(CollisionMode.values())
				.create(
						rightX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.smart_collision"),
						(btn, value) -> {
							draft.collisionMode = value;
							draft.smartCollision = value != CollisionMode.OFF;
						}
				));

		// Row 5: Quick shortcut button to open Scope & Cut Visualizer tab
		y += ROW_HEIGHT + 4;
		addRenderableWidget(Button.builder(
						Component.translatable("autocinematic.screen.open_scope_visualizer"),
						btn -> switchTab(Tab.SCOPE)
				)
				.bounds(leftX, y, TOTAL_WIDTH, WIDGET_HEIGHT)
				.build());
	}

	private void initScopeAndCutTab(int leftX, int rightX, int startY, int footerY) {
		int y = startY;

		// Left Column (7 compact rows): Radius, Base Height, Upper Scope, Lower Scope, Cut Speed, Cut Accel, Cut Focus
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_ORBIT_RADIUS,
				AutoCinematicConfig.MAX_ORBIT_RADIUS,
				0.5,
				draft.orbitRadius,
				val -> draft.orbitRadius = (float) val,
				val -> Component.translatable(
						"autocinematic.option.orbit_radius",
						String.format(Locale.ROOT, "%.1f", val)
				)
		));

		y += ROW_HEIGHT;
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_VERTICAL_OFFSET,
				AutoCinematicConfig.MAX_VERTICAL_OFFSET,
				0.2,
				draft.verticalOffset,
				val -> draft.verticalOffset = (float) val,
				val -> Component.translatable(
						"autocinematic.option.vertical_offset",
						String.format(Locale.ROOT, "%+.1f", val)
				)
		));

		y += ROW_HEIGHT;
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_SCOPE_VERTICAL_EXTENT,
				AutoCinematicConfig.MAX_SCOPE_VERTICAL_EXTENT,
				0.5,
				draft.upperScopeBlocks,
				val -> draft.upperScopeBlocks = (float) val,
				val -> Component.translatable(
						"autocinematic.option.upper_scope",
						String.format(Locale.ROOT, "+%.1f", val)
				)
		));

		y += ROW_HEIGHT;
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_SCOPE_VERTICAL_EXTENT,
				AutoCinematicConfig.MAX_SCOPE_VERTICAL_EXTENT,
				0.5,
				draft.lowerScopeBlocks,
				val -> draft.lowerScopeBlocks = (float) val,
				val -> Component.translatable(
						"autocinematic.option.lower_scope",
						String.format(Locale.ROOT, "-%.1f", val)
				)
		));

		y += ROW_HEIGHT;
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_RANDOM_CUT_SPEED,
				AutoCinematicConfig.MAX_RANDOM_CUT_SPEED,
				0.1,
				draft.randomCutSpeed,
				val -> draft.randomCutSpeed = (float) val,
				val -> Component.translatable(
						"autocinematic.option.cut_speed",
						String.format(Locale.ROOT, "%.1f", val)
				)
		));

		y += ROW_HEIGHT;
		addRenderableWidget(new NumericSlider(
				leftX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_RANDOM_CUT_ACCEL,
				AutoCinematicConfig.MAX_RANDOM_CUT_ACCEL,
				0.1,
				draft.randomCutAcceleration,
				val -> draft.randomCutAcceleration = (float) val,
				val -> Component.translatable(
						"autocinematic.option.cut_accel",
						String.format(Locale.ROOT, "%+.1f", val)
				)
		));

		y += ROW_HEIGHT;
		addRenderableWidget(CycleButton.<CutFocusMode>builder(
						mode -> Component.translatable(mode.translationKey()),
						draft.randomCutFocusMode
				)
				.withValues(CutFocusMode.values())
				.create(
						leftX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.cut_focus"),
						(btn, value) -> draft.randomCutFocusMode = value
				));

		// Right Column: Live Interactive 3D/Side/Top Scope Visualizer
		int visHeight = Math.clamp(footerY - startY - 5, 148, 224);
		addRenderableWidget(new CameraScopeVisualizerWidget(rightX, startY, COL_WIDTH, visHeight, draft));
	}

	private void initVisualsTab(int leftX, int rightX, int startY) {
		int y = startY;

		// Row 1: Letterbox | Letterbox Height %
		addRenderableWidget(CycleButton.onOffBuilder(draft.letterboxEnabled)
				.create(
						leftX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.letterbox_enabled"),
						(btn, value) -> draft.letterboxEnabled = value
				));

		addRenderableWidget(new NumericSlider(
				rightX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_LETTERBOX_PERCENT,
				AutoCinematicConfig.MAX_LETTERBOX_PERCENT,
				1.0,
				draft.letterboxHeightPercent,
				val -> draft.letterboxHeightPercent = (int) Math.round(val),
				val -> Component.translatable(
						"autocinematic.option.letterbox_height",
						String.valueOf((int) Math.round(val))
				)
		));

		// Row 2: Auto-Hide HUD | Cinematic FOV Offset
		y += ROW_HEIGHT;
		addRenderableWidget(CycleButton.onOffBuilder(draft.autoHideHud)
				.create(
						leftX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.auto_hide_hud"),
						(btn, value) -> draft.autoHideHud = value
				));

		addRenderableWidget(new NumericSlider(
				rightX, y, COL_WIDTH, WIDGET_HEIGHT,
				AutoCinematicConfig.MIN_FOV_OFFSET,
				AutoCinematicConfig.MAX_FOV_OFFSET,
				1.0,
				draft.cinematicFovOffset,
				val -> draft.cinematicFovOffset = (float) val,
				val -> Component.translatable(
						"autocinematic.option.fov_offset",
						String.format(Locale.ROOT, "%.0f", val)
				)
		));

		// Row 3: Subtle Hint | Instant Exit on Damage
		y += ROW_HEIGHT;
		addRenderableWidget(CycleButton.onOffBuilder(draft.showSubtleHint)
				.create(
						leftX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.show_subtle_hint"),
						(btn, value) -> draft.showSubtleHint = value
				));

		addRenderableWidget(CycleButton.onOffBuilder(draft.exitOnDamage)
				.create(
						rightX, y, COL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.exit_on_damage"),
						(btn, value) -> draft.exitOnDamage = value
				));

		// Row 4: Pause Timer in Menus
		y += ROW_HEIGHT;
		addRenderableWidget(CycleButton.onOffBuilder(draft.pauseTimerWhenScreenOpen)
				.create(
						leftX, y, TOTAL_WIDTH, WIDGET_HEIGHT,
						Component.translatable("autocinematic.option.pause_on_screen"),
						(btn, value) -> draft.pauseTimerWhenScreenOpen = value
				));
	}

	private void switchTab(Tab tab) {
		if (this.activeTab != tab) {
			this.activeTab = tab;
			rebuildWidgets();
		}
	}

	private void startLiveWorldPreview() {
		if (this.minecraft == null || this.minecraft.player == null || this.minecraft.level == null) {
			return;
		}
		this.liveWorldPreview = true;
		draft.clamp();
		AutoCinematicClient.setPreviewConfigOverride(draft);
		AutoCinematicClient.getController().enterCinematic(this.minecraft.player.getYRot(), draft, true);
		rebuildWidgets();
	}

	private void stopLiveWorldPreview() {
		if (this.liveWorldPreview) {
			this.liveWorldPreview = false;
			AutoCinematicClient.setPreviewConfigOverride(null);
			AutoCinematicClient.getController().requestSmoothExit();
		}
	}

	private void saveAndClose() {
		stopLiveWorldPreview();
		draft.clamp();
		AutoCinematicClient.getSavedConfig().copyFrom(draft);
		AutoCinematicClient.saveConfig();
		onClose();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		if (!this.liveWorldPreview) {
			super.extractBackground(graphics, mouseX, mouseY, partialTick);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		if (!this.liveWorldPreview) {
			graphics.centeredText(this.font, this.title, this.width / 2, 8, ARGB.opaque(0xFFFFFF));
		} else {
			graphics.centeredText(
					this.font,
					Component.translatable("autocinematic.screen.preview_active_banner"),
					this.width / 2,
					10,
					ARGB.color(220, 255, 230, 140)
			);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.liveWorldPreview && event.key() == 256) { // ESC returns from Live Preview back to Settings tabs
			stopLiveWorldPreview();
			rebuildWidgets();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		stopLiveWorldPreview();
		super.removed();
	}

	@Override
	public void onClose() {
		stopLiveWorldPreview();
		this.minecraft.gui.setScreen(this.parent);
	}

	private static final class NumericSlider extends AbstractSliderButton {
		private final double min;
		private final double max;
		private final double step;
		private final DoubleConsumer onChange;
		private final DoubleFunction<Component> labelFormatter;

		NumericSlider(
				int x, int y, int width, int height,
				double min, double max, double step, double current,
				DoubleConsumer onChange,
				DoubleFunction<Component> labelFormatter
		) {
			super(x, y, width, height, Component.empty(), normalize(current, min, max));
			this.min = min;
			this.max = max;
			this.step = step;
			this.onChange = onChange;
			this.labelFormatter = labelFormatter;
			updateMessage();
		}

		private static double normalize(double val, double min, double max) {
			if (max <= min) {
				return 0.0;
			}
			return Math.clamp((val - min) / (max - min), 0.0, 1.0);
		}

		private double snappedValue() {
			double raw = min + this.value * (max - min);
			if (step > 0.0) {
				raw = Math.round((raw - min) / step) * step + min;
			}
			return Math.clamp(raw, min, max);
		}

		@Override
		protected void updateMessage() {
			setMessage(labelFormatter.apply(snappedValue()));
		}

		@Override
		protected void applyValue() {
			onChange.accept(snappedValue());
		}
	}
}
