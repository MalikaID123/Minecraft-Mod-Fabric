package com.custom.autorefill.gui;

import com.custom.autorefill.AutoRefillClient;
import com.custom.autorefill.config.AutoRefillConfig;
import com.custom.autorefill.config.ItemMatchMode;
import com.custom.autorefill.config.StackPreference;
import com.custom.autorefill.config.TotemMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * Layar pengaturan Auto Refill & Totem native Minecraft 26.3 dengan 3 tab.
 * Dapat diakses melalui Mod Menu (Mods -> Auto Refill & Totem -> Config) atau keybind O.
 */
public class AutoRefillConfigScreen extends Screen {
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_BANNER_BG = 0xCC0D1017;
    private static final int ARGB_BANNER_BORDER = 0xFF3A4458;
    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_GRAY = 0xAAAAAA;

    private enum Tab {
        GENERAL("tab.autorefill.general"),
        REFILL("tab.autorefill.refill"),
        TOTEM("tab.autorefill.totem");

        private final String translationKey;

        Tab(String translationKey) {
            this.translationKey = translationKey;
        }
    }

    private final Screen parent;
    private final AutoRefillConfig config;
    private Tab activeTab = Tab.GENERAL;

    public AutoRefillConfigScreen(Screen parent) {
        super(Component.translatable("screen.autorefill.title"));
        this.parent = parent;
        this.config = AutoRefillClient.getConfig();
    }

