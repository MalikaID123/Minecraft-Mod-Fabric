package com.custom.durabilityguard;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Memberikan notifikasi Action Bar & suara peringatan lembut dengan cooldown anti-spam
 * saat tool/weapon terkunci atau armor dinonaktifkan di durability 1.
 */
public final class DurabilityGuardFeedback {
    public static final long COOLDOWN_MS = 1_500L;

    private static final Map<UUID, Long> LAST_NOTIFY_MS = new ConcurrentHashMap<>();

    private DurabilityGuardFeedback() {
    }

    public static void notifyToolLocked(Player player, ItemStack stack) {
        notifyWithMessage(
            player,
            Component.translatable("message.durabilityguard.tool_locked", stack.getHoverName())
                .withStyle(ChatFormatting.RED)
        );
    }

    public static void notifyArmorDepleted(Player player, ItemStack stack) {
        notifyWithMessage(
            player,
            Component.translatable("message.durabilityguard.armor_depleted", stack.getHoverName())
                .withStyle(ChatFormatting.GOLD)
        );
    }

    public static void notifyItemProtectedAtOne(Player player, ItemStack stack) {
        if (DurabilityGuardLogic.isArmor(stack)) {
            notifyArmorDepleted(player, stack);
        } else {
            notifyToolLocked(player, stack);
        }
    }

    private static void notifyWithMessage(Player player, Component message) {
        if (player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!tryAcquireCooldown(player.getUUID(), now, COOLDOWN_MS, LAST_NOTIFY_MS)) {
            return;
        }

        player.sendOverlayMessage(message);

        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundSoundPacket(
                SoundEvents.NOTE_BLOCK_BASS,
                SoundSource.PLAYERS,
                serverPlayer.getX(),
                serverPlayer.getY(),
                serverPlayer.getZ(),
                0.4f,
                0.75f,
                serverPlayer.getRandom().nextLong()
            ));
        } else if (player.level().isClientSide()) {
            player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.4f, 0.75f);
        }
    }

    static boolean tryAcquireCooldown(UUID playerId, long nowMs, long cooldownMs, Map<UUID, Long> store) {
        Long previous = store.get(playerId);
        if (previous != null && (nowMs - previous) < cooldownMs) {
            return false;
        }
        store.put(playerId, nowMs);
        return true;
    }

    public static void clearCooldown(UUID playerId) {
        LAST_NOTIFY_MS.remove(playerId);
    }
}
