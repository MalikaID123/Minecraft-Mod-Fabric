package com.custom.keyboardmacro;

import com.custom.keyboardmacro.config.KeyboardMacroConfig;
import com.custom.keyboardmacro.config.MacroExecutionMode;
import com.custom.keyboardmacro.engine.MacroController;
import com.custom.keyboardmacro.engine.MacroScheduler;
import com.custom.keyboardmacro.gui.KeyboardMacroConfigScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Entrypoint client-only untuk mod Keyboard Macro (Minecraft 26.3 — Fabric).
 */
public class KeyboardMacroClient implements ClientModInitializer {
    public static final String MOD_ID = "keyboardmacro";

    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_AQUA = 0x55FFFF;

    private static final int ARGB_HUD_BG = 0xB80E1420;
    private static final int ARGB_HUD_BORDER = 0xFF3FA8CC;
    private static final int ARGB_HUD_LOOP_BORDER = 0xFFFFB833;
    private static final int ARGB_WHITE = 0xFFFFFFFF;
    private static final int ARGB_AQUA = 0xFF66EEFF;
    private static final int ARGB_GOLD = 0xFFFFCC44;

    private static KeyboardMacroConfig config = new KeyboardMacroConfig();

    private static KeyMapping settingsKey;
    private static KeyMapping toggleModKey;
    private static KeyMapping panicStopKey;

    public static KeyboardMacroConfig getConfig() {
        return config;
    }

    public static boolean isModEnabled() {
        return config != null && config.enabled;
    }

    @Override
    public void onInitializeClient() {
        config = KeyboardMacroConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "general")
        );

        settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.keyboardmacro.settings",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_M,
            category
        ));

        toggleModKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.keyboardmacro.toggle",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_F8,
            category
        ));

        panicStopKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.keyboardmacro.panic_stop",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_F9,
            category
        ));

        ClientTickEvents.START_CLIENT_TICK.register(
            client -> MacroController.getInstance().onStartClientTick(client)
        );
        ClientTickEvents.END_CLIENT_TICK.register(KeyboardMacroClient::onEndClientTick);

        HudElementRegistry.attachElementBefore(
            VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath(MOD_ID, "macro_status_hud"),
            KeyboardMacroClient::extractMacroHud
        );
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleModKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
            if (!config.enabled) {
                MacroController.getInstance().stopAllMacros(false);
            }
            if (config.showOverlayNotice && client.player != null) {
                Component msg = Component.empty()
                    .append(Component.translatable("overlay.keyboardmacro.master_prefix")
                        .withStyle(s -> s.withColor(COLOR_GOLD)))
                    .append(Component.literal(config.enabled ? "ON" : "OFF")
                        .withStyle(s -> s.withColor(config.enabled ? COLOR_GREEN : COLOR_RED)));
                client.player.sendOverlayMessage(msg);
            }
        }

        while (panicStopKey.consumeClick()) {
            MacroController.getInstance().stopAllMacros(true);
        }

        while (settingsKey.consumeClick()) {
            if (client.gui.screen() == null) {
                if (config.stopOnScreenOpen) {
                    MacroController.getInstance().stopAllMacros(false);
                }
                client.gui.setScreen(new KeyboardMacroConfigScreen(null));
            }
        }

        MacroController.getInstance().onEndClientTick(client);
    }

    private static void extractMacroHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (config == null || !config.enabled || !config.showHudIndicator) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.gui.hud.isHidden()) {
            return;
        }

        List<MacroScheduler.ActiveMacroStatus> active = MacroController.getInstance().getActiveStatuses();
        if (active.isEmpty()) {
            return;
        }

        int screenW = graphics.guiWidth();
        int padX = 5;
        int padY = 3;
        int lineH = client.font.lineHeight + 2;
        int maxLines = Math.min(active.size(), 4);

        int maxWidth = 0;
        Component[] lines = new Component[maxLines];
        boolean anyLoop = false;
        for (int i = 0; i < maxLines; i++) {
            MacroScheduler.ActiveMacroStatus status = active.get(i);
            if (status.mode() == MacroExecutionMode.TOGGLE_LOOP) {
                anyLoop = true;
            }
            String badge = switch (status.mode()) {
                case ONCE -> "▶";
                case HOLD_REPEAT -> "↻";
                case TOGGLE_LOOP -> "∞";
            };
            int badgeColor = status.mode() == MacroExecutionMode.TOGGLE_LOOP ? COLOR_GOLD : COLOR_AQUA;
            Component line = Component.empty()
                .append(Component.literal(badge + " ").withStyle(s -> s.withColor(badgeColor)))
                .append(Component.translatable(
                    "hud.keyboardmacro.step",
                    status.presetName(),
                    status.currentStep(),
                    status.totalSteps()
                ));
            lines[i] = line;
            maxWidth = Math.max(maxWidth, client.font.width(line));
        }

        Component header = Component.translatable("hud.keyboardmacro.title");
        maxWidth = Math.max(maxWidth, client.font.width(header));

        int boxW = maxWidth + padX * 2;
        int boxH = padY * 2 + lineH + maxLines * lineH;
        int x0 = Math.max(6, screenW - boxW - 8);
        int y0 = 8;
        int x1 = x0 + boxW;
        int y1 = y0 + boxH;
        int borderColor = anyLoop ? ARGB_HUD_LOOP_BORDER : ARGB_HUD_BORDER;

        graphics.fill(x0, y0, x1, y1, ARGB_HUD_BG);
        graphics.fill(x0, y0, x1, y0 + 1, borderColor);
        graphics.fill(x0, y1 - 1, x1, y1, borderColor);
        graphics.fill(x0, y0, x0 + 1, y1, borderColor);
        graphics.fill(x1 - 1, y0, x1, y1, borderColor);

        graphics.text(client.font, header, x0 + padX, y0 + padY, anyLoop ? ARGB_GOLD : ARGB_AQUA, true);
        int cursorY = y0 + padY + lineH;
        for (Component line : lines) {
            graphics.text(client.font, line, x0 + padX, cursorY, ARGB_WHITE, true);
            cursorY += lineH;
        }
    }
}
