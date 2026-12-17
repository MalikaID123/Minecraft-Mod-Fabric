package com.custom.gravestone.command;

import com.custom.gravestone.death.DeathManager;
import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.death.InventoryRestoreLogic;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * Perintah admin {@code /restore <target> <death_id> <replace|add>} untuk memulihkan
 * inventaris pemain dari riwayat kematian yang tersimpan di {@link DeathManager}.
 */
public final class RestoreCommand {
    private static final SuggestionProvider<CommandSourceStack> DEATH_ID_SUGGESTIONS = (ctx, builder) -> {
        try {
            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
            List<String> ids = DeathManager.listDeathIds(target.level(), target.getUUID())
                .stream()
                .map(UUID::toString)
                .toList();
            return SharedSuggestionProvider.suggest(ids, builder);
        } catch (CommandSyntaxException ignored) {
            return builder.buildFuture();
        }
    };

    private RestoreCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("restore")
                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .then(
                    Commands.argument("target", EntityArgument.player())
                        .then(
                            Commands.argument("death_id", UuidArgument.uuid())
                                .suggests(DEATH_ID_SUGGESTIONS)
                                .then(Commands.literal("replace").executes(RestoreCommand::executeReplace))
                                .then(Commands.literal("add").executes(RestoreCommand::executeAdd))
                        )
                )
        );
    }

    private static int executeReplace(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID deathId = UuidArgument.getUuid(ctx, "death_id");
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        DeathRecord death = DeathManager.findDeathById(target.level(), deathId);
        if (death == null) {
            ctx.getSource().sendFailure(
                Component.translatable("message.gravestone.death_id_not_found", deathId.toString())
            );
            return 0;
        }

        target.getInventory().clearContent();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            target.setItemSlot(slot, ItemStack.EMPTY);
        }

        NonNullList<ItemStack> overflow = InventoryRestoreLogic.restoreIntoPlayerInventory(target, death.copy());
        for (ItemStack stack : overflow) {
            if (!stack.isEmpty()) {
                target.drop(stack, false, Prediction.SERVER_ONLY);
            }
        }

        ctx.getSource().sendSuccess(
            () -> Component.translatable("message.gravestone.restore.success", target.getDisplayName()),
            true
        );
        return 1;
    }

    private static int executeAdd(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID deathId = UuidArgument.getUuid(ctx, "death_id");
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        DeathRecord death = DeathManager.findDeathById(target.level(), deathId);
        if (death == null) {
            ctx.getSource().sendFailure(
                Component.translatable("message.gravestone.death_id_not_found", deathId.toString())
            );
            return 0;
        }

        NonNullList<ItemStack> overflow = InventoryRestoreLogic.addAllToPlayerInventory(target, death);
        for (ItemStack stack : overflow) {
            if (!stack.isEmpty()) {
                target.drop(stack, false, Prediction.SERVER_ONLY);
            }
        }

        ctx.getSource().sendSuccess(
            () -> Component.translatable("message.gravestone.restore.success", target.getDisplayName()),
            true
        );
        return 1;
    }
}
