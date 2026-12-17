package com.custom.coordshud.gui;

import com.custom.coordshud.CoordsHudClient;
import com.custom.coordshud.config.CoordsHudConfig;
import com.custom.coordshud.config.HudColor;
import com.custom.coordshud.config.HudColorTheme;
import com.custom.coordshud.config.HudElementOrder;
import com.custom.coordshud.config.HudPosition;
import com.custom.coordshud.config.TimeFormat;
import com.custom.coordshud.hud.CoordsHudFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * Layar pengaturan Coordinates HUD native Minecraft 26.3 dengan 4 tab dan Live Preview.
 * Dapat diakses dari Mod Menu (Mods -> Coordinates HUD -> Config) atau keybind J.
 */
public class CoordsHudConfigScreen extends Screen {
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_PREVIEW_BG = 0xCC0D1017;
    private static final int ARGB_PREVIEW_BORDER = 0xFF3A4458;
    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;

    private enum Tab {
        GENERAL("tab.coordshud.general"),
        LAYOUT("tab.coordshud.layout"),
        ELEMENTS("tab.coordshud.elements"),
        STYLE("tab.coordshud.style");

        private final String translationKey;

        Tab(String translationKey) {
            this.translationKey = translationKey;
        }
    }

    private final Screen parent;
    private final CoordsHudConfig config;
    private Tab activeTab = Tab.GENERAL;

    public CoordsHudConfigScreen(Screen parent) {
        super(Component.translatable("screen.coordshud.title"));
        this.parent = parent;
        this.config = CoordsHudClient.getConfig();
    }

    @Override
    protected void init() {
        super.init();

        int totalWidth = Math.min(this.width - 20, 412);
        int startX = (this.width - totalWidth) / 2;

        // 1. Baris 4 Tab Navigasi
        Tab[] tabs = Tab.values();
        int tabGap = 4;
        int tabWidth = (totalWidth - tabGap * (tabs.length - 1)) / tabs.length;
        int tabY = 48;

        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            int tabX = startX + i * (tabWidth + tabGap);
            boolean selected = (tab == activeTab);

            Component label = selected
                ? Component.literal("[ ")
                    .append(Component.translatable(tab.translationKey))
                    .append(Component.literal(" ]"))
                    .withStyle(s -> s.withColor(COLOR_GOLD))
                : Component.translatable(tab.translationKey);

            Button tabBtn = Button.builder(label, btn -> {
                this.activeTab = tab;
                this.rebuildWidgets();
            }).bounds(tabX, tabY, tabWidth, 20).build();
            tabBtn.active = !selected;
            this.addRenderableWidget(tabBtn);
        }

        // 2. Konten Tab (Grid 2 Kolom)
        int colGap = 8;
        int colWidth = (totalWidth - colGap) / 2;
        int leftX = startX;
        int rightX = startX + colWidth + colGap;
        int row0Y = 76;
        int rowPitch = 24;

        switch (activeTab) {
            case GENERAL -> buildGeneralTab(leftX, rightX, colWidth, row0Y, rowPitch);
            case LAYOUT -> buildLayoutTab(leftX, rightX, colWidth, row0Y, rowPitch);
            case ELEMENTS -> buildElementsTab(leftX, rightX, colWidth, row0Y, rowPitch);
            case STYLE -> buildStyleTab(leftX, rightX, colWidth, row0Y, rowPitch);
        }

        // 3. Footer (Reset Default + Done)
        int footerY = this.height - 28;
        int resetW = Math.min(130, (totalWidth - 8) / 2);
        int doneW = Math.min(180, totalWidth - resetW - 8);
        int footerStartX = (this.width - (resetW + 8 + doneW)) / 2;