    @Override
    protected void init() {
        super.init();

        int totalWidth = Math.min(this.width - 20, 420);
        int startX = (this.width - totalWidth) / 2;

        // 1. Baris 3 Tab Navigasi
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
        int row0Y = 78;
        int rowPitch = 25;

        switch (activeTab) {
            case GENERAL -> buildGeneralTab(leftX, rightX, colWidth, row0Y, rowPitch);
            case REFILL -> buildRefillTab(leftX, rightX, colWidth, row0Y, rowPitch);
            case TOTEM -> buildTotemTab(leftX, rightX, colWidth, row0Y, rowPitch);
        }

        // 3. Footer (Reset Default + Done)
        int footerY = this.height - 28;
        int resetW = Math.min(130, (totalWidth - 8) / 2);
        int doneW = Math.min(180, totalWidth - resetW - 8);
        int footerStartX = (this.width - (resetW + 8 + doneW)) / 2;

        this.addRenderableWidget(
            Button.builder(
                Component.translatable("option.autorefill.reset").withStyle(s -> s.withColor(COLOR_RED)),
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

    private void buildGeneralTab(int leftX, int rightX, int colWidth, int row0Y, int rowPitch) {
        // Row 0: Master Toggle + Suara Refill
        addOnOffButton(leftX, row0Y, colWidth, "option.autorefill.enabled", config.enabled, val -> {
            config.enabled = val;
        });
        addOnOffButton(rightX, row0Y, colWidth, "option.autorefill.play_sound", config.playRefillSound, val -> {
            config.playRefillSound = val;
        });

        // Row 1: Notifikasi Actionbar Refill + Notifikasi Totem
        addOnOffButton(leftX, row0Y + rowPitch, colWidth, "option.autorefill.refill_notice", config.showRefillActionbar, val -> {
            config.showRefillActionbar = val;
        });
        addOnOffButton(rightX, row0Y + rowPitch, colWidth, "option.autorefill.totem_notice", config.showTotemNotice, val -> {
            config.showTotemNotice = val;
        });

        // Row 2: Notifikasi Toggle Keybind
        addOnOffButton(leftX, row0Y + rowPitch * 2, colWidth, "option.autorefill.toggle_notice", config.showToggleNotice, val -> {
            config.showToggleNotice = val;
        });
    }

    private void buildRefillTab(int leftX, int rightX, int colWidth, int row0Y, int rowPitch) {
        // Row 0: Auto Refill ON/OFF + Refill Offhand
        addOnOffButton(leftX, row0Y, colWidth, "option.autorefill.auto_refill", config.autoRefillEnabled, val -> {
            config.autoRefillEnabled = val;
        });
        addOnOffButton(rightX, row0Y, colWidth, "option.autorefill.refill_offhand", config.refillOffhand, val -> {
            config.refillOffhand = val;
        });

        // Row 1: Hotbar Fallback + Match Mode
        addOnOffButton(leftX, row0Y + rowPitch, colWidth, "option.autorefill.search_hotbar", config.searchHotbarFallback, val -> {
            config.searchHotbarFallback = val;
        });
        this.addRenderableWidget(
            CycleButton.builder(ItemMatchMode::getDisplayName, config.itemMatchMode)
                .withValues(ItemMatchMode.values())
                .create(
                    rightX, row0Y + rowPitch, colWidth, 20,
                    Component.translatable("option.autorefill.match_mode"),
                    (btn, val) -> config.itemMatchMode = val
                )
        );

        // Row 2: Stack Preference + Delay Slider
        this.addRenderableWidget(
            CycleButton.builder(StackPreference::getDisplayName, config.stackPreference)
                .withValues(StackPreference.values())
                .create(
                    leftX, row0Y + rowPitch * 2, colWidth, 20,
                    Component.translatable("option.autorefill.stack_pref"),
                    (btn, val) -> config.stackPreference = val
                )
        );
        this.addRenderableWidget(new IntSliderButton(
            rightX, row0Y + rowPitch * 2, colWidth, 20,
            AutoRefillConfig.MIN_DELAY_TICKS,
            AutoRefillConfig.MAX_DELAY_TICKS,
            config.refillDelayTicks,
            val -> Component.translatable("option.autorefill.refill_delay", val, val * 50),
            val -> config.refillDelayTicks = val
        ));
    }

    private void buildTotemTab(int leftX, int rightX, int colWidth, int row0Y, int rowPitch) {
        // Row 0: Auto Totem ON/OFF + Mode Totem
        addOnOffButton(leftX, row0Y, colWidth, "option.autorefill.auto_totem", config.autoTotemEnabled, val -> {
            config.autoTotemEnabled = val;
        });
        this.addRenderableWidget(
            CycleButton.builder(TotemMode::getDisplayName, config.totemMode)
                .withValues(TotemMode.values())
                .create(
                    rightX, row0Y, colWidth, 20,
                    Component.translatable("option.autorefill.totem_mode"),
                    (btn, val) -> {
                        config.totemMode = val;
                        this.rebuildWidgets();
                    }
                )
        );

        // Row 1: Cari di Hotbar + Izinkan Saat GUI Terbuka
        addOnOffButton(leftX, row0Y + rowPitch, colWidth, "option.autorefill.totem_search_hotbar", config.totemSearchHotbar, val -> {
            config.totemSearchHotbar = val;
        });
        addOnOffButton(rightX, row0Y + rowPitch, colWidth, "option.autorefill.totem_in_gui", config.allowTotemSwapInGui, val -> {
            config.allowTotemSwapInGui = val;
        });

        // Row 2: Delay Totem + Batas HP Rendah
        this.addRenderableWidget(new IntSliderButton(
            leftX, row0Y + rowPitch * 2, colWidth, 20,
            AutoRefillConfig.MIN_DELAY_TICKS,
            AutoRefillConfig.MAX_DELAY_TICKS,
            config.totemDelayTicks,
            val -> Component.translatable("option.autorefill.totem_delay", val, val * 50),
            val -> config.totemDelayTicks = val
        ));

        IntSliderButton hpSlider = new IntSliderButton(
            rightX, row0Y + rowPitch * 2, colWidth, 20,
            AutoRefillConfig.MIN_LOW_HEALTH_THRESHOLD,
            AutoRefillConfig.MAX_LOW_HEALTH_THRESHOLD,
            config.totemLowHealthThreshold,
            val -> Component.translatable(
                "option.autorefill.low_health_threshold",
                val,
                String.format(Locale.ROOT, "%.1f", val / 2.0)
            ),
            val -> config.totemLowHealthThreshold = val
        );
        hpSlider.active = (config.totemMode == TotemMode.LOW_HEALTH);
        this.addRenderableWidget(hpSlider);

        // Row 3: Ganti item Offhand saat HP rendah
        CycleButton<Boolean> replaceOffhandBtn = CycleButton.builder(
                (Boolean val) -> Component.literal(val ? "ON" : "OFF")
                    .withStyle(s -> s.withColor(val ? COLOR_GREEN : COLOR_RED)),
                config.lowHealthReplaceOffhand
            )
            .withValues(Boolean.TRUE, Boolean.FALSE)
            .create(
                leftX, row0Y + rowPitch * 3, colWidth, 20,
                Component.translatable("option.autorefill.low_health_replace_offhand"),
                (btn, val) -> config.lowHealthReplaceOffhand = val
            );
        replaceOffhandBtn.active = (config.totemMode == TotemMode.LOW_HEALTH);
        this.addRenderableWidget(replaceOffhandBtn);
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

    private Component buildStatusBanner() {
        Component master = Component.literal(config.enabled ? "ON" : "OFF")
            .withStyle(s -> s.withColor(config.enabled ? COLOR_GREEN : COLOR_RED));
        Component refill = Component.literal(config.enabled && config.autoRefillEnabled ? "ON" : "OFF")
            .withStyle(s -> s.withColor(config.enabled && config.autoRefillEnabled ? COLOR_GREEN : COLOR_RED));
        Component totem = Component.literal(config.enabled && config.autoTotemEnabled ? "ON" : "OFF")
            .withStyle(s -> s.withColor(config.enabled && config.autoTotemEnabled ? COLOR_GREEN : COLOR_RED));

        return Component.empty()
            .append(Component.translatable("screen.autorefill.status_mod").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(master)
            .append(Component.literal("  |  ").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(Component.translatable("screen.autorefill.status_refill").withStyle(s -> s.withColor(COLOR_GOLD)))
            .append(refill)
            .append(Component.literal("  |  ").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(Component.translatable("screen.autorefill.status_totem").withStyle(s -> s.withColor(COLOR_GOLD)))
            .append(totem);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Judul layar rata tengah
        int titleX = (this.width - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, 8, ARGB_WHITE, true);

        // Kotak ringkasan status aktif di bawah judul
        int totalWidth = Math.min(this.width - 20, 420);
        int boxX = (this.width - totalWidth) / 2;
        int boxY = 21;
        int boxH = 22;

        graphics.fill(boxX, boxY, boxX + totalWidth, boxY + boxH, ARGB_BANNER_BG);
        graphics.fill(boxX, boxY, boxX + totalWidth, boxY + 1, ARGB_BANNER_BORDER);
        graphics.fill(boxX, boxY + boxH - 1, boxX + totalWidth, boxY + boxH, ARGB_BANNER_BORDER);
        graphics.fill(boxX, boxY, boxX + 1, boxY + boxH, ARGB_BANNER_BORDER);
        graphics.fill(boxX + totalWidth - 1, boxY, boxX + totalWidth, boxY + boxH, ARGB_BANNER_BORDER);

        Component banner = buildStatusBanner();
        int textW = this.font.width(banner);
        int textH = this.font.lineHeight;
        int textX = (this.width - textW) / 2;
        int textY = boxY + (boxH - textH) / 2 + 1;
        graphics.text(this.font, banner, textX, textY, ARGB_WHITE, true);
    }

    @Override
    public void onClose() {
        config.save();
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
