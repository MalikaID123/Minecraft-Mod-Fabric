package com.custom.coordshud;

import com.custom.coordshud.config.CoordsHudConfig;
import com.custom.coordshud.gui.CoordsHudConfigScreen;
import com.custom.coordshud.hud.CoordsHudFormatter;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;

/**
 * Entrypoint client-only untuk mod Coordinates HUD (Minecraft 26.3).
 */
public class CoordsHudClient implements ClientModInitializer {
    public static final String MOD_ID = "coordshud";

    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int ARGB_WHITE = 0xFFFFFFFF;

    private static CoordsHudConfig config = new CoordsHudConfig();
    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey;

    private static int toggleNoticeCooldownTicks = 0;
    private static int tickAccumulator = 0;
    private static boolean cacheDirty = true;
    private static Component cachedHudText = Component.empty();

    public static CoordsHudConfig getConfig() {
        return config;
    }

    public static void markDirty() {
        cacheDirty = true;
        tickAccumulator = 0;
    }

    @Override
    public void onInitializeClient() {
        config = CoordsHudConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "general")
        );

        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.coordshud.toggle",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_H,
            category
        ));

        settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.coordshud.settings",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_J,
            category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(CoordsHudClient::onEndClientTick);

        HudElementRegistry.attachElementBefore(
            VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath(MOD_ID, "coords_hud"),
            CoordsHudClient::extractHud
        );
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
            markDirty();

            if (config.showToggleNotice && client.player != null) {
                Component status = Component.empty()
                    .append(Component.literal("Coordinates HUD: ").withStyle(s -> s.withColor(COLOR_GOLD)))
                    .append(Component.literal(config.enabled ? "ON" : "OFF")
                        .withStyle(s -> s.withColor(config.enabled ? COLOR_GREEN : COLOR_RED)));
                client.player.sendOverlayMessage(status);

                if (config.enabled && config.toggleNoticeDelayTicks > 0) {
                    toggleNoticeCooldownTicks = config.toggleNoticeDelayTicks;
                } else {
                    toggleNoticeCooldownTicks = 0;
                }
            }
        }

        while (settingsKey.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new CoordsHudConfigScreen(null));
            }
        }

        if (toggleNoticeCooldownTicks > 0) {
            toggleNoticeCooldownTicks--;
        }

        if (client.player == null || client.level == null) {
            cachedHudText = Component.empty();
            cacheDirty = true;
            tickAccumulator = 0;
            return;
        }

        if (!config.enabled) {
            return;
        }

        tickAccumulator++;
        if (cacheDirty || tickAccumulator >= config.updateIntervalTicks) {
            tickAccumulator = 0;
            cacheDirty = false;
            cachedHudText = buildLiveHudText(client);
        }
    }

    public static Component buildLiveHudText(Minecraft client) {
        if (client.player == null || client.level == null) {
            return Component.empty();
        }
        int x = client.player.getBlockX();
        int y = client.player.getBlockY();
        int z = client.player.getBlockZ();
        float yRot = client.player.getYRot();
        long clockTime = client.level.getOverworldClockTime();
        String dimensionPath = client.level.dimension().identifier().getPath();

        Component biomeComponent = null;
        if (config.showBiome) {
            BlockPos pos = client.player.blockPosition();
            Holder<Biome> biomeHolder = client.level.getBiome(pos);
            biomeComponent = biomeHolder.unwrapKey()
                .map(key -> {
                    Identifier id = key.identifier();
                    String langKey = "biome." + id.getNamespace() + "." + id.getPath();
                    return (Component) Component.translatableWithFallback(
                        langKey,
                        CoordsHudFormatter.formatBiomePath(id.getPath())
                    );
                })
                .orElse(Component.empty());
        }

        return CoordsHudFormatter.buildHudComponent(
            config,
            x,
            y,
            z,
            yRot,
            clockTime,
            dimensionPath,
            biomeComponent
        );
    }

    private static void extractHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!config.enabled || toggleNoticeCooldownTicks > 0) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.gui.hud.isHidden()) {
            return;
        }

        if (config.hideOnDebugScreen && client.debugEntries.isOverlayVisible()) {
            return;
        }

        Component hudText = (config.updateIntervalTicks <= 1)
            ? buildLiveHudText(client)
            : cachedHudText;

        if (hudText == null || hudText.getString().isEmpty()) {
            return;
        }

        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int textWidth = client.font.width(hudText);
        int fontHeight = client.font.lineHeight;

        int[] pos = CoordsHudFormatter.computeScreenPosition(
            config.position,
            screenWidth,
            screenHeight,
            textWidth,
            fontHeight,
            config.offsetX,
            config.offsetY
        );
        int posX = pos[0];
        int posY = pos[1];

        if (config.showBackground && config.backgroundOpacity > 0) {
            int padX = 4;
            int padY = 2;
            int bgColor = CoordsHudFormatter.computeBackgroundArgb(config.backgroundOpacity);
            graphics.fill(
                posX - padX,
                posY - padY,
                posX + textWidth + padX,
                posY + fontHeight + padY,
                bgColor
            );
        }

        graphics.text(client.font, hudText, posX, posY, ARGB_WHITE, config.textShadow);
    }
}
