package com.custom.autoplace;

import com.custom.autoplace.config.AutoPlaceConfig;
import com.custom.autoplace.gui.AutoPlaceConfigScreen;
import com.custom.autoplace.hud.HotbarMarkerRenderer;
import com.custom.autoplace.runtime.AutoPlaceController;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entrypoint client-only untuk mod Auto Place (Minecraft 26.3 — Fabric).
 */
public final class AutoPlaceClient implements ClientModInitializer {
    public static final String MOD_ID = "autoplace";
    public static final Logger LOGGER = LoggerFactory.getLogger("AutoPlace");

    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_AQUA = 0x55FFFF;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;

    private static AutoPlaceConfig config = new AutoPlaceConfig();

    private static KeyMapping toggleAutoPlaceKey;
    private static KeyMapping toggleRandomBlockKey;
    private static KeyMapping settingsKey;

    public static AutoPlaceConfig getConfig() {
        return config;
    }

    @Override
    public void onInitializeClient() {
        config = AutoPlaceConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "general")
        );

        toggleAutoPlaceKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.autoplace.toggle_auto_place",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_B,
            category
        ));

        toggleRandomBlockKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.autoplace.toggle_random_block",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_R,
            category
        ));

        settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.autoplace.settings",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_G,
            category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(AutoPlaceClient::onEndClientTick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> AutoPlaceController.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> AutoPlaceController.reset());

        HudElementRegistry.attachElementAfter(
            VanillaHudElements.HOTBAR,
            Identifier.fromNamespaceAndPath(MOD_ID, "hotbar_markers"),
            HotbarMarkerRenderer::extractHud
        );

        LOGGER.info("Auto Place initialized (MC 26.3, client-side).");
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleAutoPlaceKey.consumeClick()) {
            config.autoPlaceEnabled = !config.autoPlaceEnabled;
            config.save();
            if (!config.autoPlaceEnabled) {
                AutoPlaceController.reset();
            }
            sendToggleNotice(client, "message.autoplace.auto_toggle_prefix", COLOR_GOLD, config.autoPlaceEnabled);
        }

        while (toggleRandomBlockKey.consumeClick()) {
            config.randomBlockEnabled = !config.randomBlockEnabled;
            config.save();
            sendToggleNotice(client, "message.autoplace.random_toggle_prefix", COLOR_AQUA, config.randomBlockEnabled);
        }

        while (settingsKey.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new AutoPlaceConfigScreen(null));
            }
        }

        AutoPlaceController.onEndClientTick(client);
    }

    private static void sendToggleNotice(Minecraft client, String prefixKey, int prefixColor, boolean enabled) {
        if (!config.showStatusNotice || client.player == null) {
            return;
        }
        Component status = Component.empty()
            .append(Component.translatable(prefixKey).withStyle(s -> s.withColor(prefixColor)))
            .append(Component.literal(enabled ? "ON" : "OFF")
                .withStyle(s -> s.withColor(enabled ? COLOR_GREEN : COLOR_RED)));
        client.player.sendOverlayMessage(status);
    }
}
