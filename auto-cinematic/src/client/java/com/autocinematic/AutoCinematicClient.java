package com.autocinematic;

import com.autocinematic.camera.CinematicController;
import com.autocinematic.command.AutoCinematicCommands;
import com.autocinematic.config.AutoCinematicConfig;
import com.autocinematic.gui.AutoCinematicConfigScreen;
import com.autocinematic.render.LetterboxOverlay;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Main client entrypoint for Auto Cinematic Camera.
 */
public class AutoCinematicClient implements ClientModInitializer {
	public static final String MOD_ID = AutoCinematicConfig.MOD_ID;
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
			Identifier.fromNamespaceAndPath(MOD_ID, "controls")
	);

	private static AutoCinematicConfig config = new AutoCinematicConfig();
	private static AutoCinematicConfig previewConfigOverride = null;
	private static Path configPath;
	private static final CinematicController controller = new CinematicController();

	private static KeyMapping toggleKey;
	private static KeyMapping openConfigKey;

	// Player state tracking for movement/rotation/damage detection
	private static boolean trackingPlayer = false;
	private static double lastPlayerX;
	private static double lastPlayerY;
	private static double lastPlayerZ;
	private static float lastPlayerYaw;
	private static float lastPlayerPitch;
	private static float lastPlayerHealth;

	// Deferred actions for commands triggered from chat screen
	private static boolean pendingOpenConfig = false;
	private static boolean pendingManualToggle = false;

	@Override
	public void onInitializeClient() {
		configPath = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json");
		config = AutoCinematicConfig.load(configPath);

		toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.autocinematic.toggle",
				InputConstants.KEY_F9,
				KEY_CATEGORY
		));

		openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.autocinematic.open_config",
				InputConstants.KEY_F10,
				KEY_CATEGORY
		));

		HudElementRegistry.addLast(
				Identifier.fromNamespaceAndPath(MOD_ID, "letterbox"),
				LetterboxOverlay::extract
		);

		ClientCommandRegistrationCallback.EVENT.register(AutoCinematicCommands::register);
		ClientTickEvents.END_CLIENT_TICK.register(AutoCinematicClient::onEndClientTick);

		LOGGER.info("Auto Cinematic Camera initialized (AFK delay: {}, mode: {})",
				AutoCinematicConfig.formatDuration(config.afkDelaySeconds),
				config.cameraMode.id());
	}

	private static void onEndClientTick(Minecraft client) {
		if (pendingOpenConfig) {
			pendingOpenConfig = false;
			if (client.gui.screen() == null) {
				client.gui.setScreen(new AutoCinematicConfigScreen(null));
			}
		}

		while (openConfigKey != null && openConfigKey.consumeClick()) {
			if (client.gui.screen() == null) {
				controller.requestSmoothExit();
				client.gui.setScreen(new AutoCinematicConfigScreen(null));
			}
		}

		LocalPlayer player = client.player;
		if (pendingManualToggle) {
			pendingManualToggle = false;
			if (player != null && client.level != null) {
				controller.toggleManual(player.getYRot(), config);
			}
		}

		while (toggleKey != null && toggleKey.consumeClick()) {
			if (player != null && client.level != null && client.gui.screen() == null) {
				controller.toggleManual(player.getYRot(), config);
			}
		}

		boolean inWorld = player != null && client.level != null && player.isAlive() && !player.isSleeping();
		if (!inWorld) {
			trackingPlayer = false;
			controller.tick(config, false, client.isPaused(), client.gui.screen() != null, false, false, 0.0f);
			return;
		}

		double px = player.getX();
		double py = player.getY();
		double pz = player.getZ();
		float yaw = player.getYRot();
		float pitch = player.getXRot();
		float health = player.getHealth();

		boolean movedOrRotated = false;
		boolean damaged = player.hurtTime > 0;

		if (trackingPlayer) {
			double dx = px - lastPlayerX;
			double dy = py - lastPlayerY;
			double dz = pz - lastPlayerZ;
			double distSq = dx * dx + dy * dy + dz * dz;
			float yawDelta = Math.abs(yaw - lastPlayerYaw);
			float pitchDelta = Math.abs(pitch - lastPlayerPitch);

			if (distSq > 1.0e-4 || yawDelta > 0.05f || pitchDelta > 0.05f) {
				movedOrRotated = true;
			}
			if (health < lastPlayerHealth - 0.01f) {
				damaged = true;
			}
		}

		lastPlayerX = px;
		lastPlayerY = py;
		lastPlayerZ = pz;
		lastPlayerYaw = yaw;
		lastPlayerPitch = pitch;
		lastPlayerHealth = health;
		trackingPlayer = true;

		boolean screenOpen = client.gui.screen() != null;
		AutoCinematicConfig activeCfg = getConfig();
		controller.tick(activeCfg, true, client.isPaused(), screenOpen, movedOrRotated, damaged, yaw);
	}

	public static AutoCinematicConfig getConfig() {
		return previewConfigOverride != null ? previewConfigOverride : config;
	}

	public static AutoCinematicConfig getSavedConfig() {
		return config;
	}

	public static void setPreviewConfigOverride(AutoCinematicConfig override) {
		previewConfigOverride = override;
	}

	public static void saveConfig() {
		if (configPath != null) {
			config.save(configPath);
		}
	}

	public static CinematicController getController() {
		return controller;
	}

	public static boolean isModKey(KeyEvent keyEvent) {
		return (toggleKey != null && toggleKey.matches(keyEvent))
				|| (openConfigKey != null && openConfigKey.matches(keyEvent));
	}

	public static boolean shouldHideFirstPersonHand() {
		return controller.getTransitionWeight() > 0.05f;
	}

	public static boolean shouldSuppressVanillaHud(Minecraft client) {
		return config.autoHideHud
				&& controller.getTransitionWeight() > 0.15f
				&& client.gui.screen() == null;
	}

	public static void scheduleOpenConfig() {
		pendingOpenConfig = true;
	}

	public static void scheduleManualToggle() {
		pendingManualToggle = true;
	}
}
