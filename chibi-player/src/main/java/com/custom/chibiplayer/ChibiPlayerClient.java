package com.custom.chibiplayer;

import com.custom.chibiplayer.config.ChibiConfig;
import com.custom.chibiplayer.config.ChibiTargetMode;
import com.custom.chibiplayer.gui.ChibiConfigScreen;
import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

/**
 * Entrypoint client-only untuk mod Chibi Player (Minecraft 26.3).
 *
 * <p>Mod ini hanya memodifikasi rendering visual model player di sisi client dan tidak pernah
 * mengubah hitbox, ketinggian player, tinggi mata kamera, ataupun atribut gameplay.
 */
public class ChibiPlayerClient implements ClientModInitializer {
    public static final String MOD_ID = "chibiplayer";

    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;

    private static ChibiConfig config = new ChibiConfig();
    private static ChibiTransformMetrics cachedMetrics = ChibiTransformMetrics.fromConfig(config);

    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey;

    public static ChibiConfig getConfig() {
        return config;
    }

    public static ChibiTransformMetrics getMetrics() {
        return cachedMetrics;
    }

    public static void refreshMetrics() {
        config.sanitize();
        cachedMetrics = ChibiTransformMetrics.fromConfig(config);
    }

    /**
     * Menentukan apakah entity {@link Avatar} tertentu harus dirender dengan proporsi Chibi.
     */
    public static boolean shouldApplyChibi(Avatar entity) {
        if (!config.enabled || entity == null) {
            return false;
        }
        if (entity instanceof Player player) {
            if (config.targetMode == ChibiTargetMode.SELF_ONLY) {
                Minecraft client = Minecraft.getInstance();
                return client.player != null
                    && (player == client.player || player.getUUID().equals(client.player.getUUID()));
            }
            return true;
        }
        // Entitas Avatar non-Player (mis. Mannequin) hanya ikut berubah bila diaktifkan eksplisit
        return config.includeMannequins;
    }

    /**
     * Menentukan apakah tangan di mode First-Person dirender dalam ukuran Chibi.
     */
    public static boolean shouldApplyFirstPersonHand() {
        return config.enabled && config.chibiFirstPersonHand;
    }

    @Override
    public void onInitializeClient() {
        config = ChibiConfig.load();
        refreshMetrics();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "general")
        );

        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.chibiplayer.toggle",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_V,
            category
        ));

        settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.chibiplayer.settings",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_K,
            category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(ChibiPlayerClient::onEndClientTick);
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
            refreshMetrics();

            if (config.showToggleNotice && client.player != null) {
                Component status = Component.empty()
                    .append(Component.translatable("screen.chibiplayer.toggle_notice")
                        .withStyle(s -> s.withColor(COLOR_GOLD)))
                    .append(Component.literal(config.enabled ? "ON" : "OFF")
                        .withStyle(s -> s.withColor(config.enabled ? COLOR_GREEN : COLOR_RED)));
                client.player.sendOverlayMessage(status);
            }
        }

        while (settingsKey.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new ChibiConfigScreen(null));
            }
        }
    }
}
