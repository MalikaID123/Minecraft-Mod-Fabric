package com.custom.keyboardmacro.gui;

import com.custom.keyboardmacro.KeyboardMacroClient;
import com.custom.keyboardmacro.config.KeyboardMacroConfig;
import com.custom.keyboardmacro.config.MacroExecutionMode;
import com.custom.keyboardmacro.config.MacroPreset;
import com.custom.keyboardmacro.config.MacroStep;
import com.custom.keyboardmacro.engine.MacroController;
import com.custom.keyboardmacro.engine.MinecraftInputSink;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * Layar Mod Settings native Minecraft 26.3 untuk mod Keyboard Macro.
 * Mendukung manajemen banyak preset, nama preset, 1-klik key capture (keyboard & mouse),
 * hingga 6 langkah key macro per preset dengan pengaturan jeda (ms) & durasi tahan (ms),
 * mode eksekusi (Once / Hold Repeat / Toggle Loop), deteksi konflik trigger, dan live timeline preview.
 */
public class KeyboardMacroConfigScreen extends Screen {
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_MUTED = 0xFFB8C2D4;
    private static final int ARGB_DIM = 0xFF7D879A;
    private static final int ARGB_GOLD = 0xFFFFCC44;
    private static final int ARGB_AQUA = 0xFF55EEFF;
    private static final int ARGB_GREEN = 0xFF66EE77;
    private static final int ARGB_RED = 0xFFFF6666;
    private static final int ARGB_PANEL_BG = 0xCC0D1119;
    private static final int ARGB_PANEL_BORDER = 0xFF3A465C;
    private static final int ARGB_CARD_BG = 0xBB151C2A;
    private static final int ARGB_CARD_HOVER = 0xDD1F2A3E;
    private static final int ARGB_CARD_SELECTED = 0xEE1F314A;
    private static final int ARGB_CARD_SELECTED_BORDER = 0xFF55DDFF;
    private static final int ARGB_CAPTURE_BG = 0xDD382A0A;

    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_GOLD = 0xFFCC44;
    private static final int COLOR_AQUA = 0x55FFFF;
    private static final int COLOR_GRAY = 0xAAAAAA;

    private enum CaptureKind {
        NONE,
        TRIGGER,
        STEP_KEY
    }

    private final Screen parent;
    private final KeyboardMacroConfig config;

    private int selectedPresetIndex = 0;
    private int presetScrollOffset = 0;

    private CaptureKind captureKind = CaptureKind.NONE;
    private int captureStepIndex = -1;

    // Geometri panel untuk render & hit-test daftar preset
    private int sidebarX;
    private int sidebarY;
    private int sidebarW;
    private int sidebarH;
    private int listTopY;
    private int listBottomY;
    private int listRowHeight;
    private int visiblePresetSlots;

    private int editorX;
    private int editorY;
    private int editorW;
    private int editorH;

    // Posisi header kolom & baris langkah (untuk label teks di extractRenderState)
    private int colHeaderY;
    private int colNumX;
    private int colOnX;
    private int colKeyX;
    private int colDelayX;
    private int colHoldX;
    private int stepStartY;
    private int stepRowPitch;
    private int previewBoxY;
    private int previewBoxH;
    private boolean compactLayout;

    private EditBox presetNameBox;

    public KeyboardMacroConfigScreen(Screen parent) {
        super(Component.translatable("screen.keyboardmacro.title"));
        this.parent = parent;
        this.config = KeyboardMacroClient.getConfig();
    }