        this.addRenderableWidget(
            Button.builder(
                Component.translatable("option.coordshud.reset").withStyle(s -> s.withColor(COLOR_RED)),
                btn -> {
                    config.resetToDefaults();
                    config.save();
                    CoordsHudClient.markDirty();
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

    private void buildGeneralTab(int leftX, int rightX, int colWidth, int row0Y, int rowPitch) {
        // Row 0: Toggle HUD + Toggle Notice
        addOnOffButton(leftX, row0Y, colWidth, "option.coordshud.enabled", config.enabled, val -> {
            config.enabled = val;
            onConfigChanged();
        });
        addOnOffButton(rightX, row0Y, colWidth, "option.coordshud.show_toggle_notice", config.showToggleNotice, val -> {
            config.showToggleNotice = val;
            onConfigChanged();
        });

        // Row 1: Update Interval (Ticks) + Toggle Notice Delay (Ticks)
        this.addRenderableWidget(new IntSliderButton(
            leftX, row0Y + rowPitch, colWidth, 20,
            CoordsHudConfig.MIN_UPDATE_INTERVAL_TICKS,
            CoordsHudConfig.MAX_UPDATE_INTERVAL_TICKS,
            config.updateIntervalTicks,
            val -> Component.translatable("option.coordshud.update_interval", val),
            val -> {
                config.updateIntervalTicks = val;
                onConfigChanged();
            }
        ));

        this.addRenderableWidget(new IntSliderButton(
            rightX, row0Y + rowPitch, colWidth, 20,
            CoordsHudConfig.MIN_TOGGLE_DELAY_TICKS,
            CoordsHudConfig.MAX_TOGGLE_DELAY_TICKS,
            config.toggleNoticeDelayTicks,
            val -> Component.translatable(
                "option.coordshud.toggle_delay",
                val,
                String.format(Locale.ROOT, "%.1f", val / 20.0)
            ),
            val -> {
                config.toggleNoticeDelayTicks = val;
                onConfigChanged();
            }
        ));

        // Row 2: Hide on F3 Debug
        addOnOffButton(leftX, row0Y + rowPitch * 2, colWidth, "option.coordshud.hide_on_debug", config.hideOnDebugScreen, val -> {
            config.hideOnDebugScreen = val;
            onConfigChanged();
        });
    }

    private void buildLayoutTab(int leftX, int rightX, int colWidth, int row0Y, int rowPitch) {
        // Row 0: Position Preset + Element Order
        this.addRenderableWidget(
            CycleButton.builder(HudPosition::getDisplayName, config.position)
                .withValues(HudPosition.values())
                .create(
                    leftX, row0Y, colWidth, 20,
                    Component.translatable("option.coordshud.position"),
                    (btn, val) -> {
                        config.position = val;
                        onConfigChanged();
                    }
                )
        );

        this.addRenderableWidget(
            CycleButton.builder(HudElementOrder::getDisplayName, config.elementOrder)
                .withValues(HudElementOrder.values())
                .create(
                    rightX, row0Y, colWidth, 20,
                    Component.translatable("option.coordshud.element_order"),
                    (btn, val) -> {
                        config.elementOrder = val;
                        onConfigChanged();
                    }
                )
        );

        // Row 1: Offset X + Offset Y
        this.addRenderableWidget(new IntSliderButton(
            leftX, row0Y + rowPitch, colWidth, 20,
            CoordsHudConfig.MIN_OFFSET,
            CoordsHudConfig.MAX_OFFSET,
            config.offsetX,
            val -> Component.translatable("option.coordshud.offset_x", val),
            val -> {
                config.offsetX = val;
                onConfigChanged();
            }
        ));

        this.addRenderableWidget(new IntSliderButton(
            rightX, row0Y + rowPitch, colWidth, 20,
            CoordsHudConfig.MIN_OFFSET,
            CoordsHudConfig.MAX_OFFSET,
            config.offsetY,
            val -> Component.translatable("option.coordshud.offset_y", val),
            val -> {
                config.offsetY = val;
                onConfigChanged();
            }
        ));

        // Row 2: Reset Offset X/Y shortcut
        this.addRenderableWidget(
            Button.builder(Component.translatable("option.coordshud.reset_offset"), btn -> {
                config.offsetX = 0;
                config.offsetY = 0;
                onConfigChanged();
                this.rebuildWidgets();
            }).bounds(leftX, row0Y + rowPitch * 2, colWidth, 20).build()
        );
    }

    private void buildElementsTab(int leftX, int rightX, int colWidth, int row0Y, int rowPitch) {
        // Row 0: Coordinates + Direction
        addOnOffButton(leftX, row0Y, colWidth, "option.coordshud.show_coords", config.showCoordinates, val -> {
            config.showCoordinates = val;
            onConfigChanged();
        });
        addOnOffButton(rightX, row0Y, colWidth, "option.coordshud.show_direction", config.showDirection, val -> {
            config.showDirection = val;
            onConfigChanged();
        });

        // Row 1: Time + Time Format (24h / 12h)
        addOnOffButton(leftX, row0Y + rowPitch, colWidth, "option.coordshud.show_time", config.showTime, val -> {
            config.showTime = val;
            onConfigChanged();
        });
        this.addRenderableWidget(
            CycleButton.builder(TimeFormat::getDisplayName, config.timeFormat)
                .withValues(TimeFormat.values())
                .create(
                    rightX, row0Y + rowPitch, colWidth, 20,
                    Component.translatable("option.coordshud.time_format"),
                    (btn, val) -> {
                        config.timeFormat = val;
                        onConfigChanged();
                    }
                )
        );

        // Row 2: Day Counter + Nether/Overworld Coords
        addOnOffButton(leftX, row0Y + rowPitch * 2, colWidth, "option.coordshud.show_day", config.showDayCount, val -> {
            config.showDayCount = val;
            onConfigChanged();
        });
        addOnOffButton(rightX, row0Y + rowPitch * 2, colWidth, "option.coordshud.show_nether", config.showNetherCoords, val -> {
            config.showNetherCoords = val;
            onConfigChanged();
        });

        // Row 3: Biome
        addOnOffButton(leftX, row0Y + rowPitch * 3, colWidth, "option.coordshud.show_biome", config.showBiome, val -> {
            config.showBiome = val;
            onConfigChanged();
        });
    }

    private void buildStyleTab(int leftX, int rightX, int colWidth, int row0Y, int rowPitch) {
        // Row 0: Label Color + Coords Color (16 Minecraft Colors)
        addColorCycleButton(leftX, row0Y, colWidth, "option.coordshud.color_label", config.labelColor, val -> {
            config.labelColor = val;
            onConfigChanged();
        });
        addColorCycleButton(rightX, row0Y, colWidth, "option.coordshud.color_coords", config.coordsColor, val -> {
            config.coordsColor = val;
            onConfigChanged();
        });

        // Row 1: Direction Color + Time/Extra Color
        addColorCycleButton(leftX, row0Y + rowPitch, colWidth, "option.coordshud.color_direction", config.directionColor, val -> {
            config.directionColor = val;
            onConfigChanged();
        });
        addColorCycleButton(rightX, row0Y + rowPitch, colWidth, "option.coordshud.color_time", config.timeColor, val -> {
            config.timeColor = val;
            onConfigChanged();
        });

        // Row 2: Drop Shadow + Background Box
        addOnOffButton(leftX, row0Y + rowPitch * 2, colWidth, "option.coordshud.text_shadow", config.textShadow, val -> {
            config.textShadow = val;
            onConfigChanged();
        });
        addOnOffButton(rightX, row0Y + rowPitch * 2, colWidth, "option.coordshud.show_background", config.showBackground, val -> {
            config.showBackground = val;
            onConfigChanged();
        });

        // Row 3: Background Opacity Slider + Quick Color Theme Preset
        this.addRenderableWidget(new IntSliderButton(
            leftX, row0Y + rowPitch * 3, colWidth, 20,
            CoordsHudConfig.MIN_BG_OPACITY,
            CoordsHudConfig.MAX_BG_OPACITY,
            config.backgroundOpacity,
            val -> Component.translatable("option.coordshud.bg_opacity", val),
            val -> {
                config.backgroundOpacity = val;
                onConfigChanged();
            }
        ));

        HudColorTheme currentTheme = config.findMatchingTheme();
        HudColorTheme initialTheme = currentTheme != null ? currentTheme : HudColorTheme.VANILLA_GOLD;
        this.addRenderableWidget(
            CycleButton.builder(HudColorTheme::getColoredLabel, initialTheme)
                .withValues(HudColorTheme.values())
                .create(
                    rightX, row0Y + rowPitch * 3, colWidth, 20,
                    Component.translatable("option.coordshud.color_theme"),
                    (btn, theme) -> {
                        config.applyTheme(theme);
                        onConfigChanged();
                        this.rebuildWidgets();
                    }
                )
        );
    }

    private void addOnOffButton(
        int x,
        int y,
        int width,
        String translationKey,
        boolean initialValue,
        java.util.function.Consumer<Boolean> onChange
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

    private void addColorCycleButton(
        int x,
        int y,
        int width,
        String translationKey,
        HudColor initialValue,
        java.util.function.Consumer<HudColor> onChange
    ) {
        this.addRenderableWidget(
            CycleButton.builder(HudColor::getColoredLabel, initialValue)
                .withValues(HudColor.values())
                .create(
                    x, y, width, 20,
                    Component.translatable(translationKey),
                    (btn, val) -> onChange.accept(val)
                )
        );
    }

    private void onConfigChanged() {
        CoordsHudClient.markDirty();
    }

    private Component buildPreviewComponent() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.level != null) {
            return CoordsHudClient.buildLiveHudText(client);
        }
        // Contoh pratinjau persis referensi jika dibuka dari Title Screen / Mod Menu
        return CoordsHudFormatter.buildHudComponent(
            config,
            78,
            70,
            -215,
            270.0f,
            1350L + 24000L * 14L,
            "overworld",
            Component.literal("Plains")
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Judul layar rata tengah
        int titleX = (this.width - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, 8, ARGB_WHITE, true);

        // Kotak Live Preview di bawah judul
        int totalWidth = Math.min(this.width - 20, 412);
        int boxX = (this.width - totalWidth) / 2;
        int boxY = 21;
        int boxH = 22;

        graphics.fill(boxX, boxY, boxX + totalWidth, boxY + boxH, ARGB_PREVIEW_BG);
        graphics.fill(boxX, boxY, boxX + totalWidth, boxY + 1, ARGB_PREVIEW_BORDER);
        graphics.fill(boxX, boxY + boxH - 1, boxX + totalWidth, boxY + boxH, ARGB_PREVIEW_BORDER);
        graphics.fill(boxX, boxY, boxX + 1, boxY + boxH, ARGB_PREVIEW_BORDER);
        graphics.fill(boxX + totalWidth - 1, boxY, boxX + totalWidth, boxY + boxH, ARGB_PREVIEW_BORDER);

        Component preview = buildPreviewComponent();
        if (preview.getString().isEmpty()) {
            preview = Component.translatable("screen.coordshud.preview_empty")
                .withStyle(s -> s.withColor(0xAAAAAA));
        }

        int textW = this.font.width(preview);
        int textH = this.font.lineHeight;
        int textX = (this.width - textW) / 2;
        int textY = boxY + (boxH - textH) / 2 + 1;

        if (config.showBackground && config.backgroundOpacity > 0) {
            int bgArgb = CoordsHudFormatter.computeBackgroundArgb(config.backgroundOpacity);
            graphics.fill(textX - 4, textY - 2, textX + textW + 4, textY + textH + 2, bgArgb);
        }

        graphics.text(this.font, preview, textX, textY, ARGB_WHITE, config.textShadow);
    }

    @Override
    public void onClose() {
        config.save();
        CoordsHudClient.markDirty();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    private static final class IntSliderButton extends AbstractSliderButton {
        private final int min;
        private final int max;
        private final IntFunction<Component> labelFormatter;
        private final IntConsumer onChange;
        private int currentValue;

        IntSliderButton(
            int x,
            int y,
            int width,
            int height,
            int min,
            int max,
            int initial,
            IntFunction<Component> labelFormatter,
            IntConsumer onChange
        ) {
            super(x, y, width, height, labelFormatter.apply(initial), toRatio(initial, min, max));
            this.min = min;
            this.max = max;
            this.currentValue = initial;
            this.labelFormatter = labelFormatter;
            this.onChange = onChange;
        }

        private static double toRatio(int value, int min, int max) {
            if (max <= min) {
                return 0.0;
            }
            return (double) (value - min) / (double) (max - min);
        }

        @Override
        protected void updateMessage() {
            this.currentValue = min + (int) Math.round(this.value * (max - min));
            this.setMessage(labelFormatter.apply(this.currentValue));
        }

        @Override
        protected void applyValue() {
            this.currentValue = min + (int) Math.round(this.value * (max - min));
            onChange.accept(this.currentValue);
        }
    }
}
