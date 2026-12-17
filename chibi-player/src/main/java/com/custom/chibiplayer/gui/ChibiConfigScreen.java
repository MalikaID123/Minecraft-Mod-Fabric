package com.custom.chibiplayer.gui;

import com.custom.chibiplayer.ChibiPlayerClient;
import com.custom.chibiplayer.config.ChibiConfig;
import com.custom.chibiplayer.config.ChibiPreset;
import com.custom.chibiplayer.config.ChibiTargetMode;
import com.custom.chibiplayer.model.ChibiTransformMetrics;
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
 * Layar pengaturan Chibi Player native Minecraft 26.3 dengan 4 tombol preset instan,
 * slider kustom, dan Live 3D Preview karakter player.
 * Dapat diakses melalui Mod Menu (Mods -> Chibi Player -> Config) atau keybind K.
 */
public class ChibiConfigScreen extends Screen {
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_MUTED = 0xFFB8C2D4;
    private static final int ARGB_GOLD = 0xFFFFCC44;
    private static final int ARGB_GREEN = 0xFF66EE77;
    private static final int ARGB_PREVIEW_BG = 0xCC0D1017;
    private static final int ARGB_PREVIEW_BORDER = 0xFF3A4458;

    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_GOLD = 0xFFAA00;

    private final Screen parent;
    private final ChibiConfig config;

    private int previewX;
    private int previewY;
    private int previewW;
    private int previewH;

    private final Map<ChibiPreset, Button> presetButtons = new EnumMap<>(ChibiPreset.class);
    private FloatSliderButton headSlider;
    private FloatSliderButton bodySlider;
    private FloatSliderButton legSlider;
    private FloatSliderButton overallSlider;

    public ChibiConfigScreen(Screen parent) {
        super(Component.translatable("screen.chibiplayer.title"));
        this.parent = parent;
        this.config = ChibiPlayerClient.getConfig();
    }

    @Override
    protected void init() {
        super.init();
        this.presetButtons.clear();

        int totalWidth = Math.min(this.width - 16, 448);
        int startX = (this.width - totalWidth) / 2;

        boolean sideBySide = totalWidth >= 340;
        int panelGap = 10;
        this.previewW = sideBySide ? Math.min(150, totalWidth / 3) : 0;
        int controlsW = sideBySide ? (totalWidth - this.previewW - panelGap) : totalWidth;

        int colGap = 6;
        int halfW = (controlsW - colGap) / 2;
        int col0X = startX;
        int col1X = startX + halfW + colGap;

        int topY = 22;
        int rowPitch = 21;

        this.previewX = startX + controlsW + panelGap;
        this.previewY = topY;
        this.previewH = rowPitch * 9 - 1;

        // Row 0: Chibi Mode ON/OFF + Target Mode
        addOnOffButton(col0X, topY, halfW, "option.chibiplayer.enabled", config.enabled, val -> {
            config.enabled = val;
            onConfigChanged();
        });
        this.addRenderableWidget(
            CycleButton.builder(ChibiTargetMode::getDisplayName, config.targetMode)
                .withValues(ChibiTargetMode.values())
                .create(
                    col1X, topY, halfW, 20,
                    Component.translatable("option.chibiplayer.target_mode"),
                    (btn, val) -> {
                        config.targetMode = val;
                        onConfigChanged();
                    }
                )
        );

        // Row 1: 4 tombol Preset langsung (Classic | Kawaii | Pocket | Mini) — anti-stuck & 1-klik
        ChibiPreset[] selectable = ChibiPreset.SELECTABLE;
        int pGap = 4;
        int pCount = selectable.length;
        int pBaseW = (controlsW - pGap * (pCount - 1)) / pCount;
        int pExtra = (controlsW - pGap * (pCount - 1)) % pCount;
        int cursorX = col0X;
        for (int i = 0; i < pCount; i++) {
            ChibiPreset preset = selectable[i];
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

        // Row 2: Head Scale slider
        this.headSlider = this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 2, controlsW, 20,
            ChibiConfig.MIN_HEAD_SCALE, ChibiConfig.MAX_HEAD_SCALE, config.headScale,
            v -> Component.translatable("option.chibiplayer.head_scale", formatScale(v)),
            v -> {
                config.headScale = (float) v;
                onSliderChanged();
            }
        ));