    @Override
    protected void init() {
        super.init();
        clampSelection();

        this.compactLayout = this.height < 276;
        int btnH = compactLayout ? 17 : 19;
        int gap = 4;

        int totalW = Math.min(this.width - 12, 540);
        int startX = (this.width - totalW) / 2;

        // Global Controls Bar (y = 16)
        int globalY = compactLayout ? 15 : 18;
        int globalBtnCount = 5;
        int globalBaseW = (totalW - gap * (globalBtnCount - 1)) / globalBtnCount;
        int globalExtra = (totalW - gap * (globalBtnCount - 1)) % globalBtnCount;
        int gx = startX;

        gx = addGlobalToggleButton(gx, globalY, globalBaseW + (0 < globalExtra ? 1 : 0), btnH,
            "option.keyboardmacro.enabled", config.enabled, val -> {
                config.enabled = val;
                if (!val) {
                    MacroController.getInstance().stopAllMacros(false);
                }
                config.save();
            }) + gap;

        gx = addGlobalToggleButton(gx, globalY, globalBaseW + (1 < globalExtra ? 1 : 0), btnH,
            "option.keyboardmacro.hud", config.showHudIndicator, val -> {
                config.showHudIndicator = val;
                config.save();
            }) + gap;

        gx = addGlobalToggleButton(gx, globalY, globalBaseW + (2 < globalExtra ? 1 : 0), btnH,
            "option.keyboardmacro.auto_stop_gui", config.stopOnScreenOpen, val -> {
                config.stopOnScreenOpen = val;
                config.save();
            }) + gap;

        gx = addGlobalToggleButton(gx, globalY, globalBaseW + (3 < globalExtra ? 1 : 0), btnH,
            "option.keyboardmacro.notice", config.showOverlayNotice, val -> {
                config.showOverlayNotice = val;
                config.save();
            }) + gap;

        addGlobalToggleButton(gx, globalY, globalBaseW + (4 < globalExtra ? 1 : 0), btnH,
            "option.keyboardmacro.concurrent", config.allowConcurrentPresets, val -> {
                config.allowConcurrentPresets = val;
                config.save();
            });

        // Main 2-column area
        int panelTop = globalY + btnH + (compactLayout ? 3 : 5);
        int footerH = btnH;
        int footerY = this.height - footerH - 3;
        int panelBottom = footerY - (compactLayout ? 3 : 5);
        int panelH = Math.max(120, panelBottom - panelTop);

        int panelGap = 6;
        this.sidebarW = Math.max(108, Math.min(148, (totalW * 28) / 100));
        this.editorW = totalW - this.sidebarW - panelGap;

        this.sidebarX = startX;
        this.sidebarY = panelTop;
        this.sidebarH = panelH;

        this.editorX = this.sidebarX + this.sidebarW + panelGap;
        this.editorY = panelTop;
        this.editorH = panelH;

        buildSidebarControls(btnH);
        buildEditorControls(btnH);
        buildFooterControls(startX, totalW, footerY, footerH);
    }

    private int addGlobalToggleButton(
        int x,
        int y,
        int width,
        int height,
        String translationKey,
        boolean value,
        java.util.function.Consumer<Boolean> onToggle
    ) {
        this.addRenderableWidget(
            Button.builder(buildToggleLabel(translationKey, value), btn -> {
                boolean next = !value;
                onToggle.accept(next);
                this.rebuildWidgets();
            }).bounds(x, y, width, height).build()
        );
        return x + width;
    }

    private void buildSidebarControls(int btnH) {
        int pad = 4;
        int innerX = this.sidebarX + pad;
        int innerW = this.sidebarW - pad * 2;
        int actionRowY = this.sidebarY + this.sidebarH - btnH - pad;

        // Area daftar preset
        this.listTopY = this.sidebarY + 15;
        this.listBottomY = actionRowY - 3;
        this.listRowHeight = compactLayout ? 20 : 22;
        int availableH = Math.max(this.listRowHeight, this.listBottomY - this.listTopY);
        this.visiblePresetSlots = Math.max(1, availableH / this.listRowHeight);
        clampScrollOffset();

        // Tombol scroll ▲ / ▼ kecil di kanan header jika daftar melebihi area
        if (config.presets.size() > this.visiblePresetSlots) {
            int arrowW = 14;
            Button upBtn = Button.builder(Component.literal("▲"), btn -> {
                if (presetScrollOffset > 0) {
                    presetScrollOffset--;
                    this.rebuildWidgets();
                }
            }).bounds(this.sidebarX + this.sidebarW - pad - arrowW * 2 - 2, this.sidebarY + 2, arrowW, 12).build();
            upBtn.active = presetScrollOffset > 0;
            this.addRenderableWidget(upBtn);

            Button downBtn = Button.builder(Component.literal("▼"), btn -> {
                int maxOff = Math.max(0, config.presets.size() - visiblePresetSlots);
                if (presetScrollOffset < maxOff) {
                    presetScrollOffset++;
                    this.rebuildWidgets();
                }
            }).bounds(this.sidebarX + this.sidebarW - pad - arrowW, this.sidebarY + 2, arrowW, 12).build();
            downBtn.active = presetScrollOffset < Math.max(0, config.presets.size() - visiblePresetSlots);
            this.addRenderableWidget(downBtn);
        }

        // Baris tombol aksi sidebar: [+ Baru] [Dupl] [Hapus]
        int gap = 2;
        int b1W = (innerW - gap * 2) * 38 / 100;
        int b2W = (innerW - gap * 2) * 30 / 100;
        int b3W = innerW - gap * 2 - b1W - b2W;

        Button newBtn = Button.builder(
            Component.translatable("button.keyboardmacro.new_preset").withStyle(s -> s.withColor(COLOR_GREEN)),
            btn -> {
                cancelCapture();
                MacroPreset created = config.addNewPreset();
                if (created != null) {
                    selectedPresetIndex = config.presets.size() - 1;
                    ensureSelectedVisible();
                    config.save();
                    this.rebuildWidgets();
                }
            }
        ).bounds(innerX, actionRowY, b1W, btnH).build();
        newBtn.active = config.presets.size() < KeyboardMacroConfig.MAX_PRESETS;
        this.addRenderableWidget(newBtn);

        MacroPreset selected = getSelectedPreset();
        Button dupBtn = Button.builder(
            Component.translatable("button.keyboardmacro.duplicate_preset"),
            btn -> {
                cancelCapture();
                MacroPreset cur = getSelectedPreset();
                if (cur != null) {
                    MacroPreset clone = config.duplicatePreset(cur);
                    if (clone != null) {
                        selectedPresetIndex = config.presets.size() - 1;
                        ensureSelectedVisible();
                        config.save();
                        this.rebuildWidgets();
                    }
                }
            }
        ).bounds(innerX + b1W + gap, actionRowY, b2W, btnH).build();
        dupBtn.active = selected != null && config.presets.size() < KeyboardMacroConfig.MAX_PRESETS;
        this.addRenderableWidget(dupBtn);

        Button delBtn = Button.builder(
            Component.translatable("button.keyboardmacro.delete_preset").withStyle(s -> s.withColor(COLOR_RED)),
            btn -> {
                cancelCapture();
                MacroPreset cur = getSelectedPreset();
                if (cur != null) {
                    config.deletePreset(cur);
                    clampSelection();
                    ensureSelectedVisible();
                    config.save();
                    this.rebuildWidgets();
                }
            }
        ).bounds(innerX + b1W + gap + b2W + gap, actionRowY, b3W, btnH).build();
        delBtn.active = selected != null;
        this.addRenderableWidget(delBtn);
    }

