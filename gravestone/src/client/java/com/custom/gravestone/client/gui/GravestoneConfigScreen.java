package com.custom.gravestone.client.gui;

import com.custom.gravestone.config.GravestoneConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Layar pengaturan native Minecraft 26.3 untuk seluruh opsi server & client mod Gravestone.
 * Dapat diakses melalui Mod Menu (Mods -> Gravestone -> Config).
 */
public class GravestoneConfigScreen extends Screen {
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_MUTED = 0xFFB8C2D4;
    private static final int ARGB_BORDER = 0xFF555E70;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;

    private final Screen parent;
    private final GravestoneConfig config;
    private EditBox colorInput;
    private int swatchX;
    private int swatchY;

    public GravestoneConfigScreen(Screen parent) {
        super(Component.translatable("screen.gravestone.config.title"));
        this.parent = parent;
        this.config = GravestoneConfig.get();
    }

    @Override
    protected void init() {
        super.init();

        int panelW = Math.min(this.width - 24, 380);
        int startX = (this.width - panelW) / 2;
        int colGap = 8;
        int halfW = (panelW - colGap) / 2;
        int col0X = startX;
        int col1X = startX + halfW + colGap;

        int topY = 30;
        int rowPitch = 24;

        // Row 0: Enable Obituary & Remove Obituary
        addOnOffButton(col0X, topY, halfW, "option.gravestone.enable_obituary", config.enableObituary, v -> config.enableObituary = v);
        addOnOffButton(col1X, topY, halfW, "option.gravestone.remove_obituary", config.removeObituary, v -> config.removeObituary = v);

        // Row 1: Break Pickup & Sneak Pickup
        addOnOffButton(col0X, topY + rowPitch, halfW, "option.gravestone.break_pickup", config.breakPickup, v -> config.breakPickup = v);
        addOnOffButton(col1X, topY + rowPitch, halfW, "option.gravestone.sneak_pickup", config.sneakPickup, v -> config.sneakPickup = v);

        // Row 2: Only Owners Can Break & Render Skull
        addOnOffButton(col0X, topY + rowPitch * 2, halfW, "option.gravestone.only_owners_can_break", config.onlyOwnersCanBreak, v -> config.onlyOwnersCanBreak = v);
        addOnOffButton(col1X, topY + rowPitch * 2, halfW, "option.gravestone.render_skull", config.renderSkull, v -> config.renderSkull = v);

        // Row 3: Spawn Ghost & Friendly Ghost
        addOnOffButton(col0X, topY + rowPitch * 3, halfW, "option.gravestone.spawn_ghost", config.spawnGhost, v -> config.spawnGhost = v);
        addOnOffButton(col1X, topY + rowPitch * 3, halfW, "option.gravestone.friendly_ghost", config.friendlyGhost, v -> config.friendlyGhost = v);

        // Row 4: Grave Text Color Hex input + preview swatch
        int colorRowY = topY + rowPitch * 4 + 8;
        int inputW = Math.min(130, halfW - 28);
        this.colorInput = new EditBox(
            this.font,
            col1X,
            colorRowY,
            inputW,
            20,
            Component.translatable("option.gravestone.grave_text_color")
        );
        this.colorInput.setMaxLength(7);
        this.colorInput.setValue(config.graveTextColor);
        this.colorInput.setResponder(val -> {
            if (GravestoneConfig.isValidHexRgb(val)) {
                config.graveTextColor = val.startsWith("#") ? val.substring(1).toUpperCase() : val.toUpperCase();
                this.colorInput.setTextColor(0xFFE0E0E0);
            } else {
                this.colorInput.setTextColor(0xFFFF5555);
            }
        });
        this.addRenderableWidget(this.colorInput);
        this.swatchX = col1X + inputW + 6;
        this.swatchY = colorRowY;

        // Footer: Reset Default + Done
        int footerY = Math.min(this.height - 28, colorRowY + 34);
        int resetW = Math.min(130, (panelW - 8) / 2);
        int doneW = Math.min(180, panelW - resetW - 8);
        int footerX = (this.width - (resetW + 8 + doneW)) / 2;

        this.addRenderableWidget(
            Button.builder(
                Component.translatable("option.gravestone.reset").withStyle(s -> s.withColor(COLOR_RED)),
                btn -> {
                    config.resetToDefaults();
                    config.save();
                    this.rebuildWidgets();
                }
            ).bounds(footerX, footerY, resetW, 20).build()
        );

        this.addRenderableWidget(
            Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                .bounds(footerX + resetW + 8, footerY, doneW, 20)
                .build()
        );
    }

    private void addOnOffButton(int x, int y, int width, String key, boolean initial, Consumer<Boolean> onChange) {
        this.addRenderableWidget(
            CycleButton.builder(
                    (Boolean val) -> Component.literal(val ? "ON" : "OFF")
                        .withStyle(s -> s.withColor(val ? COLOR_GREEN : COLOR_RED)),
                    initial
                )
                .withValues(Boolean.TRUE, Boolean.FALSE)
                .create(x, y, width, 20, Component.translatable(key), (btn, val) -> onChange.accept(val))
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        int titleX = (this.width - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, 12, ARGB_WHITE, true);

        if (this.colorInput != null) {
            int panelW = Math.min(this.width - 24, 380);
            int startX = (this.width - panelW) / 2;
            graphics.text(
                this.font,
                Component.translatable("option.gravestone.grave_text_color"),
                startX + 2,
                this.swatchY + 6,
                ARGB_MUTED,
                false
            );

            int previewArgb = config.getGraveTextColorArgb();
            graphics.fill(this.swatchX - 1, this.swatchY - 1, this.swatchX + 21, this.swatchY + 21, ARGB_BORDER);
            graphics.fill(this.swatchX, this.swatchY, this.swatchX + 20, this.swatchY + 20, previewArgb);
        }
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
