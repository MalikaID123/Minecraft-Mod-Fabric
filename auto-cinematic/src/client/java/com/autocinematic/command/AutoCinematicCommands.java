package com.autocinematic.command;

import com.autocinematic.AutoCinematicClient;
import com.autocinematic.config.AutoCinematicConfig;
import com.autocinematic.config.CameraMode;
import com.autocinematic.config.CollisionMode;
import com.autocinematic.config.CutDirectionGroup;
import com.autocinematic.config.CutFocusMode;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Client-side {@code /autocinematic} (alias {@code /acc}) command suite.
 */
public final class AutoCinematicCommands {
	private static final List<String> MODE_IDS = Arrays.stream(CameraMode.values())
			.map(CameraMode::id)
			.toList();

	private static final List<String> COLLISION_IDS = Arrays.stream(CollisionMode.values())
			.map(CollisionMode::id)
			.toList();

	private static final List<String> CUT_DIR_IDS = Arrays.stream(CutDirectionGroup.values())
			.map(CutDirectionGroup::id)
			.toList();

	private static final List<String> CUT_FOCUS_IDS = Arrays.stream(CutFocusMode.values())
			.map(CutFocusMode::id)
			.toList();

	private static final SuggestionProvider<FabricClientCommandSource> MODE_SUGGESTIONS =
			(context, builder) -> SharedSuggestionProvider.suggest(MODE_IDS, builder);

	private static final SuggestionProvider<FabricClientCommandSource> COLLISION_SUGGESTIONS =
			(context, builder) -> SharedSuggestionProvider.suggest(COLLISION_IDS, builder);

	private static final SuggestionProvider<FabricClientCommandSource> CUT_DIR_SUGGESTIONS =
			(context, builder) -> SharedSuggestionProvider.suggest(CUT_DIR_IDS, builder);

	private static final SuggestionProvider<FabricClientCommandSource> CUT_FOCUS_SUGGESTIONS =
			(context, builder) -> SharedSuggestionProvider.suggest(CUT_FOCUS_IDS, builder);

	private AutoCinematicCommands() {
	}

