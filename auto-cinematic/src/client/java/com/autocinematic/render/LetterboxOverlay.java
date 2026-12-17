package com.autocinematic.render;

import com.autocinematic.AutoCinematicClient;
import com.autocinematic.config.AutoCinematicConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

/**
 * Renders smooth 21:9 cinematic letterbox bars and an optional low-opacity exit hint.
 */
public final class LetterboxOverlay {
	private static final Component HINT_TEXT = Component.translatable("autocinematic.hint.active");

	private LetterboxOverlay() {
	}

	public static void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null || client.gui.screen() != null) {
			return;
		}

		float weight = AutoCinematicClient.getController().getTransitionWeight();
		if (weight <= 0.001f) {
			return;
		}

		AutoCinematicConfig config = AutoCinematicClient.getConfig();
		int screenWidth = graphics.guiWidth();
		int screenHeight = graphics.guiHeight();
		int barHeight = 0;

		if (config.letterboxEnabled) {
			barHeight = Math.round(screenHeight * (config.letterboxHeightPercent / 100.0f) * weight);
			if (barHeight > 0) {
				int black = ARGB.opaque(0x000000);
				graphics.fill(0, 0, screenWidth, barHeight, black);
				graphics.fill(0, screenHeight - barHeight, screenWidth, screenHeight, black);
			}
		}

		if (config.showSubtleHint && weight > 0.35f) {
			float fade = Math.clamp((weight - 0.35f) / 0.65f, 0.0f, 1.0f);
			int alpha = Math.clamp(Math.round(fade * 145.0f), 0, 145);
			if (alpha > 8) {
				int textColor = ARGB.color(alpha, 225, 225, 225);
				int textY = barHeight >= 16
						? screenHeight - (barHeight + client.font.lineHeight) / 2
						: screenHeight - client.font.lineHeight - 10;
				graphics.centeredText(client.font, HINT_TEXT, screenWidth / 2, textY, textColor);
			}
		}
	}
}
