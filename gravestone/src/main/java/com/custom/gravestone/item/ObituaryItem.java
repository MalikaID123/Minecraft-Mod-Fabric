package com.custom.gravestone.item;

import com.custom.gravestone.death.DeathManager;
import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.network.OpenObituaryPayload;
import com.custom.gravestone.registry.ModRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Item Obituary yang diberikan saat pemain respawn setelah mati.
 * - Klik-kanan biasa: membuka layar Obituary GUI (info lokasi, 3D preview player, dan daftar item).
 * - Shift + Klik-kanan (OP/Admin): menampilkan tautan chat cepat /restore [Replace] dan [Add].
 */
public class ObituaryItem extends Item {

    public ObituaryItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = serverPlayer.getItemInHand(hand);
        DeathRecord death = fromStack(serverPlayer, stack);
        if (death == null) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.gravestone.death_not_found"));
            return InteractionResult.SUCCESS;
        }

        if (serverPlayer.isShiftKeyDown()) {
            if (serverPlayer.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                sendAdminRestoreLinks(serverPlayer, death);
            }
        } else {
            ServerPlayNetworking.send(serverPlayer, new OpenObituaryPayload(death));
        }

        return InteractionResult.SUCCESS;
    }

    private static void sendAdminRestoreLinks(ServerPlayer player, DeathRecord death) {
        String id = death.getId().toString();

        Component replaceButton = ComponentUtils.wrapInSquareBrackets(
            Component.translatable("message.gravestone.restore.replace")
        ).withStyle(style -> style
            .withColor(ChatFormatting.GREEN)
            .withClickEvent(new ClickEvent.SuggestCommand("/restore @s " + id + " replace"))
            .withHoverEvent(new HoverEvent.ShowText(
                Component.translatable("message.gravestone.restore.replace.description")
            ))
        );

        Component addButton = ComponentUtils.wrapInSquareBrackets(
            Component.translatable("message.gravestone.restore.add")
        ).withStyle(style -> style
            .withColor(ChatFormatting.GREEN)
            .withClickEvent(new ClickEvent.SuggestCommand("/restore @s " + id + " add"))
            .withHoverEvent(new HoverEvent.ShowText(
                Component.translatable("message.gravestone.restore.add.description")
            ))
        );

        player.sendSystemMessage(
            Component.translatable("message.gravestone.restore")
                .append(" ")
                .append(replaceButton)
                .append(" ")
                .append(addButton)
        );
    }

    public DeathRecord fromStack(ServerPlayer player, ItemStack stack) {
        ObituaryData data = stack.get(ModRegistry.OBITUARY_DATA);
        if (data == null) {
            return null;
        }
        return DeathManager.getDeath(player.level(), data.playerUuid(), data.deathId());
    }

    public UUID getDeathId(ItemStack stack) {
        ObituaryData data = stack.get(ModRegistry.OBITUARY_DATA);
        return data != null ? data.deathId() : null;
    }

    public ItemStack toStack(DeathRecord death) {
        ItemStack stack = new ItemStack(this);
        stack.set(ModRegistry.OBITUARY_DATA, new ObituaryData(death.getPlayerUuid(), death.getId()));
        return stack;
    }
}
