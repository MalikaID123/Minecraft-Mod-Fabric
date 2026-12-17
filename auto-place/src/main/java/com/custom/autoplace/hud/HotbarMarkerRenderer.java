package com.custom.autoplace.hud;

import com.custom.autoplace.AutoPlaceClient;
import com.custom.autoplace.config.AutoPlaceConfig;
import com.custom.autoplace.logic.HotbarHudLayout;
import com.custom.autoplace.logic.RandomBlockSelector;
import com.custom.autoplace.runtime.RandomBlockController;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Merender penanda visual (bingkai warna + badge persentase kecil) langsung pada slot hotbar
 * in-game untuk slot yang dipilih pada Random Block Place, serta indikator halus Off-Hand saat
 * Auto Place aktif dalam mode Off-Hand.
 */
public final class HotbarMarkerRenderer {
    private static final int ARGB_EMPTY_BORDER = 0xAAFF7755;
    private static final int ARGB_EMPTY_TINT = 0x28FF5533;
    private static final int ARGB_BADGE_BG = 0xB8090D16;
    private static final int ARGB_BADGE_TEXT = 0xFFFFFFFF;
    private static final int ARGB_BADGE_DIM = 0xFFFFAA88;
    private static final int ARGB_OFFHAND_ARMED_BORDER = 0xCC55FF77;
    private static final float BADGE_SCALE = 0.55f;

    private HotbarMarkerRenderer() {
    }

    public static void extractHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null || client.gui.hud.isHidden()) {
            return;
        }
        LocalPlayer player = client.player;
        if (player.isSpectator()) {
            return;
        }

        AutoPlaceConfig config = AutoPlaceClient.getConfig();
        if (config == null || !config.showHotbarMarkers) {
            return;
        }

        int guiWidth = graphics.guiWidth();
        int guiHeight = graphics.guiHeight();

        // 1. Tanda pada slot hotbar 0..8 ketika Random Block Place aktif
        if (config.randomBlockEnabled) {
            boolean[] validSlots = RandomBlockController.scanValidHotbarBlockSlots(player.getInventory(), null);
            int[] effectivePercents = RandomBlockSelector.computeRoundedEffectivePercentages(
                config.selectedSlots,
                config.slotPercentages,
                validSlots
            );

            for (int slot = 0; slot < RandomBlockSelector.HOTBAR_SIZE; slot++) {
                if (!config.isSlotSelected(slot)) {
                    continue;
                }

                int cellX = HotbarHudLayout.slotCellX(guiWidth, slot);
                int cellY = HotbarHudLayout.slotCellY(guiHeight);
                boolean activeValid = validSlots[slot] && config.slotPercentages[slot] > 0;

                int borderColor = activeValid ? config.markerColor.borderArgb() : ARGB_EMPTY_BORDER;
                int tintColor = activeValid ? config.markerColor.tintArgb() : ARGB_EMPTY_TINT;

                // Tint lembut di dalam sel + bingkai 1px + aksen bar atas 2px agar terlihat jelas di slot aktif
                graphics.fill(cellX + 1, cellY + 1, cellX + HotbarHudLayout.SLOT_CELL_SIZE - 1, cellY + HotbarHudLayout.SLOT_CELL_SIZE - 1, tintColor);
                graphics.outline(cellX, cellY, HotbarHudLayout.SLOT_CELL_SIZE, HotbarHudLayout.SLOT_CELL_SIZE, borderColor);
                graphics.fill(cellX + 1, cellY, cellX + HotbarHudLayout.SLOT_CELL_SIZE - 1, cellY + 2, borderColor);

                if (config.showHotbarPercentages) {
                    String badge = activeValid ? (effectivePercents[slot] + "%") : "--";
                    int textColor = activeValid ? ARGB_BADGE_TEXT : ARGB_BADGE_DIM;
                    drawMiniBadge(graphics, client, badge, cellX + 2, cellY + 2, textColor);
                }
            }
        }

        // 2. Indikator halus pada Off-Hand ketika Auto Place aktif dalam mode Off-Hand & Off-Hand berisi block
        if (config.autoPlaceEnabled
            && !config.isCombinedRandomAutoPlaceActive()
            && RandomBlockController.isPlaceableBlock(player.getOffhandItem())) {
            boolean offhandOnLeft = player.getMainArm().getOpposite() == HumanoidArm.LEFT;
            int offX = HotbarHudLayout.offhandCellX(guiWidth, offhandOnLeft);
            int offY = HotbarHudLayout.offhandCellY(guiHeight);
            graphics.outline(offX, offY, HotbarHudLayout.SLOT_CELL_SIZE, HotbarHudLayout.SLOT_CELL_SIZE, ARGB_OFFHAND_ARMED_BORDER);
            graphics.fill(offX + 1, offY, offX + HotbarHudLayout.SLOT_CELL_SIZE - 1, offY + 2, ARGB_OFFHAND_ARMED_BORDER);
        }
    }

    private static void drawMiniBadge(
        GuiGraphicsExtractor graphics,
        Minecraft client,
        String text,
        int screenX,
        int screenY,
        int textColor
    ) {
        int rawW = client.font.width(text);
        int rawH = client.font.lineHeight;
        int bgW = Math.max(8, (int) Math.ceil(rawW * BADGE_SCALE) + 2);
        int bgH = Math.max(6, (int) Math.ceil(rawH * BADGE_SCALE) + 1);

        graphics.fill(screenX - 1, screenY - 1, screenX - 1 + bgW, screenY - 1 + bgH, ARGB_BADGE_BG);

        graphics.pose().pushMatrix();
        graphics.pose().translate(screenX, screenY);
        graphics.pose().scale(BADGE_SCALE, BADGE_SCALE);
        graphics.text(client.font, text, 0, 0, textColor, false);
        graphics.pose().popMatrix();
    }
}