    private void buildEditorControls(int btnH) {
        MacroPreset preset = getSelectedPreset();
        this.presetNameBox = null;
        if (preset == null) {
            return;
        }
        preset.sanitize();

        int pad = 5;
        int innerX = this.editorX + pad;
        int innerW = this.editorW - pad * 2;
        int rowGap = compactLayout ? 2 : 3;

        // Row 1: Nama Preset (EditBox) + Toggle Preset ON/OFF
        int row1Y = this.editorY + pad;
        int enabledW = Math.min(82, innerW / 3);
        int nameW = innerW - enabledW - 4;

        this.presetNameBox = new EditBox(
            this.font,
            innerX,
            row1Y,
            nameW,
            btnH,
            Component.translatable("option.keyboardmacro.preset_name")
        );
        this.presetNameBox.setMaxLength(MacroPreset.MAX_NAME_LENGTH);
        this.presetNameBox.setValue(preset.name);
        this.presetNameBox.setHint(Component.translatable("option.keyboardmacro.preset_name"));
        this.presetNameBox.setResponder(text -> {
            if (!text.isBlank()) {
                preset.name = text.trim();
                config.save();
            }
        });
        this.addRenderableWidget(this.presetNameBox);

        this.addRenderableWidget(
            Button.builder(
                buildToggleLabel("option.keyboardmacro.preset_enabled", preset.enabled),
                btn -> {
                    cancelCapture();
                    preset.enabled = !preset.enabled;
                    config.save();
                    this.rebuildWidgets();
                }
            ).bounds(innerX + nameW + 4, row1Y, enabledW, btnH).build()
        );

        // Row 2: Key Trigger Capture + Clear [X] + Mode + Block Original (+ Loop Interval ms jika repeating)
        int row2Y = row1Y + btnH + rowGap;
        boolean repeating = preset.executionMode.isRepeating();
        int clearW = 16;
        int modeW = repeating ? 64 : 74;
        int blockW = repeating ? 58 : 70;
        int loopW = repeating ? 42 : 0;
        int fixedUsed = clearW + modeW + blockW + loopW + (repeating ? 12 : 9);
        int triggerW = Math.max(66, innerW - fixedUsed);

        boolean capturingTrigger = (captureKind == CaptureKind.TRIGGER);
        Component triggerLabel = capturingTrigger
            ? Component.translatable("button.keyboardmacro.capture_waiting").withStyle(s -> s.withColor(COLOR_GOLD))
            : Component.empty()
                .append(Component.translatable("option.keyboardmacro.trigger_key").withStyle(s -> s.withColor(COLOR_GRAY)))
                .append(Component.literal(": "))
                .append(MinecraftInputSink.formatKeyDisplay(preset.triggerKeyName).copy()
                    .withStyle(s -> s.withColor(preset.hasTrigger() ? COLOR_AQUA : COLOR_GRAY)));

        Button triggerBtn = Button.builder(triggerLabel, btn -> beginCapture(CaptureKind.TRIGGER, -1))
            .bounds(innerX, row2Y, triggerW, btnH)
            .tooltip(Tooltip.create(Component.translatable("tooltip.keyboardmacro.trigger_capture")))
            .build();
        this.addRenderableWidget(triggerBtn);

        int cx = innerX + triggerW + 3;
        Button clearTriggerBtn = Button.builder(
            Component.literal("×").withStyle(s -> s.withColor(COLOR_RED)),
            btn -> {
                cancelCapture();
                preset.clearTrigger();
                config.save();
                this.rebuildWidgets();
            }
        ).bounds(cx, row2Y, clearW, btnH).build();
        clearTriggerBtn.active = preset.hasTrigger();
        this.addRenderableWidget(clearTriggerBtn);

        cx += clearW + 3;
        Button modeBtn = Button.builder(
            preset.executionMode.getShortDisplayName().copy().withStyle(s -> s.withColor(COLOR_GOLD)),
            btn -> {
                cancelCapture();
                MacroExecutionMode[] modes = MacroExecutionMode.values();
                preset.executionMode = modes[(preset.executionMode.ordinal() + 1) % modes.length];
                config.save();
                this.rebuildWidgets();
            }
        ).bounds(cx, row2Y, modeW, btnH).build();
        this.addRenderableWidget(modeBtn);

        cx += modeW + 3;
        Button blockBtn = Button.builder(
            Component.empty()
                .append(Component.literal("Blk:"))
                .append(Component.literal(preset.consumeTriggerInput ? "ON" : "OFF")
                    .withStyle(s -> s.withColor(preset.consumeTriggerInput ? COLOR_GREEN : COLOR_RED))),
            btn -> {
                cancelCapture();
                preset.consumeTriggerInput = !preset.consumeTriggerInput;
                config.save();
                this.rebuildWidgets();
            }
        ).bounds(cx, row2Y, blockW, btnH)
            .tooltip(Tooltip.create(Component.translatable("tooltip.keyboardmacro.block_trigger")))
            .build();
        this.addRenderableWidget(blockBtn);

        if (repeating) {
            cx += blockW + 3;
            NumericEditBox loopBox = new NumericEditBox(
                this.font,
                cx,
                row2Y,
                loopW,
                btnH,
                Component.translatable("option.keyboardmacro.loop_interval"),
                preset.loopIntervalMs,
                MacroPreset.MAX_LOOP_INTERVAL_MS,
                val -> {
                    preset.loopIntervalMs = val;
                    config.save();
                }
            );
            loopBox.setTooltip(Tooltip.create(Component.translatable("tooltip.keyboardmacro.loop_interval")));
            this.addRenderableWidget(loopBox);
        }

        // Column Headers + 6 Step Rows
        this.colHeaderY = row2Y + btnH + (compactLayout ? 3 : 5);
        int stepH = compactLayout ? 15 : 17;
        this.stepRowPitch = compactLayout ? 17 : 19;
        this.stepStartY = this.colHeaderY + 10;

        int numW = 12;
        int onW = 18;
        int delayW = 44;
        int holdW = 40;
        int clearStepW = 16;
        int colGap = 3;
        int keyBtnW = Math.max(70, innerW - numW - onW - delayW - holdW - clearStepW - colGap * 5);

        this.colNumX = innerX;
        this.colOnX = colNumX + numW + colGap;
        this.colKeyX = colOnX + onW + colGap;
        this.colDelayX = colKeyX + keyBtnW + colGap;
        this.colHoldX = colDelayX + delayW + colGap;
        int colClearX = colHoldX + holdW + colGap;

        for (int i = 0; i < MacroPreset.MAX_STEPS; i++) {
            final int stepIdx = i;
            MacroStep step = preset.steps.get(stepIdx);
            int sy = this.stepStartY + stepIdx * this.stepRowPitch;

            // Toggle step ON/OFF
            Button stepOnBtn = Button.builder(
                Component.literal(step.enabled ? "✓" : "×")
                    .withStyle(s -> s.withColor(step.enabled ? COLOR_GREEN : COLOR_GRAY)),
                btn -> {
                    cancelCapture();
                    step.enabled = !step.enabled;
                    config.save();
                    this.rebuildWidgets();
                }
            ).bounds(colOnX, sy, onW, stepH).build();
            this.addRenderableWidget(stepOnBtn);

            // Capture key button
            boolean capturingThis = (captureKind == CaptureKind.STEP_KEY && captureStepIndex == stepIdx);
            Component keyLabel = capturingThis
                ? Component.translatable("button.keyboardmacro.capture_waiting").withStyle(s -> s.withColor(COLOR_GOLD))
                : MinecraftInputSink.formatKeyDisplay(step.keyName).copy()
                    .withStyle(s -> s.withColor(step.isBound()
                        ? (step.enabled ? 0xFFFFFF : COLOR_GRAY)
                        : COLOR_GRAY));

            Button keyBtn = Button.builder(keyLabel, btn -> beginCapture(CaptureKind.STEP_KEY, stepIdx))
                .bounds(colKeyX, sy, keyBtnW, stepH)
                .tooltip(Tooltip.create(Component.translatable("tooltip.keyboardmacro.step_capture")))
                .build();
            this.addRenderableWidget(keyBtn);

            // Delay (ms) input
            NumericEditBox delayBox = new NumericEditBox(
                this.font,
                colDelayX,
                sy,
                delayW,
                stepH,
                Component.translatable("column.keyboardmacro.delay"),
                step.delayMs,
                MacroStep.MAX_DELAY_MS,
                val -> {
                    step.delayMs = val;
                    config.save();
                }
            );
            delayBox.setTooltip(Tooltip.create(Component.translatable("tooltip.keyboardmacro.delay_ms")));
            this.addRenderableWidget(delayBox);

            // Hold (ms) input
            NumericEditBox holdBox = new NumericEditBox(
                this.font,
                colHoldX,
                sy,
                holdW,
                stepH,
                Component.translatable("column.keyboardmacro.hold"),
                step.holdMs,
                MacroStep.MAX_HOLD_MS,
                val -> {
                    step.holdMs = val;
                    config.save();
                }
            );
            holdBox.setTooltip(Tooltip.create(Component.translatable("tooltip.keyboardmacro.hold_ms")));
            this.addRenderableWidget(holdBox);

            // Clear step button
            Button clearStepBtn = Button.builder(
                Component.literal("×").withStyle(s -> s.withColor(COLOR_RED)),
                btn -> {
                    cancelCapture();
                    step.clearBinding();
                    config.save();
                    this.rebuildWidgets();
                }
            ).bounds(colClearX, sy, clearStepW, stepH).build();
            clearStepBtn.active = step.isBound();
            this.addRenderableWidget(clearStepBtn);
        }

        // Bottom Timeline Preview strip inside Editor panel
        this.previewBoxY = this.stepStartY + MacroPreset.MAX_STEPS * this.stepRowPitch + 2;
        this.previewBoxH = Math.max(12, (this.editorY + this.editorH - 4) - this.previewBoxY);
    }

