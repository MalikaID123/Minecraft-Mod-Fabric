package com.custom.gravestone.client.gui;

import com.custom.gravestone.GravestoneMod;
import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.death.ObituaryPagination;
import com.custom.gravestone.registry.ModRegistry;
import com.custom.gravestone.util.GraveUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Layar GUI Obituary bergaya buku perkamen (163x165) pada Minecraft 26.3:
 * - Halaman 0: Ringkasan kematian (ID saat F3+H dengan klik-salin, Nama, Dimensi, Tanggal, Lokasi X/Y/Z)
 *   serta preview 3D karakter pemain interaktif dengan skin & armor saat mati.
 * - Halaman 1..N: Daftar item kematian (10 item per halaman) lengkap dengan hover tooltip vanilla.
 */
public class ObituaryScreen extends Screen {
    private static final Identifier GUI_TEXTURE = ModRegistry.id("textures/gui/info.png");

    private static final int PANEL_WIDTH = 163;
    private static final int PANEL_HEIGHT = 165;
    private static final int TEXTURE_SHEET_SIZE = 256;
    private static final int PANEL_TOP = 20;

    private static final int OFFSET_LEFT = 7;
    private static final int OFFSET_RIGHT = 14;
    private static final int ITEM_SIZE_OFFSET_LEFT = 15;
    private static final int ITEM_NAME_OFFSET_LEFT = 40;
    private static final int ITEM_START_Y = 60;
    private static final int ITEM_ROW_HEIGHT = 12;

    private static final int COLOR_BLACK = 0xFF000000;
    private static final int COLOR_DARK_GRAY = 0xFF555555;

    private final DeathRecord death;
    private final ObituaryPagination<ItemStack> pages;
    private DummyPlayer dummyPlayer;
    private boolean previewRenderFailed = false;

    private Button buttonPrev;
    private Button buttonNext;

    private int page = 0;
    private int guiLeft;
    private int guiTop;

    public ObituaryScreen(DeathRecord death) {
        super(Component.translatable("gui.obituary.title"));
        this.death = death;
        this.pages = new ObituaryPagination<>(death.getAllNonEmptyItems());
    }

    @Override
    protected void init() {
        super.init();
        this.guiLeft = (this.width - PANEL_WIDTH) / 2;
        this.guiTop = (this.height - PANEL_HEIGHT) / 2;

        int buttonY = PANEL_TOP + PANEL_HEIGHT + 5; // 190

        this.buttonPrev = this.addRenderableWidget(
            Button.builder(Component.translatable("button.gravestone.prev"), btn -> {
                this.page = Math.max(0, this.page - 1);
                updateButtonStates();
            }).bounds(this.guiLeft, buttonY, 75, 20).build()
        );

        this.buttonNext = this.addRenderableWidget(
            Button.builder(Component.translatable("button.gravestone.next"), btn -> {
                this.page = Math.min(this.pages.getPageCount(), this.page + 1);
                updateButtonStates();
            }).bounds(this.guiLeft + PANEL_WIDTH - 75, buttonY, 75, 20).build()
        );

        updateButtonStates();
    }

    private void updateButtonStates() {
        this.buttonPrev.active = this.page > 0;
        this.buttonNext.active = this.page < this.pages.getPageCount();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Gambar latar perkamen Obituary 163x165 pada koordinat (guiLeft, 20)
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            GUI_TEXTURE,
            this.guiLeft,
            PANEL_TOP,
            0.0F,
            0.0F,
            PANEL_WIDTH,
            PANEL_HEIGHT,
            TEXTURE_SHEET_SIZE,
            TEXTURE_SHEET_SIZE
        );

