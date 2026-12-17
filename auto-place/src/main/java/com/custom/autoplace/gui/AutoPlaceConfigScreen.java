package com.custom.autoplace.gui;

import com.custom.autoplace.AutoPlaceClient;
import com.custom.autoplace.config.AutoPlaceConfig;
import com.custom.autoplace.config.MarkerColor;
import com.custom.autoplace.logic.RandomBlockSelector;
import com.custom.autoplace.runtime.AutoPlaceController;
import com.custom.autoplace.runtime.RandomBlockController;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * Layar Pengaturan Mod Auto Place native Minecraft 26.3 dengan 2 menu utama:
 * <ol>
 *   <li>Menu 1: Auto Place (pengaturan pemasangan otomatis block saat menghancurkan block)</li>
 *   <li>Menu 2: Random Block Place (pemilih lokasi slot hotbar 1-9 visual, slider persentase,
 *       tanda HUD hotbar, dan integrasi dengan Auto Place)</li>
 * </ol>
 */
public class AutoPlaceConfigScreen extends Screen {
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_MUTED = 0xFFB8C2D4;
    private static final int ARGB_DIM = 0xFF7D879A;
    private static final int ARGB_GOLD = 0xFFFFCC44;
    private static final int ARGB_PANEL_BG = 0xCC0D1119;
    private static final int ARGB_PANEL_BORDER = 0xFF3A465C;
    private static final int ARGB_SLOT_BG = 0xCC161E2C;
    private static final int ARGB_SLOT_HOVER = 0xDD223047;
    private static final int ARGB_SLOT_SELECTED_BG = 0xDD1C3144;
    private static final int ARGB_BADGE_BG = 0xCC090D16;

    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_AQUA = 0x55FFFF;
    private static final int COLOR_GRAY = 0xAAAAAA;

    private static final int HOTBAR_PICKER_SLOT_SIZE = 24;
    private static final int HOTBAR_PICKER_SLOT_GAP = 3;

    private enum MenuTab {
        AUTO_PLACE("tab.autoplace.auto_place"),
        RANDOM_BLOCK("tab.autoplace.random_block");

        private final String translationKey;

        MenuTab(String translationKey) {
            this.translationKey = translationKey;
        }
    }

    private final Screen parent;
    private final AutoPlaceConfig config;
    private MenuTab activeTab = MenuTab.AUTO_PLACE;

    // Geometri dinamis untuk rendering konten & klik pemilih hotbar visual
    private boolean compactLayout;
    private int totalWidth;
    private int startX;
    private int bannerY;
    private int bannerH;
    private int infoBoxY;
    private int infoBoxH;
    private int hotbarHintY;
    private int hotbarPickerX;
    private int hotbarPickerY;
    private int summaryLineY;

    private final SlotPercentSlider[] slotSliders = new SlotPercentSlider[AutoPlaceConfig.HOTBAR_SIZE];

    public AutoPlaceConfigScreen(Screen parent) {
        super(Component.translatable("screen.autoplace.title"));
        this.parent = parent;
        this.config = AutoPlaceClient.getConfig();
    }