    private void buildFooterControls(int startX, int totalW, int footerY, int footerH) {
        int gap = 6;
        int stopW = Math.min(130, (totalW - gap * 2) / 3);
        int resetW = Math.min(115, (totalW - gap * 2) / 3);
        int doneW = Math.min(150, totalW - stopW - resetW - gap * 2);
        int groupW = stopW + resetW + doneW + gap * 2;
        int fx = startX + (totalW - groupW) / 2;

        this.addRenderableWidget(
            Button.builder(
                Component.translatable("button.keyboardmacro.stop_all").withStyle(s -> s.withColor(COLOR_GOLD)),
                btn -> {
                    cancelCapture();
                    MacroController.getInstance().stopAllMacros(true);
                }
            ).bounds(fx, footerY, stopW, footerH).build()
        );

        this.addRenderableWidget(
            Button.builder(
                Component.translatable("button.keyboardmacro.reset").withStyle(s -> s.withColor(COLOR_RED)),
                btn -> {
                    cancelCapture();
                    MacroController.getInstance().stopAllMacros(false);
                    config.resetToDefaults();
                    config.save();
                    selectedPresetIndex = 0;
                    presetScrollOffset = 0;
                    this.rebuildWidgets();
                }
            ).bounds(fx + stopW + gap, footerY, resetW, footerH).build()
        );

        this.addRenderableWidget(
            Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                .bounds(fx + stopW + gap + resetW + gap, footerY, doneW, footerH)
                .build()
        );
    }

