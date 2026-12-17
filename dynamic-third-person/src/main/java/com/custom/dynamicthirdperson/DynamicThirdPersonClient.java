package com.custom.dynamicthirdperson;

import com.custom.dynamicthirdperson.camera.CameraMath;
import com.custom.dynamicthirdperson.camera.DynamicCameraController;
import com.custom.dynamicthirdperson.config.CrosshairMode;
import com.custom.dynamicthirdperson.config.DynamicCameraConfig;
import com.custom.dynamicthirdperson.gui.DynamicCameraConfigScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/**
 * Entrypoint client-only untuk mod Dynamic Third Person (Minecraft 26.3).
 */
public class DynamicThirdPersonClient implements ClientModInitializer {
    public static final String MOD_ID = "dynamicthirdperson";

    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_AQUA = 0x55FFFF;

    private static DynamicCameraConfig config = new DynamicCameraConfig();

    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey;
    private static KeyMapping swapShoulderKey;
    private static KeyMapping freeLookKey;

    public static DynamicCameraConfig getConfig() {
        return config;
    }

    public static boolean isModEnabled() {
        return config != null && config.enabled;
    }

    public static boolean isFreeLookHeld() {
        return freeLookKey != null && freeLookKey.isDown();
    }

    public static boolean shouldRenderThirdPersonCrosshair(CameraType cameraType) {
        if (!isModEnabled() || config.crosshairMode == CrosshairMode.HIDDEN) {
            return false;
        }
        if (cameraType.isMirrored() && config.hideCrosshairInFrontView) {
            return false;
        }
        return !cameraType.isFirstPerson();
    }

    /**
     * Menangani fitur Tahan Modifier (Left Alt) + Scroll Mouse untuk mengatur jarak kamera langsung
     * saat berada di mode Third Person tanpa mengganti slot hotbar.
     */
    public static boolean handleModifierScrollZoom(Minecraft client, double verticalScroll) {
        if (!isModEnabled()
            || client.player == null
            || client.gui.screen() != null
            || client.options.getCameraType().isFirstPerson()
            || !isFreeLookHeld()
            || Math.abs(verticalScroll) < 1e-4) {
            return false;
        }

        float step = (float) (-verticalScroll * 0.35);
        config.cameraDistance = Math.round(CameraMath.clamp(
            config.cameraDistance + step,
            DynamicCameraConfig.MIN_DISTANCE,
            DynamicCameraConfig.MAX_DISTANCE
        ) * 100.0f) / 100.0f;
        config.syncPresetFromValues();
        config.save();

        if (config.showToggleNotice) {
            Component msg = Component.empty()
                .append(Component.translatable("overlay.dynamicthirdperson.distance_prefix")
                    .withStyle(s -> s.withColor(COLOR_GOLD)))
                .append(Component.literal(String.format(Locale.ROOT, "%.2fm", config.cameraDistance))
                    .withStyle(s -> s.withColor(COLOR_AQUA)));
            client.player.sendOverlayMessage(msg);
        }
        return true;
    }

    @Override
    public void onInitializeClient() {
        config = DynamicCameraConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "general")
        );

        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.dynamicthirdperson.toggle",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_V,
            category
        ));

        settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.dynamicthirdperson.settings",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_O,
            category
        ));

        swapShoulderKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.dynamicthirdperson.swap_shoulder",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_Z,
            category
        ));

        freeLookKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.dynamicthirdperson.freelook",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_LALT,
            category
        ));

        ClientTickEvents.START_CLIENT_TICK.register(
            client -> DynamicCameraController.getInstance().onStartClientTick(client)
        );
        ClientTickEvents.END_CLIENT_TICK.register(DynamicThirdPersonClient::onEndClientTick);
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
            if (!config.enabled) {
                DynamicCameraController.getInstance().resetState();
            }

            if (config.showToggleNotice && client.player != null) {
                Component status = Component.empty()
                    .append(Component.translatable("overlay.dynamicthirdperson.toggle_prefix")
                        .withStyle(s -> s.withColor(COLOR_GOLD)))
                    .append(Component.literal(config.enabled ? "ON" : "OFF")
                        .withStyle(s -> s.withColor(config.enabled ? COLOR_GREEN : COLOR_RED)));
                client.player.sendOverlayMessage(status);
            }
        }

        while (swapShoulderKey.consumeClick()) {
            config.shoulderSide = config.shoulderSide.next();
            config.syncPresetFromValues();
            config.save();

            if (config.showToggleNotice && client.player != null) {
                Component status = Component.empty()
                    .append(Component.translatable("overlay.dynamicthirdperson.shoulder_prefix")
                        .withStyle(s -> s.withColor(COLOR_GOLD)))
                    .append(config.shoulderSide.getDisplayName().copy()
                        .withStyle(s -> s.withColor(COLOR_AQUA)));
                client.player.sendOverlayMessage(status);
            }
        }

        while (settingsKey.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new DynamicCameraConfigScreen(null));
            }
        }

        DynamicCameraController.getInstance().onEndClientTick(client);
    }
}