	public static void register(
			CommandDispatcher<FabricClientCommandSource> dispatcher,
			CommandBuildContext buildContext
	) {
		dispatcher.register(buildRoot("autocinematic"));
		dispatcher.register(buildRoot("acc"));
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> buildRoot(String literal) {
		return ClientCommands.literal(literal)
				.executes(context -> sendStatus(context.getSource()))
				.then(ClientCommands.literal("toggle").executes(context -> {
					boolean willEnter = !AutoCinematicClient.getController().isCinematicActiveOrTransitioning();
					AutoCinematicClient.scheduleManualToggle();
					context.getSource().sendFeedback(Component.translatable(
							willEnter ? "autocinematic.command.toggled_on" : "autocinematic.command.toggled_off"
					));
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommands.literal("config").executes(context -> {
					AutoCinematicClient.scheduleOpenConfig();
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommands.literal("enable").executes(context -> {
					AutoCinematicClient.getSavedConfig().enabled = true;
					AutoCinematicClient.saveConfig();
					context.getSource().sendFeedback(Component.translatable("autocinematic.command.enabled"));
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommands.literal("disable").executes(context -> {
					AutoCinematicClient.getSavedConfig().enabled = false;
					AutoCinematicClient.getController().requestSmoothExit();
					AutoCinematicClient.saveConfig();
					context.getSource().sendFeedback(Component.translatable("autocinematic.command.disabled"));
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommands.literal("delay")
						.then(ClientCommands.argument(
								"seconds",
								IntegerArgumentType.integer(
										AutoCinematicConfig.MIN_AFK_DELAY_SECONDS,
										AutoCinematicConfig.MAX_AFK_DELAY_SECONDS
								)
						).executes(context -> {
							int seconds = IntegerArgumentType.getInteger(context, "seconds");
							AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
							cfg.afkDelaySeconds = seconds;
							cfg.clamp();
							AutoCinematicClient.saveConfig();
							context.getSource().sendFeedback(Component.translatable(
									"autocinematic.command.delay_set",
									AutoCinematicConfig.formatDuration(cfg.afkDelaySeconds)
							));
							return Command.SINGLE_SUCCESS;
						})))
				.then(ClientCommands.literal("mode")
						.then(ClientCommands.argument("mode", StringArgumentType.word())
								.suggests(MODE_SUGGESTIONS)
								.executes(context -> {
									String raw = StringArgumentType.getString(context, "mode");
									CameraMode mode = CameraMode.fromId(raw);
									if (mode == null) {
										context.getSource().sendError(Component.translatable(
												"autocinematic.command.invalid_mode", raw
										));
										return 0;
									}
									AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
									cfg.cameraMode = mode;
									AutoCinematicClient.saveConfig();
									context.getSource().sendFeedback(Component.translatable(
											"autocinematic.command.mode_set",
											Component.translatable(mode.translationKey())
									));
									return Command.SINGLE_SUCCESS;
								})))
				.then(ClientCommands.literal("collision")
						.then(ClientCommands.argument("collision_mode", StringArgumentType.word())
								.suggests(COLLISION_SUGGESTIONS)
								.executes(context -> {
									String raw = StringArgumentType.getString(context, "collision_mode");
									CollisionMode mode = CollisionMode.fromId(raw);
									if (mode == null) {
										context.getSource().sendError(Component.translatable(
												"autocinematic.command.invalid_collision", raw
										));
										return 0;
									}
									AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
									cfg.collisionMode = mode;
									cfg.smartCollision = mode != CollisionMode.OFF;
									AutoCinematicClient.saveConfig();
									context.getSource().sendFeedback(Component.translatable(
											"autocinematic.command.collision_set",
											Component.translatable(mode.translationKey())
									));
									return Command.SINGLE_SUCCESS;
								})))
				.then(ClientCommands.literal("cutdir")
						.then(ClientCommands.argument("direction", StringArgumentType.word())
								.suggests(CUT_DIR_SUGGESTIONS)
								.executes(context -> {
									String raw = StringArgumentType.getString(context, "direction");
									CutDirectionGroup dir = CutDirectionGroup.fromId(raw);
									if (dir == null) {
										context.getSource().sendError(Component.translatable(
												"autocinematic.command.invalid_cutdir", raw
										));
										return 0;
									}
									AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
									cfg.randomCutDirection = dir;
									AutoCinematicClient.saveConfig();
									context.getSource().sendFeedback(Component.translatable(
											"autocinematic.command.cutdir_set",
											Component.translatable(dir.translationKey())
									));
									return Command.SINGLE_SUCCESS;
								})))
				.then(ClientCommands.literal("cutfocus")
						.then(ClientCommands.argument("focus_mode", StringArgumentType.word())
								.suggests(CUT_FOCUS_SUGGESTIONS)
								.executes(context -> {
									String raw = StringArgumentType.getString(context, "focus_mode");
									CutFocusMode focusMode = CutFocusMode.fromId(raw);
									if (focusMode == null) {
										context.getSource().sendError(Component.translatable(
												"autocinematic.command.invalid_cutfocus", raw
										));
										return 0;
									}
									AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
									cfg.randomCutFocusMode = focusMode;
									AutoCinematicClient.saveConfig();
									context.getSource().sendFeedback(Component.translatable(
											"autocinematic.command.cutfocus_set",
											Component.translatable(focusMode.translationKey())
									));
									return Command.SINGLE_SUCCESS;
								})))
				.then(ClientCommands.literal("cutspeed")
						.then(ClientCommands.argument(
								"speed",
								FloatArgumentType.floatArg(
										AutoCinematicConfig.MIN_RANDOM_CUT_SPEED,
										AutoCinematicConfig.MAX_RANDOM_CUT_SPEED
								)
						).executes(context -> {
							float speed = FloatArgumentType.getFloat(context, "speed");
							AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
							cfg.randomCutSpeed = speed;
							cfg.clamp();
							AutoCinematicClient.saveConfig();
							context.getSource().sendFeedback(Component.translatable(
									"autocinematic.command.cutspeed_set",
									String.format(Locale.ROOT, "%.1f", cfg.randomCutSpeed)
							));
							return Command.SINGLE_SUCCESS;
						})))
				.then(ClientCommands.literal("cutaccel")
						.then(ClientCommands.argument(
								"accel",
								FloatArgumentType.floatArg(
										AutoCinematicConfig.MIN_RANDOM_CUT_ACCEL,
										AutoCinematicConfig.MAX_RANDOM_CUT_ACCEL
								)
						).executes(context -> {
							float accel = FloatArgumentType.getFloat(context, "accel");
							AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
							cfg.randomCutAcceleration = accel;
							cfg.clamp();
							AutoCinematicClient.saveConfig();
							context.getSource().sendFeedback(Component.translatable(
									"autocinematic.command.cutaccel_set",
									String.format(Locale.ROOT, "%+.1f", cfg.randomCutAcceleration)
							));
							return Command.SINGLE_SUCCESS;
						})))
				.then(ClientCommands.literal("status").executes(context -> sendStatus(context.getSource())));
	}

	private static int sendStatus(FabricClientCommandSource source) {
		AutoCinematicConfig cfg = AutoCinematicClient.getSavedConfig();
		source.sendFeedback(Component.translatable(
				"autocinematic.command.status",
				cfg.enabled ? "ON" : "OFF",
				AutoCinematicClient.getController().getState().name(),
				Component.translatable(cfg.cameraMode.translationKey()),
				Component.translatable(cfg.effectiveCollisionMode().translationKey()),
				AutoCinematicConfig.formatDuration(cfg.afkDelaySeconds)
		));
		return Command.SINGLE_SUCCESS;
	}
}
