package com.custom.dynamicthirdperson.gui;

import com.custom.dynamicthirdperson.DynamicThirdPersonClient;
import com.custom.dynamicthirdperson.camera.CameraMath;
import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import com.custom.dynamicthirdperson.config.CameraMode;
import com.custom.dynamicthirdperson.config.CameraPreset;
import com.custom.dynamicthirdperson.config.CrosshairMode;
import com.custom.dynamicthirdperson.config.DynamicCameraConfig;
import com.custom.dynamicthirdperson.config.ShoulderSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;

/**
 * Layar pengaturan native Minecraft 26.3 untuk Dynamic Third Person:
 * dilengkapi Toggle ON/OFF, 4 tombol Preset instan, 2 tab kontrol rapi
 * (Kamera & Slider | Dinamis & Otomatis), serta Panel Live 3D Preview + Radar Posisi Kamera.
 */
public class DynamicCameraConfigScreen extends Screen {
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_MUTED = 0xFFB8C2D4;
    private static final int ARGB_GOLD = 0xFFFFCC44;
    private static final int ARGB_AQUA = 0xFF55EEFF;
    private static final int ARGB_GREEN = 0xFF66EE77;
    private static final int ARGB_PANEL_BG = 0xCC0D1017;
    private static final int ARGB_PANEL_BORDER = 0xFF3A4458;
    private static final int ARGB_RADAR_BG = 0xDD141A26;
    private static final int ARGB_RADAR_GRID = 0x553A4B68;

    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_AQUA = 0x55FFFF;

    private enum ConfigTab {
        CAMERA_SLIDERS("screen.dynamicthirdperson.tab.camera"),
        DYNAMIC_FEATURES("screen.dynamicthirdperson.tab.dynamic"),
        RPG_AND_AUTO("screen.dynamicthirdperson.tab.rpg_auto");

        private final String translationKey;

        ConfigTab(String translationKey) {
            this.translationKey = translationKey;
        }
    }

    private final Screen parent;
    private final DynamicCameraConfig config;
    private ConfigTab activeTab = ConfigTab.CAMERA_SLIDERS;

    private int previewX;
    private int previewY;
    private int previewW;
    private int previewH;

    private final Map<CameraPreset, Button> presetButtons = new EnumMap<>(CameraPreset.class);

    public DynamicCameraConfigScreen(Screen parent) {
        super(Component.translatable("screen.dynamicthirdperson.title"));
        this.parent = parent;
        this.config = DynamicThirdPersonClient.getConfig();
    }