    private void beginCapture(CaptureKind kind, int stepIndex) {
        this.captureKind = kind;
        this.captureStepIndex = stepIndex;
        this.setFocused(null);
        this.rebuildWidgets();
    }

    private void cancelCapture() {
        this.captureKind = CaptureKind.NONE;
        this.captureStepIndex = -1;
    }

    private boolean isCapturing() {
        return this.captureKind != CaptureKind.NONE;
    }

    private void applyCapturedKey(String keyName) {
        MacroPreset preset = getSelectedPreset();
        if (preset != null) {
            if (captureKind == CaptureKind.TRIGGER) {
                preset.triggerKeyName = keyName;
            } else if (captureKind == CaptureKind.STEP_KEY
                && captureStepIndex >= 0
                && captureStepIndex < preset.steps.size()) {
                preset.steps.get(captureStepIndex).keyName = keyName;
            }
            config.save();
        }
        cancelCapture();
        this.rebuildWidgets();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !isCapturing();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (isCapturing()) {
            if (event.isEscape()) {
                cancelCapture();
                this.rebuildWidgets();
                return true;
            }
            if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
                applyCapturedKey(MacroStep.UNKNOWN_KEY);
                return true;
            }
            InputConstants.Key captured = InputConstants.getKey(event);
            if (captured != null && !captured.equals(InputConstants.UNKNOWN)) {
                applyCapturedKey(captured.getName());
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (isCapturing()) {
            InputConstants.Key mouseKey = InputConstants.Type.MOUSE.getOrCreate(event.button());
            applyCapturedKey(mouseKey.getName());
            return true;
        }

        // Cek klik kartu preset di panel sidebar kiri
        double mx = event.x();
        double my = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
            && mx >= this.sidebarX + 4
            && mx <= this.sidebarX + this.sidebarW - 4
            && my >= this.listTopY
            && my < this.listBottomY) {
            int row = (int) ((my - this.listTopY) / this.listRowHeight);
            int idx = this.presetScrollOffset + row;
            if (row >= 0 && row < this.visiblePresetSlots && idx >= 0 && idx < config.presets.size()) {
                if (idx != this.selectedPresetIndex) {
                    this.selectedPresetIndex = idx;
                    this.rebuildWidgets();
                }
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= this.sidebarX && mouseX <= this.sidebarX + this.sidebarW
            && mouseY >= this.sidebarY && mouseY <= this.sidebarY + this.sidebarH) {
            int maxOffset = Math.max(0, config.presets.size() - this.visiblePresetSlots);
            if (maxOffset > 0 && Math.abs(verticalAmount) > 1e-4) {
                int dir = verticalAmount > 0 ? -1 : 1;
                int next = Math.max(0, Math.min(maxOffset, this.presetScrollOffset + dir));
                if (next != this.presetScrollOffset) {
                    this.presetScrollOffset = next;
                    this.rebuildWidgets();
                }
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // Render judul dan panel latar belakang SEBELUM widget agar Button & EditBox tampil di atas panel
        int titleX = (this.width - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, compactLayout ? 4 : 6, ARGB_WHITE, true);

        drawPanelBox(graphics, this.sidebarX, this.sidebarY, this.sidebarW, this.sidebarH);
        drawPanelBox(graphics, this.editorX, this.editorY, this.editorW, this.editorH);

        drawSidebarContent(graphics, mouseX, mouseY);
        drawEditorContent(graphics);

        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void drawSidebarContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Component header = Component.translatable("screen.keyboardmacro.presets_header", config.presets.size());
        graphics.text(this.font, header, this.sidebarX + 5, this.sidebarY + 4, ARGB_GOLD, true);

        int cardX = this.sidebarX + 4;
        int cardW = this.sidebarW - 8;

        for (int row = 0; row < this.visiblePresetSlots; row++) {
            int idx = this.presetScrollOffset + row;
            if (idx >= config.presets.size()) {
                break;
            }
            MacroPreset preset = config.presets.get(idx);
            int cy = this.listTopY + row * this.listRowHeight;
            int ch = this.listRowHeight - 2;

            boolean selected = (idx == this.selectedPresetIndex);
            boolean hovered = mouseX >= cardX && mouseX <= cardX + cardW && mouseY >= cy && mouseY <= cy + ch;
            int bg = selected ? ARGB_CARD_SELECTED : (hovered ? ARGB_CARD_HOVER : ARGB_CARD_BG);
            graphics.fill(cardX, cy, cardX + cardW, cy + ch, bg);

            if (selected) {
                graphics.fill(cardX, cy, cardX + cardW, cy + 1, ARGB_CARD_SELECTED_BORDER);
                graphics.fill(cardX, cy + ch - 1, cardX + cardW, cy + ch, ARGB_CARD_SELECTED_BORDER);
                graphics.fill(cardX, cy, cardX + 2, cy + ch, ARGB_CARD_SELECTED_BORDER);
                graphics.fill(cardX + cardW - 1, cy, cardX + cardW, cy + ch, ARGB_CARD_SELECTED_BORDER);
            }

            List<String> conflicts = config.findConflictingPresetNames(preset);
            boolean hasConflict = !conflicts.isEmpty();

            // Status dot
            int dotColor = hasConflict ? ARGB_GOLD : (preset.enabled ? ARGB_GREEN : ARGB_DIM);
            int dotY = cy + (ch - 4) / 2;
            graphics.fill(cardX + 4, dotY, cardX + 8, dotY + 4, dotColor);

            // Trigger badge di sisi kanan kartu
            String trigShort = preset.hasTrigger()
                ? "[" + MinecraftInputSink.formatShortKeyLabel(preset.triggerKeyName) + "]"
                : "[-]";
            int trigW = this.font.width(trigShort);
            int trigX = cardX + cardW - trigW - 3;
            int textY = cy + (ch - this.font.lineHeight) / 2 + 1;
            graphics.text(
                this.font,
                trigShort,
                trigX,
                textY,
                hasConflict ? ARGB_GOLD : (preset.hasTrigger() ? ARGB_AQUA : ARGB_DIM),
                false
            );

            // Nama preset dipangkas rapi agar tidak bertabrakan dengan badge trigger
            int nameMaxW = Math.max(20, trigX - (cardX + 11) - 3);
            String trimmedName = trimToWidth(preset.name, nameMaxW);
            graphics.text(
                this.font,
                trimmedName,
                cardX + 11,
                textY,
                preset.enabled ? ARGB_WHITE : ARGB_MUTED,
                selected
            );
        }
    }

    private void drawEditorContent(GuiGraphicsExtractor graphics) {
        MacroPreset preset = getSelectedPreset();
        if (preset == null) {
            Component empty = Component.translatable("screen.keyboardmacro.no_preset");
            int ex = this.editorX + (this.editorW - this.font.width(empty)) / 2;
            int ey = this.editorY + this.editorH / 2 - 4;
            graphics.text(this.font, empty, ex, ey, ARGB_MUTED, false);
            return;
        }

        // Header kolom 6 langkah
        graphics.text(this.font, Component.translatable("column.keyboardmacro.step"), this.colNumX + 2, this.colHeaderY, ARGB_GOLD, false);
        graphics.text(this.font, Component.translatable("column.keyboardmacro.active"), this.colOnX + 2, this.colHeaderY, ARGB_GOLD, false);
        graphics.text(this.font, Component.translatable("column.keyboardmacro.key"), this.colKeyX + 2, this.colHeaderY, ARGB_GOLD, false);
        graphics.text(this.font, Component.translatable("column.keyboardmacro.delay"), this.colDelayX, this.colHeaderY, ARGB_GOLD, false);
        graphics.text(this.font, Component.translatable("column.keyboardmacro.hold"), this.colHoldX, this.colHeaderY, ARGB_GOLD, false);

        // Label nomor #1..#6
        for (int i = 0; i < MacroPreset.MAX_STEPS; i++) {
            int sy = this.stepStartY + i * this.stepRowPitch + (compactLayout ? 3 : 4);
            MacroStep step = preset.steps.get(i);
            int color = step.isExecutable() ? ARGB_AQUA : ARGB_DIM;
            graphics.text(this.font, String.valueOf(i + 1), this.colNumX + 3, sy, color, false);
        }

        // Area Preview / Warning / Capture Hint di bagian bawah Editor
        int px0 = this.editorX + 5;
        int pw = this.editorW - 10;
        int py0 = this.previewBoxY;
        int py1 = this.editorY + this.editorH - 4;
        if (py1 - py0 < 10) {
            return;
        }

        int stripBg = isCapturing() ? ARGB_CAPTURE_BG : ARGB_CARD_BG;
        graphics.fill(px0, py0, px0 + pw, py1, stripBg);

        int maxTextW = pw - 8;
        if (isCapturing()) {
            String msg = trimToWidth(Component.translatable("hint.keyboardmacro.capturing").getString(), maxTextW);
            graphics.text(this.font, msg, px0 + 4, py0 + 2, ARGB_GOLD, true);
            return;
        }

        // Baris 1: Live Timeline Preview
        String timeline = buildTimelineText(preset);
        graphics.text(this.font, trimToWidth(timeline, maxTextW), px0 + 4, py0 + 2, ARGB_AQUA, false);

        // Baris 2 (jika cukup tinggi): Konflik trigger atau info tick rate 50ms
        if (py1 - py0 >= 22) {
            List<String> conflicts = config.findConflictingPresetNames(preset);
            if (!conflicts.isEmpty()) {
                String warn = Component.translatable(
                    "hint.keyboardmacro.conflict",
                    String.join(", ", conflicts)
                ).getString();
                graphics.text(this.font, "⚠ " + trimToWidth(warn, maxTextW - 12), px0 + 4, py0 + 13, ARGB_GOLD, false);
            } else if (preset.hasSubTickGap()) {
                String tip = Component.translatable("hint.keyboardmacro.subtick_tip").getString();
                graphics.text(this.font, trimToWidth(tip, maxTextW), px0 + 4, py0 + 13, ARGB_MUTED, false);
            }
        }
    }

    private String buildTimelineText(MacroPreset preset) {
        List<MacroStep> active = preset.getExecutableSteps();
        if (active.isEmpty()) {
            return Component.translatable("hint.keyboardmacro.timeline_empty").getString();
        }
        StringBuilder sb = new StringBuilder();
        sb.append(Component.translatable("hint.keyboardmacro.timeline_prefix").getString());
        for (int i = 0; i < active.size(); i++) {
            MacroStep step = active.get(i);
            sb.append('[').append(MinecraftInputSink.formatShortKeyLabel(step.keyName)).append(']');
            if (i < active.size() - 1) {
                sb.append(" -").append(step.delayMs).append("ms-> ");
            }
        }
        long totalMs = preset.executionMode.isRepeating()
            ? preset.computeCycleDurationMs()
            : preset.computeSequenceSpanMs();
        sb.append("  |  ")
            .append(Component.translatable("hint.keyboardmacro.total_ms", totalMs).getString());
        return sb.toString();
    }

    private void drawPanelBox(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, ARGB_PANEL_BG);
        graphics.fill(x, y, x + w, y + 1, ARGB_PANEL_BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, ARGB_PANEL_BORDER);
        graphics.fill(x, y, x + 1, y + h, ARGB_PANEL_BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, ARGB_PANEL_BORDER);
    }

    private String trimToWidth(String text, int maxWidth) {
        if (text == null || maxWidth <= 0) {
            return "";
        }
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisW = this.font.width(ellipsis);
        int end = text.length();
        while (end > 0 && this.font.width(text.substring(0, end)) + ellipsisW > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    private static Component buildToggleLabel(String translationKey, boolean value) {
        return Component.empty()
            .append(Component.translatable(translationKey))
            .append(Component.literal(": "))
            .append(Component.literal(value ? "ON" : "OFF")
                .withStyle(s -> s.withColor(value ? COLOR_GREEN : COLOR_RED)));
    }

    private MacroPreset getSelectedPreset() {
        if (config.presets.isEmpty()) {
            return null;
        }
        clampSelection();
        return config.presets.get(selectedPresetIndex);
    }

    private void clampSelection() {
        if (config.presets.isEmpty()) {
            selectedPresetIndex = 0;
            presetScrollOffset = 0;
            return;
        }
        selectedPresetIndex = Math.max(0, Math.min(config.presets.size() - 1, selectedPresetIndex));
    }

    private void clampScrollOffset() {
        int maxOff = Math.max(0, config.presets.size() - this.visiblePresetSlots);
        this.presetScrollOffset = Math.max(0, Math.min(maxOff, this.presetScrollOffset));
    }

    private void ensureSelectedVisible() {
        if (selectedPresetIndex < presetScrollOffset) {
            presetScrollOffset = selectedPresetIndex;
        } else if (visiblePresetSlots > 0 && selectedPresetIndex >= presetScrollOffset + visiblePresetSlots) {
            presetScrollOffset = selectedPresetIndex - visiblePresetSlots + 1;
        }
        clampScrollOffset();
    }

    @Override
    public void onClose() {
        cancelCapture();
        config.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    /**
     * EditBox khusus angka bulat non-negatif (0..maxValue) untuk input Jeda (ms) & Durasi Tahan (ms).
     */
    private static final class NumericEditBox extends EditBox {
        private final int maxValue;
        private boolean updatingProgrammatically = false;

        NumericEditBox(
            Font font,
            int x,
            int y,
            int width,
            int height,
            Component title,
            int initialValue,
            int maxValue,
            IntConsumer onValidValue
        ) {
            super(font, x, y, width, height, title);
            this.maxValue = Math.max(0, maxValue);
            this.setMaxLength(String.valueOf(this.maxValue).length());
            this.updatingProgrammatically = true;
            this.setValue(String.valueOf(Math.max(0, Math.min(this.maxValue, initialValue))));
            this.updatingProgrammatically = false;

            this.setResponder(raw -> {
                if (updatingProgrammatically) {
                    return;
                }
                if (raw == null || raw.isEmpty()) {
                    onValidValue.accept(0);
                    return;
                }
                String digits = extractDigits(raw);
                if (digits.isEmpty()) {
                    onValidValue.accept(0);
                    return;
                }
                long parsed;
                try {
                    parsed = Long.parseLong(digits);
                } catch (NumberFormatException e) {
                    parsed = this.maxValue;
                }
                int clamped = (int) Math.max(0L, Math.min(this.maxValue, parsed));
                if (!digits.equals(raw) || parsed > this.maxValue) {
                    updatingProgrammatically = true;
                    this.setValue(String.valueOf(clamped));
                    updatingProgrammatically = false;
                }
                onValidValue.accept(clamped);
            });
        }

        @Override
        public boolean charTyped(CharacterEvent event) {
            int cp = event.codepoint();
            if (cp < '0' || cp > '9') {
                return false;
            }
            return super.charTyped(event);
        }

        @Override
        public void insertText(String text) {
            String digits = extractDigits(text);
            if (!digits.isEmpty()) {
                super.insertText(digits);
            }
        }

        private static String extractDigits(String input) {
            if (input == null || input.isEmpty()) {
                return "";
            }
            StringBuilder sb = new StringBuilder(input.length());
            for (int i = 0; i < input.length(); i++) {
                char c = input.charAt(i);
                if (c >= '0' && c <= '9') {
                    sb.append(c);
                }
            }
            return sb.toString();
        }
    }
}