        // Row 3: Body & Arms Scale slider
        this.bodySlider = this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 3, controlsW, 20,
            ChibiConfig.MIN_BODY_SCALE, ChibiConfig.MAX_BODY_SCALE, config.bodyScale,
            v -> Component.translatable("option.chibiplayer.body_scale", formatScale(v)),
            v -> {
                config.bodyScale = (float) v;
                onSliderChanged();
            }
        ));

        // Row 4: Leg Length Scale slider
        this.legSlider = this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 4, controlsW, 20,
            ChibiConfig.MIN_LEG_SCALE_Y, ChibiConfig.MAX_LEG_SCALE_Y, config.legScaleY,
            v -> Component.translatable("option.chibiplayer.leg_scale_y", formatScale(v)),
            v -> {
                config.legScaleY = (float) v;
                onSliderChanged();
            }
        ));

        // Row 5: Overall Scale slider
        this.overallSlider = this.addRenderableWidget(new FloatSliderButton(
            col0X, topY + rowPitch * 5, controlsW, 20,
            ChibiConfig.MIN_OVERALL_SCALE, ChibiConfig.MAX_OVERALL_SCALE, config.overallScale,
            v -> Component.translatable("option.chibiplayer.overall_scale", formatScale(v)),
            v -> {
                config.overallScale = (float) v;
                onSliderChanged();
            }
        ));

        // Row 6: Adjust NameTag + Adjust Shadow
        addOnOffButton(col0X, topY + rowPitch * 6, halfW, "option.chibiplayer.adjust_nametag", config.adjustNameTagHeight, val -> {
            config.adjustNameTagHeight = val;
            onConfigChanged();
        });
        addOnOffButton(col1X, topY + rowPitch * 6, halfW, "option.chibiplayer.adjust_shadow", config.adjustShadowSize, val -> {
            config.adjustShadowSize = val;
            onConfigChanged();
        });

        // Row 7: Sitting Height Offset + Include Mannequins
        addOnOffButton(col0X, topY + rowPitch * 7, halfW, "option.chibiplayer.adjust_sitting", config.adjustSittingHeight, val -> {
            config.adjustSittingHeight = val;
            onConfigChanged();
        });
        addOnOffButton(col1X, topY + rowPitch * 7, halfW, "option.chibiplayer.include_mannequins", config.includeMannequins, val -> {
            config.includeMannequins = val;
            onConfigChanged();
        });

        // Row 8: Chibi First-Person Hand + Toggle Notice
        addOnOffButton(col0X, topY + rowPitch * 8, halfW, "option.chibiplayer.first_person_hand", config.chibiFirstPersonHand, val -> {
            config.chibiFirstPersonHand = val;
            onConfigChanged();
        });
        addOnOffButton(col1X, topY + rowPitch * 8, halfW, "option.chibiplayer.toggle_notice", config.showToggleNotice, val -> {
            config.showToggleNotice = val;
            onConfigChanged();
        });

        // Footer: Reset Default + Done
        int footerY = Math.min(this.height - 23, topY + rowPitch * 9 + 4);
        int resetW = Math.min(130, (totalWidth - 8) / 2);
        int doneW = Math.min(180, totalWidth - resetW - 8);
        int footerStartX = (this.width - (resetW + 8 + doneW)) / 2;

        this.addRenderableWidget(
            Button.builder(
                Component.translatable("option.chibiplayer.reset").withStyle(s -> s.withColor(COLOR_RED)),
                btn -> {
                    config.resetToDefaults();
                    config.save();
                    ChibiPlayerClient.refreshMetrics();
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

    private void selectPreset(ChibiPreset preset) {
        config.applyPreset(preset);
        config.save();
        ChibiPlayerClient.refreshMetrics();
        syncSlidersFromConfig();
        refreshPresetButtonStates();
    }

    private void syncSlidersFromConfig() {
        if (this.headSlider != null) {
            this.headSlider.setFromExternalValue(config.headScale);
        }
        if (this.bodySlider != null) {
            this.bodySlider.setFromExternalValue(config.bodyScale);
        }
        if (this.legSlider != null) {
            this.legSlider.setFromExternalValue(config.legScaleY);
        }
        if (this.overallSlider != null) {
            this.overallSlider.setFromExternalValue(config.overallScale);
        }
    }

    private void refreshPresetButtonStates() {
        for (Map.Entry<ChibiPreset, Button> entry : this.presetButtons.entrySet()) {
            ChibiPreset preset = entry.getKey();
            Button btn = entry.getValue();
            boolean selected = (config.preset == preset);
            btn.setMessage(buildPresetButtonLabel(preset, selected));
            btn.active = !selected;
        }
    }

    private static Component buildPresetButtonLabel(ChibiPreset preset, boolean selected) {
        if (selected) {
            return Component.literal("[")
                .append(preset.getShortDisplayName())
                .append(Component.literal("]"))
                .withStyle(s -> s.withColor(COLOR_GOLD));
        }
        return preset.getShortDisplayName();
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

    private void onConfigChanged() {
        ChibiPlayerClient.refreshMetrics();
    }

    private void onSliderChanged() {
        config.syncPresetFromSliders();
        ChibiPlayerClient.refreshMetrics();
        refreshPresetButtonStates();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Judul layar rata tengah
        int titleX = (this.width - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, 8, ARGB_WHITE, true);

        // Panel Live 3D Preview di sisi kanan (bila lebar layar mencukupi)
        if (this.previewW > 0) {
            drawPreviewPanel(graphics, mouseX, mouseY);
        }
    }

    private void drawPreviewPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x0 = this.previewX;
        int y0 = this.previewY;
        int x1 = x0 + this.previewW;
        int y1 = y0 + this.previewH;

        graphics.fill(x0, y0, x1, y1, ARGB_PREVIEW_BG);
        graphics.fill(x0, y0, x1, y0 + 1, ARGB_PREVIEW_BORDER);
        graphics.fill(x0, y1 - 1, x1, y1, ARGB_PREVIEW_BORDER);
        graphics.fill(x0, y0, x0 + 1, y1, ARGB_PREVIEW_BORDER);
        graphics.fill(x1 - 1, y0, x1, y1, ARGB_PREVIEW_BORDER);

        Component header = Component.translatable("screen.chibiplayer.preview_title")
            .withStyle(s -> s.withColor(COLOR_GOLD));
        int headerX = x0 + (this.previewW - this.font.width(header)) / 2;
        graphics.text(this.font, header, headerX, y0 + 5, ARGB_WHITE, true);

        Component activeLabel = config.enabled
            ? config.preset.getDisplayName()
            : Component.literal("Vanilla (OFF)");
        int activeX = x0 + (this.previewW - this.font.width(activeLabel)) / 2;
        graphics.text(this.font, activeLabel, activeX, y0 + 16, ARGB_MUTED, false);

        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.level != null) {
            int entityScale = config.enabled ? 48 : 36;
            InventoryScreen.extractEntityInInventoryFollowsMouse(
                graphics,
                x0 + 4,
                y0 + 26,
                x1 - 4,
                y1 - 28,
                entityScale,
                0.0625f,
                (float) mouseX,
                (float) mouseY,
                client.player
            );
        } else {
            Component hint = Component.translatable("screen.chibiplayer.preview_no_player");
            if (this.font.width(hint) <= this.previewW - 8) {
                int hintX = x0 + (this.previewW - this.font.width(hint)) / 2;
                graphics.text(this.font, hint, hintX, y0 + this.previewH / 2 - 4, ARGB_MUTED, false);
            } else {
                String fallback = "World Preview";
                int fx = x0 + (this.previewW - this.font.width(fallback)) / 2;
                graphics.text(this.font, fallback, fx, y0 + this.previewH / 2 - 4, ARGB_MUTED, false);
            }
        }

        // Info tinggi visual vs hitbox asli di bagian bawah panel preview
        ChibiTransformMetrics metrics = ChibiPlayerClient.getMetrics();
        float visualHeight = config.enabled ? metrics.visualHeightBlocks() : 1.875f;
        Component visualLine = Component.translatable(
            "screen.chibiplayer.visual_height",
            String.format(Locale.ROOT, "%.2f", visualHeight)
        );
        int vlX = x0 + (this.previewW - this.font.width(visualLine)) / 2;
        graphics.text(this.font, visualLine, vlX, y1 - 23, ARGB_GOLD, true);

        String hitboxShort = "Hitbox 1.80m | Eye 1.62m";
        int hbX = x0 + (this.previewW - this.font.width(hitboxShort)) / 2;
        graphics.text(this.font, hitboxShort, hbX, y1 - 12, ARGB_GREEN, false);
    }

    @Override
    public void onClose() {
        config.save();
        ChibiPlayerClient.refreshMetrics();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    private static String formatScale(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static final class FloatSliderButton extends AbstractSliderButton {
        private final float min;
        private final float max;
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
            Function<Double, Component> labelFormatter,
            DoubleConsumer onChange
        ) {
            super(x, y, width, height, labelFormatter.apply((double) initial), toRatio(initial, min, max));
            this.min = min;
            this.max = max;
            this.labelFormatter = labelFormatter;
            this.onChange = onChange;
        }

        void setFromExternalValue(float newValue) {
            this.value = toRatio(newValue, min, max);
            updateMessage();
        }

        private static double toRatio(float value, float min, float max) {
            if (max <= min) {
                return 0.0;
            }
            return Math.max(0.0, Math.min(1.0, (double) (value - min) / (double) (max - min)));
        }

        private double snappedValue() {
            double raw = min + this.value * (max - min);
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