    @Override
    protected void init() {
        super.init();
        config.sanitize();

        for (int i = 0; i < slotSliders.length; i++) {
            slotSliders[i] = null;
        }

        this.compactLayout = this.height < 268;
        this.totalWidth = Math.min(this.width - 16, 460);
        this.startX = (this.width - this.totalWidth) / 2;

        this.bannerY = compactLayout ? 16 : 21;
        this.bannerH = compactLayout ? 16 : 20;

        // 1. Baris 2 Menu Utama (Tab 1: Auto Place, Tab 2: Random Block Place)
        MenuTab[] tabs = MenuTab.values();
        int tabGap = 6;
        int tabWidth = (this.totalWidth - tabGap * (tabs.length - 1)) / tabs.length;
        int tabY = this.bannerY + this.bannerH + (compactLayout ? 3 : 5);
        int tabH = compactLayout ? 18 : 20;

        for (int i = 0; i < tabs.length; i++) {
            MenuTab tab = tabs[i];
            int tabX = this.startX + i * (tabWidth + tabGap);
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
            }).bounds(tabX, tabY, tabWidth, tabH).build();
            tabBtn.active = !selected;
            this.addRenderableWidget(tabBtn);
        }

        int contentTop = tabY + tabH + (compactLayout ? 5 : 8);
        int footerH = compactLayout ? 18 : 20;
        int footerY = this.height - footerH - (compactLayout ? 3 : 6);

        // 2. Konten Tab Aktif
        if (activeTab == MenuTab.AUTO_PLACE) {
            buildAutoPlaceTab(contentTop, footerY);
        } else {
            buildRandomBlockTab(contentTop, footerY);
        }

        // 3. Footer
        buildFooter(footerY, footerH);
    }

    private void buildAutoPlaceTab(int contentTop, int footerY) {
        int colGap = 8;
        int colWidth = (this.totalWidth - colGap) / 2;
        int leftX = this.startX;
        int rightX = this.startX + colWidth + colGap;
        int btnH = compactLayout ? 18 : 20;
        int rowPitch = compactLayout ? 22 : 25;

        // Row 0: Auto Place ON/OFF + Integrasi Random Block Place
        addOnOffButton(
            leftX, contentTop, colWidth, btnH,
            "option.autoplace.auto_enabled",
            config.autoPlaceEnabled,
            "tooltip.autoplace.auto_enabled",
            val -> {
                config.autoPlaceEnabled = val;
                if (!val) {
                    AutoPlaceController.reset();
                }
                config.save();
            }
        );

        addOnOffButton(
            rightX, contentTop, colWidth, btnH,
            "option.autoplace.use_random_hotbar",
            config.autoPlaceUseRandomHotbar,
            "tooltip.autoplace.use_random_hotbar",
            val -> {
                config.autoPlaceUseRandomHotbar = val;
                config.save();
            }
        );

        // Row 1: Anti Re-Break Guard + Skip Same Block
        addOnOffButton(
            leftX, contentTop + rowPitch, colWidth, btnH,
            "option.autoplace.anti_rebreak",
            config.antiRebreakGuard,
            "tooltip.autoplace.anti_rebreak",
            val -> {
                config.antiRebreakGuard = val;
                config.save();
            }
        );

        addOnOffButton(
            rightX, contentTop + rowPitch, colWidth, btnH,
            "option.autoplace.skip_same_block",
            config.skipSameBlock,
            "tooltip.autoplace.skip_same_block",
            val -> {
                config.skipSameBlock = val;
                config.save();
            }
        );

        // Row 2: Place Delay Slider + Swing Hand Animation
        IntSliderButton delaySlider = new IntSliderButton(
            leftX, contentTop + rowPitch * 2, colWidth, btnH,
            AutoPlaceConfig.MIN_DELAY_TICKS,
            AutoPlaceConfig.MAX_DELAY_TICKS,
            config.placeDelayTicks,
            val -> Component.translatable("option.autoplace.place_delay", val, val * 50),
            val -> {
                config.placeDelayTicks = val;
                config.save();
            }
        );
        delaySlider.setTooltip(Tooltip.create(Component.translatable("tooltip.autoplace.place_delay")));
        this.addRenderableWidget(delaySlider);

        addOnOffButton(
            rightX, contentTop + rowPitch * 2, colWidth, btnH,
            "option.autoplace.swing_hand",
            config.swingHandOnAutoPlace,
            null,
            val -> {
                config.swingHandOnAutoPlace = val;
                config.save();
            }
        );

        // Row 3: Toggle Overlay Notice
        addOnOffButton(
            leftX, contentTop + rowPitch * 3, colWidth, btnH,
            "option.autoplace.show_notice",
            config.showStatusNotice,
            null,
            val -> {
                config.showStatusNotice = val;
                config.save();
            }
        );

        // Kotak info sumber block di bagian bawah Tab 1
        this.infoBoxY = contentTop + rowPitch * 4 + (compactLayout ? 2 : 6);
        this.infoBoxH = Math.min(34, Math.max(20, footerY - this.infoBoxY - 6));
    }

    private void buildRandomBlockTab(int contentTop, int footerY) {
        int btnH = compactLayout ? 17 : 19;
        int gap = 4;

        // Row 1 (3 tombol): Random Block ON/OFF | Swap Manual | Hanya Slot Terpilih
        int r1Count = 3;
        int r1BaseW = (this.totalWidth - gap * (r1Count - 1)) / r1Count;
        int r1Extra = (this.totalWidth - gap * (r1Count - 1)) % r1Count;
        int x = this.startX;

        int w0 = r1BaseW + (0 < r1Extra ? 1 : 0);
        addOnOffButton(
            x, contentTop, w0, btnH,
            "option.autoplace.random_enabled",
            config.randomBlockEnabled,
            null,
            val -> {
                config.randomBlockEnabled = val;
                config.save();
            }
        );
        x += w0 + gap;

        int w1 = r1BaseW + (1 < r1Extra ? 1 : 0);
        addOnOffButton(
            x, contentTop, w1, btnH,
            "option.autoplace.random_manual",
            config.randomOnManualPlace,
            "tooltip.autoplace.random_manual",
            val -> {
                config.randomOnManualPlace = val;
                config.save();
            }
        );
        x += w1 + gap;

        int w2 = r1BaseW + (2 < r1Extra ? 1 : 0);
        addOnOffButton(
            x, contentTop, w2, btnH,
            "option.autoplace.only_selected_slot",
            config.onlyWhenHoldingSelectedSlot,
            "tooltip.autoplace.only_selected_slot",
            val -> {
                config.onlyWhenHoldingSelectedSlot = val;
                config.save();
            }
        );

        // Row 2 (5 tombol): Tanda Hotbar | Badge % | Warna | Bagi Rata | Normalisasi 100%
        int row2Y = contentTop + btnH + (compactLayout ? 3 : 4);
        int r2Count = 5;
        int r2BaseW = (this.totalWidth - gap * (r2Count - 1)) / r2Count;
        int r2Extra = (this.totalWidth - gap * (r2Count - 1)) % r2Count;
        int rx = this.startX;

        int rw0 = r2BaseW + (0 < r2Extra ? 1 : 0);
        addOnOffButton(
            rx, row2Y, rw0, btnH,
            "option.autoplace.show_markers",
            config.showHotbarMarkers,
            null,
            val -> {
                config.showHotbarMarkers = val;
                config.save();
                this.rebuildWidgets();
            }
        );
        rx += rw0 + gap;

        int rw1 = r2BaseW + (1 < r2Extra ? 1 : 0);
        CycleButton<Boolean> percentBadgeBtn = CycleButton.builder(
                (Boolean val) -> Component.literal(val ? "ON" : "OFF")
                    .withStyle(s -> s.withColor(val ? COLOR_GREEN : COLOR_RED)),
                config.showHotbarPercentages
            )
            .withValues(Boolean.TRUE, Boolean.FALSE)
            .create(
                rx, row2Y, rw1, btnH,
                Component.translatable("option.autoplace.show_percent"),
                (btn, val) -> {
                    config.showHotbarPercentages = val;
                    config.save();
                }
            );
        percentBadgeBtn.active = config.showHotbarMarkers;
        this.addRenderableWidget(percentBadgeBtn);
        rx += rw1 + gap;

        int rw2 = r2BaseW + (2 < r2Extra ? 1 : 0);
        CycleButton<MarkerColor> colorBtn = CycleButton.builder(MarkerColor::getDisplayName, config.markerColor)
            .withValues(MarkerColor.values())
            .create(
                rx, row2Y, rw2, btnH,
                Component.translatable("option.autoplace.marker_color"),
                (btn, val) -> {
                    config.markerColor = val;
                    config.save();
                }
            );
        colorBtn.active = config.showHotbarMarkers;
        this.addRenderableWidget(colorBtn);
        rx += rw2 + gap;

        int rw3 = r2BaseW + (3 < r2Extra ? 1 : 0);
        Button eqBtn = Button.builder(
            Component.translatable("button.autoplace.equalize").withStyle(s -> s.withColor(COLOR_AQUA)),
            btn -> {
                RandomBlockSelector.distributeEqually(config.selectedSlots, config.slotPercentages);
                config.save();
                this.rebuildWidgets();
            }
        )
            .bounds(rx, row2Y, rw3, btnH)
            .tooltip(Tooltip.create(Component.translatable("tooltip.autoplace.equalize")))
            .build();
        eqBtn.active = config.countSelectedSlots() > 0;
        this.addRenderableWidget(eqBtn);
        rx += rw3 + gap;

        int rw4 = r2BaseW + (4 < r2Extra ? 1 : 0);
        Button normBtn = Button.builder(
            Component.translatable("button.autoplace.normalize").withStyle(s -> s.withColor(COLOR_GOLD)),
            btn -> {
                RandomBlockSelector.normalizeToHundred(config.selectedSlots, config.slotPercentages);
                config.save();
                this.rebuildWidgets();
            }
        )
            .bounds(rx, row2Y, rw4, btnH)
            .tooltip(Tooltip.create(Component.translatable("tooltip.autoplace.normalize")))
            .build();
        normBtn.active = config.countSelectedSlots() > 0;
        this.addRenderableWidget(normBtn);

        // Baris Visual Hotbar Picker (9 slot klik-langsung)
        this.hotbarHintY = row2Y + btnH + (compactLayout ? 2 : 5);
        this.hotbarPickerY = this.hotbarHintY + (compactLayout ? 9 : 11);
        int hotbarBarW = AutoPlaceConfig.HOTBAR_SIZE * HOTBAR_PICKER_SLOT_SIZE
            + (AutoPlaceConfig.HOTBAR_SIZE - 1) * HOTBAR_PICKER_SLOT_GAP;
        this.hotbarPickerX = (this.width - hotbarBarW) / 2;

        // Grid 3x3 Slider Persentase (Slot 1..9)
        int gridTopY = this.hotbarPickerY + HOTBAR_PICKER_SLOT_SIZE + (compactLayout ? 5 : 8);
        int sliderH = compactLayout ? 17 : 19;
        int sliderPitch = compactLayout ? 19 : 22;
        int colGap = 5;
        int cellW = (this.totalWidth - colGap * 2) / 3;
        int cellExtra = (this.totalWidth - colGap * 2) % 3;

        int[] effectivePercents = computePreviewEffectivePercentages();

        for (int slot = 0; slot < AutoPlaceConfig.HOTBAR_SIZE; slot++) {
            int row = slot / 3;
            int col = slot % 3;
            int cx = this.startX + col * (cellW + colGap) + Math.min(col, cellExtra);
            int cw = cellW + (col < cellExtra ? 1 : 0);
            int cy = gridTopY + row * sliderPitch;

            SlotPercentSlider slider = new SlotPercentSlider(
                cx,
                cy,
                cw,
                sliderH,
                slot,
                config.slotPercentages[slot],
                config.isSlotSelected(slot),
                effectivePercents[slot],
                this::onSlotPercentageChanged
            );
            slotSliders[slot] = slider;
            this.addRenderableWidget(slider);
        }

        this.summaryLineY = Math.min(
            footerY - 12,
            gridTopY + 3 * sliderPitch + (compactLayout ? 1 : 3)
        );
    }

    private void buildFooter(int footerY, int footerH) {
        int gap = 6;
        if (activeTab == MenuTab.RANDOM_BLOCK) {
            int clearW = Math.min(110, (this.totalWidth - gap * 2) / 3);
            int resetW = Math.min(115, (this.totalWidth - gap * 2) / 3);
            int doneW = Math.min(155, this.totalWidth - clearW - resetW - gap * 2);
            int groupW = clearW + resetW + doneW + gap * 2;
            int fx = (this.width - groupW) / 2;

            Button clearBtn = Button.builder(
                Component.translatable("button.autoplace.clear_slots").withStyle(s -> s.withColor(COLOR_GOLD)),
                btn -> {
                    config.clearSelectedSlots();
                    config.save();
                    this.rebuildWidgets();
                }
            ).bounds(fx, footerY, clearW, footerH).build();
            clearBtn.active = config.countSelectedSlots() > 0;
            this.addRenderableWidget(clearBtn);

            this.addRenderableWidget(
                Button.builder(
                    Component.translatable("option.autoplace.reset").withStyle(s -> s.withColor(COLOR_RED)),
                    btn -> {
                        config.resetToDefaults();
                        config.save();
                        this.rebuildWidgets();
                    }
                ).bounds(fx + clearW + gap, footerY, resetW, footerH).build()
            );

            this.addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                    .bounds(fx + clearW + gap + resetW + gap, footerY, doneW, footerH)
                    .build()
            );
        } else {
            int resetW = Math.min(130, (this.totalWidth - gap) / 2);
            int doneW = Math.min(180, this.totalWidth - resetW - gap);
            int fx = (this.width - (resetW + gap + doneW)) / 2;

            this.addRenderableWidget(
                Button.builder(
                    Component.translatable("option.autoplace.reset").withStyle(s -> s.withColor(COLOR_RED)),
                    btn -> {
                        config.resetToDefaults();
                        config.save();
                        this.rebuildWidgets();
                    }
                ).bounds(fx, footerY, resetW, footerH).build()
            );

            this.addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                    .bounds(fx + resetW + gap, footerY, doneW, footerH)
                    .build()
            );
        }
    }

    private void onSlotPercentageChanged(int slot, int value) {
        if (config.slotPercentages[slot] == value) {
            return;
        }
        config.setSlotPercentage(slot, value);
        config.save();
        refreshSlotSliderLabels();
    }

    private void refreshSlotSliderLabels() {
        int[] effective = computePreviewEffectivePercentages();
        for (int i = 0; i < AutoPlaceConfig.HOTBAR_SIZE; i++) {
            if (slotSliders[i] != null) {
                slotSliders[i].refreshLabel(config.isSlotSelected(i), effective[i]);
            }
        }
    }

    private int[] computePreviewEffectivePercentages() {
        return RandomBlockSelector.computeConfiguredRoundedPercentages(
            config.selectedSlots,
            config.slotPercentages
        );
    }

    private void addOnOffButton(
        int x,
        int y,
        int width,
        int height,
        String translationKey,
        boolean initialValue,
        String tooltipKey,
        Consumer<Boolean> onChange
    ) {
        CycleButton.Builder<Boolean> builder = CycleButton.builder(
                (Boolean val) -> Component.literal(val ? "ON" : "OFF")
                    .withStyle(s -> s.withColor(val ? COLOR_GREEN : COLOR_RED)),
                initialValue
            )
            .withValues(Boolean.TRUE, Boolean.FALSE);
        if (tooltipKey != null) {
            builder.withTooltip(val -> Tooltip.create(Component.translatable(tooltipKey)));
        }
        this.addRenderableWidget(
            builder.create(
                x, y, width, height,
                Component.translatable(translationKey),
                (btn, val) -> onChange.accept(val)
            )
        );
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (activeTab == MenuTab.RANDOM_BLOCK && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int clickedSlot = hitTestHotbarPicker(event.x(), event.y());
            if (clickedSlot != RandomBlockSelector.NOT_FOUND) {
                config.toggleSlotSelection(clickedSlot);
                config.save();
                this.rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private int hitTestHotbarPicker(double mouseX, double mouseY) {
        if (mouseY < this.hotbarPickerY || mouseY >= this.hotbarPickerY + HOTBAR_PICKER_SLOT_SIZE) {
            return RandomBlockSelector.NOT_FOUND;
        }
        for (int slot = 0; slot < AutoPlaceConfig.HOTBAR_SIZE; slot++) {
            int sx = this.hotbarPickerX + slot * (HOTBAR_PICKER_SLOT_SIZE + HOTBAR_PICKER_SLOT_GAP);
            if (mouseX >= sx && mouseX < sx + HOTBAR_PICKER_SLOT_SIZE) {
                return slot;
            }
        }
        return RandomBlockSelector.NOT_FOUND;
    }

    private Component buildStatusBanner() {
        Component autoState = Component.literal(config.autoPlaceEnabled ? "ON" : "OFF")
            .withStyle(s -> s.withColor(config.autoPlaceEnabled ? COLOR_GREEN : COLOR_RED));
        Component randomState = Component.literal(config.randomBlockEnabled ? "ON" : "OFF")
            .withStyle(s -> s.withColor(config.randomBlockEnabled ? COLOR_GREEN : COLOR_RED));

        boolean usingRandom = config.isCombinedRandomAutoPlaceActive();
        Component sourceLabel = Component.translatable(
            usingRandom ? "screen.autoplace.source_random" : "screen.autoplace.source_offhand"
        ).withStyle(s -> s.withColor(usingRandom ? COLOR_AQUA : COLOR_GOLD));

        return Component.empty()
            .append(Component.translatable("screen.autoplace.status_auto").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(autoState)
            .append(Component.literal("  |  ").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(Component.translatable("screen.autoplace.status_random").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(randomState)
            .append(Component.literal("  |  ").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(Component.translatable("screen.autoplace.status_source").withStyle(s -> s.withColor(COLOR_GRAY)))
            .append(sourceLabel);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // Render panel & visual hotbar sebelum/bersama widget
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Judul layar rata tengah
        int titleX = (this.width - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, compactLayout ? 5 : 8, ARGB_WHITE, true);

        // Banner status di bawah judul
        drawPanelBox(graphics, this.startX, this.bannerY, this.totalWidth, this.bannerH);
        Component banner = buildStatusBanner();
        int bx = (this.width - this.font.width(banner)) / 2;
        int by = this.bannerY + (this.bannerH - this.font.lineHeight) / 2 + 1;
        graphics.text(this.font, banner, bx, by, ARGB_WHITE, true);

        if (activeTab == MenuTab.AUTO_PLACE) {
            renderAutoPlaceInfoBox(graphics);
        } else {
            renderRandomBlockExtras(graphics, mouseX, mouseY);
        }
    }

    private void renderAutoPlaceInfoBox(GuiGraphicsExtractor graphics) {
        if (this.infoBoxH < 16) {
            return;
        }
        drawPanelBox(graphics, this.startX, this.infoBoxY, this.totalWidth, this.infoBoxH);

        boolean combined = config.isCombinedRandomAutoPlaceActive();
        Component hint = Component.translatable(
            combined ? "screen.autoplace.auto_hint_random" : "screen.autoplace.auto_hint_offhand"
        );
        int textColor = combined ? 0xFF88EEFF : ARGB_MUTED;

        int maxW = this.totalWidth - 12;
        List<net.minecraft.util.FormattedCharSequence> lines = this.font.split(hint, maxW);
        int lineH = this.font.lineHeight + 1;
        int totalTextH = Math.min(lines.size(), 2) * lineH;
        int startY = this.infoBoxY + Math.max(3, (this.infoBoxH - totalTextH) / 2);

        for (int i = 0; i < Math.min(lines.size(), 2); i++) {
            int lw = this.font.width(lines.get(i));
            int lx = this.startX + (this.totalWidth - lw) / 2;
            graphics.text(this.font, lines.get(i), lx, startY + i * lineH, textColor, false);
        }
    }

    private void renderRandomBlockExtras(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Petunjuk klik visual hotbar
        Component pickerHint = Component.translatable("screen.autoplace.hotbar_picker_hint");
        int hx = (this.width - this.font.width(pickerHint)) / 2;
        graphics.text(this.font, pickerHint, hx, this.hotbarHintY, ARGB_GOLD, false);

        Inventory playerInventory = (this.minecraft != null && this.minecraft.player != null)
            ? this.minecraft.player.getInventory()
            : null;
        int[] effective = computePreviewEffectivePercentages();

        int hoveredSlot = RandomBlockSelector.NOT_FOUND;

        for (int slot = 0; slot < AutoPlaceConfig.HOTBAR_SIZE; slot++) {
            int sx = this.hotbarPickerX + slot * (HOTBAR_PICKER_SLOT_SIZE + HOTBAR_PICKER_SLOT_GAP);
            int sy = this.hotbarPickerY;
            boolean selected = config.isSlotSelected(slot);
            boolean hovered = mouseX >= sx && mouseX < sx + HOTBAR_PICKER_SLOT_SIZE
                && mouseY >= sy && mouseY < sy + HOTBAR_PICKER_SLOT_SIZE;

            if (hovered) {
                hoveredSlot = slot;
            }

            int bg = selected
                ? ARGB_SLOT_SELECTED_BG
                : (hovered ? ARGB_SLOT_HOVER : ARGB_SLOT_BG);
            graphics.fill(sx, sy, sx + HOTBAR_PICKER_SLOT_SIZE, sy + HOTBAR_PICKER_SLOT_SIZE, bg);

            if (selected) {
                int border = config.markerColor.borderArgb();
                graphics.fill(sx + 1, sy + 1, sx + HOTBAR_PICKER_SLOT_SIZE - 1, sy + HOTBAR_PICKER_SLOT_SIZE - 1, config.markerColor.tintArgb());
                graphics.outline(sx, sy, HOTBAR_PICKER_SLOT_SIZE, HOTBAR_PICKER_SLOT_SIZE, border);
                graphics.fill(sx + 1, sy, sx + HOTBAR_PICKER_SLOT_SIZE - 1, sy + 2, border);
            } else {
                graphics.outline(sx, sy, HOTBAR_PICKER_SLOT_SIZE, HOTBAR_PICKER_SLOT_SIZE, hovered ? 0xFF7B90B4 : ARGB_PANEL_BORDER);
            }

            // Render live item icon dari hotbar pemain jika sedang di dalam world
            ItemStack stack = (playerInventory != null) ? playerInventory.getItem(slot) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                int ix = sx + (HOTBAR_PICKER_SLOT_SIZE - 16) / 2;
                int iy = sy + (HOTBAR_PICKER_SLOT_SIZE - 16) / 2;
                graphics.item(stack, ix, iy);
                graphics.itemDecorations(this.font, stack, ix, iy);
            } else {
                String num = String.valueOf(slot + 1);
                int nx = sx + (HOTBAR_PICKER_SLOT_SIZE - this.font.width(num)) / 2;
                int ny = sy + (HOTBAR_PICKER_SLOT_SIZE - this.font.lineHeight) / 2 + 1;
                graphics.text(this.font, num, nx, ny, selected ? ARGB_WHITE : ARGB_DIM, false);
            }

            // Nomor slot mini di sudut kiri-atas
            drawMiniText(graphics, String.valueOf(slot + 1), sx + 2, sy + 2, selected ? ARGB_WHITE : ARGB_MUTED);

            // Badge persentase mini di sudut kanan-atas untuk slot terpilih
            if (selected) {
                String pct = effective[slot] + "%";
                int pw = (int) Math.ceil(this.font.width(pct) * 0.55f);
                drawMiniText(graphics, pct, sx + HOTBAR_PICKER_SLOT_SIZE - pw - 2, sy + 2, config.markerColor.borderArgb());
            }
        }

        // Ringkasan jumlah slot & total bobot di bawah grid slider
        int selectedCount = config.countSelectedSlots();
        Component summary = (selectedCount > 0)
            ? Component.translatable("screen.autoplace.weight_summary", selectedCount, config.getRawSelectedWeightTotal())
            : Component.translatable("screen.autoplace.weight_summary_empty");
        int sumX = (this.width - this.font.width(summary)) / 2;
        graphics.text(this.font, summary, sumX, this.summaryLineY, selectedCount > 0 ? ARGB_MUTED : ARGB_GOLD, false);

        // Tooltip hover pada slot hotbar visual
        if (hoveredSlot != RandomBlockSelector.NOT_FOUND) {
            List<Component> tooltip = new ArrayList<>();
            boolean sel = config.isSlotSelected(hoveredSlot);
            tooltip.add(Component.literal("Hotbar Slot #" + (hoveredSlot + 1) + " — " + (sel ? "ON" : "OFF"))
                .withStyle(s -> s.withColor(sel ? config.markerColor.textRgb() : COLOR_GRAY)));
            if (playerInventory != null) {
                ItemStack stack = playerInventory.getItem(hoveredSlot);
                if (!stack.isEmpty()) {
                    boolean validBlock = RandomBlockController.isPlaceableBlock(stack);
                    tooltip.add(stack.getHoverName().copy()
                        .withStyle(s -> s.withColor(validBlock ? COLOR_GREEN : COLOR_RED)));
                }
            }
            if (sel) {
                tooltip.add(Component.literal("Input: " + config.slotPercentages[hoveredSlot] + "%  |  Eff: " + effective[hoveredSlot] + "%")
                    .withStyle(s -> s.withColor(COLOR_GOLD)));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
        }
    }

    private void drawMiniText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        float scale = 0.55f;
        int bgW = Math.max(6, (int) Math.ceil(this.font.width(text) * scale) + 2);
        int bgH = Math.max(6, (int) Math.ceil(this.font.lineHeight * scale) + 1);
        graphics.fill(x - 1, y - 1, x - 1 + bgW, y - 1 + bgH, ARGB_BADGE_BG);

        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.text(this.font, text, 0, 0, color, false);
        graphics.pose().popMatrix();
    }

    private static void drawPanelBox(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, ARGB_PANEL_BG);
        graphics.outline(x, y, width, height, ARGB_PANEL_BORDER);
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @FunctionalInterface
    private interface SlotPercentConsumer {
        void accept(int slot, int percent);
    }

    private static final class SlotPercentSlider extends AbstractSliderButton {
        private final int slotIndex;
        private final SlotPercentConsumer onChange;
        private int currentPercent;
        private boolean selected;
        private int effectivePercent;

        SlotPercentSlider(
            int x,
            int y,
            int width,
            int height,
            int slotIndex,
            int initialPercent,
            boolean selected,
            int effectivePercent,
            SlotPercentConsumer onChange
        ) {
            super(x, y, width, height, Component.empty(), initialPercent / 100.0);
            this.slotIndex = slotIndex;
            this.currentPercent = initialPercent;
            this.selected = selected;
            this.effectivePercent = effectivePercent;
            this.onChange = onChange;
            this.active = selected;
            updateMessage();
        }

        void refreshLabel(boolean selected, int effectivePercent) {
            this.selected = selected;
            this.effectivePercent = effectivePercent;
            this.active = selected;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.currentPercent = (int) Math.round(this.value * AutoPlaceConfig.MAX_PERCENT);
            if (!this.selected) {
                this.setMessage(Component.translatable("screen.autoplace.slot_slider_off", slotIndex + 1)
                    .withStyle(s -> s.withColor(COLOR_GRAY)));
            } else {
                this.setMessage(Component.translatable(
                    "screen.autoplace.slot_slider",
                    slotIndex + 1,
                    this.currentPercent,
                    this.effectivePercent
                ));
            }
        }

        @Override
        protected void applyValue() {
            this.currentPercent = (int) Math.round(this.value * AutoPlaceConfig.MAX_PERCENT);
            onChange.accept(slotIndex, this.currentPercent);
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
