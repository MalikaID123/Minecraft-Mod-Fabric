package com.custom.autorefill;

import com.custom.autorefill.config.AutoRefillConfig;
import com.custom.autorefill.gui.AutoRefillConfigScreen;
import com.custom.autorefill.runtime.AutoRefillController;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entrypoint client-only untuk mod Auto Refill & Totem (Minecraft 26.3).
 */
public final class AutoRefillClient implements ClientModInitializer {
    public static final String MOD_ID = "autorefill";
    public static final Logger LOGGER = LoggerFactory.getLogger("AutoRefill");

    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;

    private static AutoRefillConfig config = new AutoRefillConfig();
    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey;

    public static AutoRefillConfig getConfig() {
        return config;
    }

    @Override
    public void onInitializeClient() {
        config = AutoRefillConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "general")
        );

        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.autorefill.toggle",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_U,
            category
        ));

        settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.autorefill.settings",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_O,
            category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(AutoRefillClient::onEndClientTick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> AutoRefillController.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> AutoRefillController.reset());

        LOGGER.info("Auto Refill & Totem initialized (MC 26.3, client-side).");
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();

            if (!config.enabled) {
                AutoRefillController.reset();
            }

            if (config.showToggleNotice && client.player != null) {
                Component status = Component.empty()
                    .append(Component.translatable("message.autorefill.toggle_prefix")
                        .withStyle(s -> s.withColor(COLOR_GOLD)))
                    .append(Component.literal(config.enabled ? "ON" : "OFF")
                        .withStyle(s -> s.withColor(config.enabled ? COLOR_GREEN : COLOR_RED)));
                client.player.sendOverlayMessage(status);
            }
        }

        while (settingsKey.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new AutoRefillConfigScreen(null));
            }
        }

        AutoRefillController.onEndClientTick(client);
    }
}