        if (this.page == 0) {
            drawFirstPage(graphics, mouseX, mouseY);
        } else if (this.page >= 1 && this.page <= this.pages.getPageCount()) {
            drawItemsPage(graphics, this.page - 1, mouseX, mouseY);
        }
    }

    private void drawFirstPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawCentered(
            graphics,
            Component.translatable("gui.obituary.title").withStyle(ChatFormatting.UNDERLINE),
            this.width / 2,
            30,
            COLOR_BLACK
        );

        int y = 50;
        boolean advanced = this.minecraft != null && this.minecraft.options.advancedItemTooltips;

        if (advanced) {
            drawLeft(graphics, Component.translatable("gui.obituary.id").append(":"), y, COLOR_BLACK);
            drawRightScaled(graphics, Component.literal(this.death.getId().toString()), y, 0.5F, COLOR_DARK_GRAY);
            y += 13;
        }

        drawLeft(graphics, Component.translatable("gui.obituary.name").append(":"), y, COLOR_BLACK);
        drawRight(graphics, Component.literal(this.death.getPlayerName()), y, COLOR_DARK_GRAY);
        y += 13;

        drawLeft(graphics, Component.translatable("gui.obituary.dimension").append(":"), y, COLOR_BLACK);
        drawRight(graphics, Component.literal(this.death.getDimensionShortName()), y, COLOR_DARK_GRAY);
        y += 13;

        drawLeft(graphics, Component.translatable("gui.obituary.time").append(":"), y, COLOR_BLACK);
        MutableComponent dateComp = GraveUtils.formatDate(this.death.getTimestamp());
        drawRight(graphics, dateComp != null ? dateComp : Component.literal("N/A"), y, COLOR_DARK_GRAY);
        y += 13;

        drawLeft(graphics, Component.translatable("gui.obituary.location").append(":"), y, COLOR_BLACK);
        BlockPos pos = this.death.getBlockPos();
        drawRight(graphics, Component.literal("X: " + pos.getX()), y, COLOR_DARK_GRAY);
        y += 13;
        drawRight(graphics, Component.literal("Y: " + pos.getY()), y, COLOR_DARK_GRAY);
        y += 13;
        drawRight(graphics, Component.literal("Z: " + pos.getZ()), y, COLOR_DARK_GRAY);

        // Preview 3D karakter pemain (skin + armor saat mati)
        if (!this.previewRenderFailed && this.minecraft != null && this.minecraft.level != null) {
            try {
                if (this.dummyPlayer == null) {
                    this.dummyPlayer = new DummyPlayer(this.minecraft.level, this.death);
                }
                int boxLeft = this.guiLeft + 81 - 25;
                int boxTop = PANEL_TOP + 82;
                int boxRight = this.guiLeft + 81 + 25;
                int boxBottom = PANEL_TOP + 154;

                InventoryScreen.extractEntityInInventoryFollowsMouse(
                    graphics,
                    boxLeft,
                    boxTop,
                    boxRight,
                    boxBottom,
                    30,
                    0.0625F,
                    (float) mouseX,
                    (float) mouseY,
                    this.dummyPlayer
                );
            } catch (Exception e) {
                this.previewRenderFailed = true;
                GravestoneMod.LOGGER.warn("Gagal merender preview 3D pemain di ObituaryScreen; melanjutkan tanpa preview.", e);
            }
        }

        // Tooltip "Copy ID" saat hover di baris ID (ketika F3+H aktif)
        if (advanced && isInsideIdRow(mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(
                this.font,
                Component.translatable("gui.obituary.copy_id"),
                mouseX,
                mouseY
            );
        }
    }

    private void drawItemsPage(GuiGraphicsExtractor graphics, int pageIndex, int mouseX, int mouseY) {
        drawCentered(
            graphics,
            Component.translatable("gui.obituary.title.items").withStyle(ChatFormatting.UNDERLINE),
            this.width / 2,
            30,
            COLOR_BLACK
        );

        drawCentered(
            graphics,
            Component.translatable("gui.obituary.page", pageIndex + 1, this.pages.getPageCount()),
            this.width / 2,
            43,
            COLOR_DARK_GRAY
        );

        List<ItemStack> items = this.pages.getPage(pageIndex);
        int y = ITEM_START_Y;
        for (ItemStack stack : items) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            graphics.text(
                this.font,
                Component.literal(String.valueOf(stack.getCount())),
                this.guiLeft + ITEM_SIZE_OFFSET_LEFT,
                y,
                COLOR_BLACK,
                false
            );
            Component itemName = stack.getHoverName().copy().withStyle(ChatFormatting.ITALIC);
            graphics.text(
                this.font,
                itemName,
                this.guiLeft + ITEM_NAME_OFFSET_LEFT,
                y,
                COLOR_BLACK,
                false
            );
            y += ITEM_ROW_HEIGHT;
        }

        // Tooltip item vanilla lengkap saat hover pada baris item
        int leftBound = this.guiLeft + ITEM_SIZE_OFFSET_LEFT;
        int rightBound = this.guiLeft + PANEL_WIDTH - OFFSET_RIGHT;
        int bottomBound = ITEM_START_Y + items.size() * ITEM_ROW_HEIGHT;
        if (mouseX >= leftBound && mouseX <= rightBound && mouseY >= ITEM_START_Y && mouseY < bottomBound) {
            int row = (mouseY - ITEM_START_Y) / ITEM_ROW_HEIGHT;
            if (row >= 0 && row < items.size()) {
                ItemStack hovered = items.get(row);
                if (hovered != null && !hovered.isEmpty()) {
                    graphics.setTooltipForNextFrame(this.font, hovered, mouseX, mouseY);
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.page == 0
            && this.minecraft != null
            && this.minecraft.options.advancedItemTooltips
            && isInsideIdRow(event.x(), event.y())) {
            String deathIdStr = this.death.getId().toString();
            this.minecraft.keyboardHandler.setClipboard(deathIdStr);

            Component idChip = ComponentUtils.wrapInSquareBrackets(
                Component.translatable("message.gravestone.death_id")
            ).withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent.SuggestCommand("/restore @s " + deathIdStr + " replace"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(deathIdStr)))
            );

            if (this.minecraft.player != null) {
                this.minecraft.player.sendSystemMessage(
                    Component.translatable("message.gravestone.copied", idChip)
                );
            }
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.minecraft.gui.setScreen(null);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean isInsideIdRow(double x, double y) {
        return x >= this.guiLeft + OFFSET_LEFT
            && x <= this.guiLeft + PANEL_WIDTH - OFFSET_LEFT
            && y >= 50
            && y <= 50 + this.font.lineHeight;
    }

    private void drawCentered(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int colorArgb) {
        int x = centerX - this.font.width(text) / 2;
        graphics.text(this.font, text, x, y, colorArgb, false);
    }

    private void drawLeft(GuiGraphicsExtractor graphics, Component text, int y, int colorArgb) {
        graphics.text(this.font, text, this.guiLeft + OFFSET_LEFT, y, colorArgb, false);
    }

    private void drawRight(GuiGraphicsExtractor graphics, Component text, int y, int colorArgb) {
        drawRightScaled(graphics, text, y, 1.0F, colorArgb);
    }

    private void drawRightScaled(GuiGraphicsExtractor graphics, Component text, int y, float scale, int colorArgb) {
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);

        float invScale = 1.0F / scale;
        int width = this.font.width(text);
        float verticalAdjust = (this.font.lineHeight * invScale - this.font.lineHeight) / 2.0F;
        float drawX = ((this.guiLeft + PANEL_WIDTH) - width * scale - OFFSET_RIGHT) * invScale;
        float drawY = y * invScale + verticalAdjust;

        graphics.text(this.font, text, Math.round(drawX), Math.round(drawY), colorArgb, false);
        graphics.pose().popMatrix();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(null);
        }
    }

    public int getGuiLeft() {
        return this.guiLeft;
    }

    public int getGuiTop() {
        return this.guiTop;
    }
}