    @Override
    protected void init() {
        super.init();
        this.presetButtons.clear();

        int totalWidth = Math.min(this.width - 16, 460);
        int startX = (this.width - totalWidth) / 2;

        boolean sideBySide = totalWidth >= 350;
        int panelGap = 10;
        this.previewW = sideBySide ? Math.min(152, totalWidth / 3) : 0;
        int controlsW = sideBySide ? (totalWidth - this.previewW - panelGap) : totalWidth;

        int colGap = 6;
        int halfW = (controlsW - colGap) / 2;
        int col0X = startX;
        int col1X = startX + halfW + colGap;

        int topY = 20;
        int rowPitch = 21;

        this.previewX = startX + controlsW + panelGap;
        this.previewY = topY;
        this.previewH = rowPitch * 9 - 1;

        // Row 0: Master Mod ON/OFF + Camera Mode
        addOnOffButton(col0X, topY, halfW, "option.dynamicthirdperson.enabled", config.enabled, val -> {
            config.enabled = val;
            if (!val) {
                DynamicCameraController.getInstance().resetState();
            }
            config.save();
        });

        this.addRenderableWidget(
            CycleButton.builder(CameraMode::getDisplayName, config.cameraMode)
                .withValues(CameraMode.values())
                .create(
                    col1X, topY, halfW, 20,
                    Component.translatable("option.dynamicthirdperson.camera_mode"),
                    (btn, val) -> {
                        config.cameraMode = val;
                        config.syncPresetFromValues();
                        config.save();
                        refreshPresetButtonStates();
                    }
                )
        );

        // Row 1: 4 tombol Preset 1-klik (Over-Shoulder | Action RPG | Cinematic | Vanilla+)
        CameraPreset[] selectable = CameraPreset.SELECTABLE;
        int pGap = 4;
        int pCount = selectable.length;
        int pBaseW = (controlsW - pGap * (pCount - 1)) / pCount;
        int pExtra = (controlsW - pGap * (pCount - 1)) % pCount;
        int cursorX = col0X;
        for (int i = 0; i < pCount; i++) {
            CameraPreset preset = selectable[i];
            int btnW = pBaseW + (i < pExtra ? 1 : 0);
            Button btn = Button.builder(
                buildPresetButtonLabel(preset, config.preset == preset),
                clicked -> selectPreset(preset)
            ).bounds(cursorX, topY + rowPitch, btnW, 20).build();
            btn.active = (config.preset != preset);
            this.addRenderableWidget(btn);
            this.presetButtons.put(preset, btn);
            cursorX += btnW + pGap;
        }

        // Row 2: 3 Tab Selector (Kamera | Dinamis | RPG & Auto)
        ConfigTab[] tabs = ConfigTab.values();
        int tGap = 4;
        int tCount = tabs.length;
        int tBaseW = (controlsW - tGap * (tCount - 1)) / tCount;
        int tExtra = (controlsW - tGap * (tCount - 1)) % tCount;
        int tabCursorX = col0X;
        for (int i = 0; i < tCount; i++) {
            ConfigTab tab = tabs[i];
            int btnW = tBaseW + (i < tExtra ? 1 : 0);
            Button tabBtn = Button.builder(
                buildTabLabel(tab.translationKey, activeTab == tab),
                btn -> {
                    activeTab = tab;
                    this.rebuildWidgets();
                }
            ).bounds(tabCursorX, topY + rowPitch * 2, btnW, 20).build();
            tabBtn.active = (activeTab != tab);
            this.addRenderableWidget(tabBtn);
            tabCursorX += btnW + tGap;
        }

        switch (activeTab) {
            case CAMERA_SLIDERS -> buildCameraSlidersTab(col0X, col1X, controlsW, halfW, topY, rowPitch);
            case DYNAMIC_FEATURES -> buildDynamicFeaturesTab(col0X, col1X, controlsW, halfW, topY, rowPitch);
            case RPG_AND_AUTO -> buildRpgAndAutoTab(col0X, controlsW, topY, rowPitch);
        }

        // Footer: Reset Default + Done
        int footerY = Math.min(this.height - 22, topY + rowPitch * 9 + 4);
        int resetW = Math.min(130, (totalWidth - 8) / 2);
        int doneW = Math.min(180, totalWidth - resetW - 8);
        int footerStartX = (this.width - (resetW + 8 + doneW)) / 2;

        this.addRenderableWidget(
            Button.builder(
                Component.translatable("option.dynamicthirdperson.reset").withStyle(s -> s.withColor(COLOR_RED)),
                btn -> {
                    config.resetToDefaults();
                    config.save();
                    this.rebuildWidgets();
                }
            ).bounds(footerStartX, footerY, resetW, 20).build()
        );

        this.addRenderableWidget(
            Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                .bounds(footerStartX + resetW + 8, footerY, doneW, 20)
                .build()
        );
    }

    private void buildCameraSlidersTab(
        int col0X,
        int col1X,
        int controlsW,
        int halfW,
        int topY,
        int rowPitch
    ) {
        // Row 3: Shoulder Side + Crosshair Mode
        this.addRenderableWidget(
            CycleButton.builder(ShoulderSide::getDisplayName, config.shoulderSide)
                .withValues(ShoulderSide.values())
                .create(
                    col0X, topY + rowPitch * 3, halfW, 20,
                    Component.translatable("option.dynamicthirdperson.shoulder_side"),
                    (btn, val) -> {
                        config.shoulderSide = val;
                        onCoreSliderChanged();
                    }
                )
        );

        this.addRenderableWidget(
            CycleButton.builder(CrosshairMode::getDisplayName, config.crosshairMode)
                .withValues(CrosshairMode.values())
                .create(
                    col1X, topY + rowPitch * 3, halfW, 20,
                    Component.translatable("option.dynamicthirdperson.crosshair_mode"),
                    (btn, val) -> {
                        config.crosshairMode = val;
                        config.save();
                    }
                )
        );

        // Row 4: Camera Distance Slider
        this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 4, controlsW, 20,
            DynamicCameraConfig.MIN_DISTANCE, DynamicCameraConfig.MAX_DISTANCE, config.cameraDistance, 0.05f,
            v -> Component.translatable("option.dynamicthirdperson.distance", formatFloat(v, "%.2fm")),
            v -> {
                config.cameraDistance = (float) v;
                onCoreSliderChanged();
            }
        ));

        // Row 5: Shoulder Offset X Slider
        this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 5, controlsW, 20,
            DynamicCameraConfig.MIN_SHOULDER_OFFSET, DynamicCameraConfig.MAX_SHOULDER_OFFSET, config.shoulderOffsetAmount, 0.05f,
            v -> Component.translatable("option.dynamicthirdperson.shoulder_offset", formatFloat(v, "%.2fm")),
            v -> {
                config.shoulderOffsetAmount = (float) v;
                onCoreSliderChanged();
            }
        ));

        // Row 6: Vertical Offset Y Slider
        this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 6, controlsW, 20,
            DynamicCameraConfig.MIN_VERTICAL_OFFSET, DynamicCameraConfig.MAX_VERTICAL_OFFSET, config.verticalOffsetY, 0.02f,
            v -> Component.translatable("option.dynamicthirdperson.vertical_offset", formatSigned(v, "m")),
            v -> {
                config.verticalOffsetY = (float) v;
                onCoreSliderChanged();
            }
        ));

        // Row 7: Pitch Tilt Slider
        this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 7, controlsW, 20,
            DynamicCameraConfig.MIN_PITCH_OFFSET, DynamicCameraConfig.MAX_PITCH_OFFSET, config.pitchOffset, 0.5f,
            v -> Component.translatable("option.dynamicthirdperson.pitch_offset", formatSignedDeg(v)),
            v -> {
                config.pitchOffset = (float) v;
                onCoreSliderChanged();
            }
        ));

        // Row 8: Camera Smoothness Slider
        this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 8, controlsW, 20,
            DynamicCameraConfig.MIN_SMOOTHNESS, DynamicCameraConfig.MAX_SMOOTHNESS, config.cameraSmoothness, 0.01f,
            v -> Component.translatable("option.dynamicthirdperson.smoothness", String.format(Locale.ROOT, "%d%%", Math.round(v * 100.0))),
            v -> {
                config.cameraSmoothness = (float) v;
                onCoreSliderChanged();
            }
        ));
    }

    private void buildDynamicFeaturesTab(
        int col0X,
        int col1X,
        int controlsW,
        int halfW,
        int topY,
        int rowPitch
    ) {
        // Row 3: Dynamic Aim Zoom Toggle + Multiplier Slider
        addOnOffButton(col0X, topY + rowPitch * 3, halfW, "option.dynamicthirdperson.aim_zoom", config.dynamicAimZoom, val -> {
            config.dynamicAimZoom = val;
            config.save();
        });
        this.addRenderableWidget(new FloatSliderButton(
            col1X, topY + rowPitch * 3, halfW, 20,
            DynamicCameraConfig.MIN_AIM_MULTIPLIER, DynamicCameraConfig.MAX_AIM_MULTIPLIER, config.aimZoomMultiplier, 0.05f,
            v -> Component.translatable("option.dynamicthirdperson.aim_mult", String.format(Locale.ROOT, "%d%%", Math.round(v * 100.0))),
            v -> {
                config.aimZoomMultiplier = (float) v;
                config.save();
            }
        ));

        // Row 4: Speed Pullback Toggle + Bonus Slider
        addOnOffButton(col0X, topY + rowPitch * 4, halfW, "option.dynamicthirdperson.speed_pullback", config.dynamicSpeedPullback, val -> {
            config.dynamicSpeedPullback = val;
            config.save();
        });
        this.addRenderableWidget(new FloatSliderButton(
            col1X, topY + rowPitch * 4, halfW, 20,
            DynamicCameraConfig.MIN_SPEED_BONUS, DynamicCameraConfig.MAX_SPEED_BONUS, config.speedPullbackBonus, 0.05f,
            v -> Component.translatable("option.dynamicthirdperson.speed_bonus", formatFloat(v, "+%.2fm")),
            v -> {
                config.speedPullbackBonus = (float) v;
                config.save();
            }
        ));

        // Row 5: Close-Wall Player Fade Toggle + Fade Start Distance Slider
        addOnOffButton(col0X, topY + rowPitch * 5, halfW, "option.dynamicthirdperson.player_fade", config.playerFadeWhenClose, val -> {
            config.playerFadeWhenClose = val;
            config.save();
        });
        this.addRenderableWidget(new FloatSliderButton(
            col1X, topY + rowPitch * 5, halfW, 20,
            DynamicCameraConfig.MIN_FADE_START, DynamicCameraConfig.MAX_FADE_START, config.fadeStartDistance, 0.05f,
            v -> Component.translatable("option.dynamicthirdperson.fade_dist", formatFloat(v, "%.2fm")),
            v -> {
                config.fadeStartDistance = (float) v;
                config.save();
            }
        ));

        // Row 6: Hide Crosshair in Front View + Overlay Status Notice
        addOnOffButton(col0X, topY + rowPitch * 6, halfW, "option.dynamicthirdperson.hide_front_crosshair", config.hideCrosshairInFrontView, val -> {
            config.hideCrosshairInFrontView = val;
            config.save();
        });
        addOnOffButton(col1X, topY + rowPitch * 6, halfW, "option.dynamicthirdperson.toggle_notice", config.showToggleNotice, val -> {
            config.showToggleNotice = val;
            config.save();
        });
    }

    private void buildRpgAndAutoTab(
        int col0X,
        int controlsW,
        int topY,
        int rowPitch
    ) {
        // Row 3: RPG Level Head on Walk
        addOnOffButton(col0X, topY + rowPitch * 3, controlsW, "option.dynamicthirdperson.rpg_level_head", config.rpgLevelHeadOnWalk, val -> {
            config.rpgLevelHeadOnWalk = val;
            config.save();
        });

        // Row 4: 360° RPG Mode While Flying Elytra
        addOnOffButton(col0X, topY + rowPitch * 4, controlsW, "option.dynamicthirdperson.rpg_elytra", config.rpgAllowDuringElytra, val -> {
            config.rpgAllowDuringElytra = val;
            config.save();
        });

        // Row 5: Auto Third Person on Mount
        addOnOffButton(col0X, topY + rowPitch * 5, controlsW, "option.dynamicthirdperson.auto_mount", config.autoThirdPersonOnMount, val -> {
            config.autoThirdPersonOnMount = val;
            config.save();
        });

        // Row 6: Auto Third Person on Elytra
        addOnOffButton(col0X, topY + rowPitch * 6, controlsW, "option.dynamicthirdperson.auto_elytra", config.autoThirdPersonOnElytra, val -> {
            config.autoThirdPersonOnElytra = val;
            config.save();
        });

        // Row 7: Auto First Person in Tight Space
        addOnOffButton(col0X, topY + rowPitch * 7, controlsW, "option.dynamicthirdperson.auto_tight", config.autoFirstPersonInTightSpace, val -> {
            config.autoFirstPersonInTightSpace = val;
            config.save();
        });
    }

    private void selectPreset(CameraPreset preset) {
        config.applyPreset(preset);
        config.save();
        this.rebuildWidgets();
    }

    private void onCoreSliderChanged() {
        config.syncPresetFromValues();
        config.save();
        refreshPresetButtonStates();
    }

    private void refreshPresetButtonStates() {
        for (Map.Entry<CameraPreset, Button> entry : this.presetButtons.entrySet()) {
            CameraPreset preset = entry.getKey();
            Button btn = entry.getValue();
            boolean selected = (config.preset == preset);
            btn.setMessage(buildPresetButtonLabel(preset, selected));
            btn.active = !selected;
        }
    }

    private static Component buildPresetButtonLabel(CameraPreset preset, boolean selected) {
        if (selected) {
            return Component.literal("[")
                .append(preset.getShortDisplayName())
                .append(Component.literal("]"))
                .withStyle(s -> s.withColor(COLOR_GOLD));
        }
        return preset.getShortDisplayName();
    }

    private static Component buildTabLabel(String key, boolean active) {
        Component base = Component.translatable(key);
        if (active) {
            return Component.literal("▸ ")
                .append(base)
                .withStyle(s -> s.withColor(COLOR_AQUA));
        }
        return base;
    }

    private void addOnOffButton(
        int x,
        int y,
        int width,
        String translationKey,
        boolean initialValue,
        Consumer<Boolean> onChange
    ) {
        this.addRenderableWidget(
            CycleButton.builder(
                    (Boolean val) -> Component.literal(val ? "ON" : "OFF")
                        .withStyle(s -> s.withColor(val ? COLOR_GREEN : COLOR_RED)),
                    initialValue
                )
                .withValues(Boolean.TRUE, Boolean.FALSE)
                .create(
                    x, y, width, 20,
                    Component.translatable(translationKey),
                    (btn, val) -> onChange.accept(val)
                )
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        int titleX = (this.width - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, 6, ARGB_WHITE, true);

        if (this.previewW > 0) {
            drawPreviewAndRadarPanel(graphics, mouseX, mouseY);
        }
    }

    private void drawPreviewAndRadarPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x0 = this.previewX;
        int y0 = this.previewY;
        int x1 = x0 + this.previewW;
        int y1 = y0 + this.previewH;

        // Background + Border Panel
        graphics.fill(x0, y0, x1, y1, ARGB_PANEL_BG);
        graphics.fill(x0, y0, x1, y0 + 1, ARGB_PANEL_BORDER);
        graphics.fill(x0, y1 - 1, x1, y1, ARGB_PANEL_BORDER);
        graphics.fill(x0, y0, x0 + 1, y1, ARGB_PANEL_BORDER);
        graphics.fill(x1 - 1, y0, x1, y1, ARGB_PANEL_BORDER);

        Component header = Component.translatable("screen.dynamicthirdperson.preview_title")
            .withStyle(s -> s.withColor(COLOR_GOLD));
        int headerX = x0 + (this.previewW - this.font.width(header)) / 2;
        graphics.text(this.font, header, headerX, y0 + 4, ARGB_WHITE, true);

        Component activeStatus = config.enabled
            ? config.preset.getDisplayName()
            : Component.literal("Vanilla (OFF)");
        int statusX = x0 + (this.previewW - this.font.width(activeStatus)) / 2;
        graphics.text(this.font, activeStatus, statusX, y0 + 15, config.enabled ? ARGB_GREEN : ARGB_MUTED, false);

        // Area atas panel: Live 3D Player Character (jika di dalam world)
        int radarHeight = 68;
        int charBottomY = y1 - radarHeight - 6;

        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.level != null && charBottomY > y0 + 42) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(
                graphics,
                x0 + 6,
                y0 + 25,
                x1 - 6,
                charBottomY,
                34,
                0.0625f,
                (float) mouseX,
                (float) mouseY,
                client.player
            );
        } else if (charBottomY > y0 + 42) {
            Component hint = Component.translatable("screen.dynamicthirdperson.preview_hint");
            int hx = x0 + (this.previewW - this.font.width(hint)) / 2;
            graphics.text(this.font, hint, hx, (y0 + 25 + charBottomY) / 2 - 4, ARGB_MUTED, false);
        }

        // Area bawah panel: Mini Top-Down Camera Offset Radar
        int rx0 = x0 + 8;
        int rx1 = x1 - 8;
        int ry0 = y1 - radarHeight - 2;
        int ry1 = y1 - 16;
        int rw = rx1 - rx0;
        int rh = ry1 - ry0;

        graphics.fill(rx0, ry0, rx1, ry1, ARGB_RADAR_BG);
        graphics.fill(rx0, ry0, rx1, ry0 + 1, ARGB_PANEL_BORDER);
        graphics.fill(rx0, ry1 - 1, rx1, ry1, ARGB_PANEL_BORDER);
        graphics.fill(rx0, ry0, rx0 + 1, ry1, ARGB_PANEL_BORDER);
        graphics.fill(rx1 - 1, ry0, rx1, ry1, ARGB_PANEL_BORDER);

        int playerDotX = rx0 + rw / 2;
        int playerDotY = ry0 + 12;

        // Garis sumbu tengah pandang
        graphics.fill(playerDotX, ry0 + 2, playerDotX + 1, ry1 - 2, ARGB_RADAR_GRID);
        graphics.fill(rx0 + 2, playerDotY, rx1 - 2, playerDotY + 1, ARGB_RADAR_GRID);

        float effShoulderX = config.enabled
            ? CameraMath.computeEffectiveShoulderX(config.shoulderOffsetAmount, config.shoulderSide, false)
            : 0.0f;
        float effDist = config.enabled ? config.cameraDistance : 4.0f;

        int maxOffsetPx = (rw / 2) - 8;
        int camDotX = playerDotX + Math.round((effShoulderX / DynamicCameraConfig.MAX_SHOULDER_OFFSET) * maxOffsetPx);
        float distNorm = (effDist - DynamicCameraConfig.MIN_DISTANCE)
            / (DynamicCameraConfig.MAX_DISTANCE - DynamicCameraConfig.MIN_DISTANCE);
        int camDotY = playerDotY + 6 + Math.round(CameraMath.clamp(distNorm, 0.0f, 1.0f) * (rh - 24));

        // Titik kepala player (hijau) & titik kamera (emas/aqua)
        graphics.fill(playerDotX - 3, playerDotY - 3, playerDotX + 4, playerDotY + 4, ARGB_GREEN);
        graphics.fill(camDotX - 3, camDotY - 3, camDotX + 4, camDotY + 4, config.enabled ? ARGB_AQUA : ARGB_MUTED);

        String readout = String.format(
            Locale.ROOT,
            "D:%.1fm X:%+.2f Y:%+.2f",
            effDist,
            effShoulderX,
            config.enabled ? config.verticalOffsetY : 0.0f
        );
        int roX = x0 + (this.previewW - this.font.width(readout)) / 2;
        graphics.text(this.font, readout, roX, y1 - 12, ARGB_GOLD, false);
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    private static String formatFloat(double value, String pattern) {
        return String.format(Locale.ROOT, pattern, value);
    }

    private static String formatSigned(double value, String unit) {
        return String.format(Locale.ROOT, "%+.2f%s", value, unit);
    }

    private static String formatSignedDeg(double value) {
        return String.format(Locale.ROOT, "%+.1f°", value);
    }

    private static final class FloatSliderButton extends AbstractSliderButton {
        private final float min;
        private final float max;
        private final float step;
        private final Function<Double, Component> labelFormatter;
        private final DoubleConsumer onChange;

        FloatSliderButton(
            int x,
            int y,
            int width,
            int height,
            float min,
            float max,
            float initial,
            float step,
            Function<Double, Component> labelFormatter,
            DoubleConsumer onChange
        ) {
            super(x, y, width, height, labelFormatter.apply((double) initial), toRatio(initial, min, max));
            this.min = min;
            this.max = max;
            this.step = step;
            this.labelFormatter = labelFormatter;
            this.onChange = onChange;
        }

        private static double toRatio(float value, float min, float max) {
            if (max <= min) {
                return 0.0;
            }
            return Math.max(0.0, Math.min(1.0, (double) (value - min) / (double) (max - min)));
        }

        private double snappedValue() {
            double raw = min + this.value * (max - min);
            if (step > 0.0f) {
                raw = Math.round(raw / step) * step;
            }
            raw = Math.max(min, Math.min(max, raw));
            return Math.round(raw * 100.0) / 100.0;
        }

        @Override
        protected void updateMessage() {
            this.setMessage(labelFormatter.apply(snappedValue()));
        }

        @Override
        protected void applyValue() {
            onChange.accept(snappedValue());
        }
    }
}
