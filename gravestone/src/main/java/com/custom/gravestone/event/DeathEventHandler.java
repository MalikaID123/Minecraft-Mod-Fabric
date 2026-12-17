package com.custom.gravestone.event;

import com.custom.gravestone.GravestoneMod;
import com.custom.gravestone.block.GraveStoneBlock;
import com.custom.gravestone.block.entity.GraveStoneBlockEntity;
import com.custom.gravestone.config.GravestoneConfig;
import com.custom.gravestone.death.DeathManager;
import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.item.ObituaryItem;
import com.custom.gravestone.registry.ModRegistry;
import com.custom.gravestone.util.GraveUtils;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.Fluids;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Menangani seluruh siklus kematian pemain, penempatan makam, pengiriman Obituary saat respawn,
 * serta proteksi & pemulihan item saat makam dibongkar.
 */
public final class DeathEventHandler {
    private static final Map<UUID, DeathRecord> PENDING_OBITUARIES = new ConcurrentHashMap<>();

    private DeathEventHandler() {
    }

    public static void registerFabricEvents() {
        // 1. Pindahkan item Obituary dari player lama ke player baru saat respawn setelah mati
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            if (alive || !GravestoneConfig.get().enableObituary) {
                return;
            }
            if (isKeepInventory(newPlayer.level())) {
                return;
            }

            NonNullList<ItemStack> oldMain = oldPlayer.getInventory().getNonEquipmentItems();
            for (int i = 0; i < oldMain.size(); i++) {
                ItemStack stack = oldMain.get(i);
                if (stack.getItem() instanceof ObituaryItem) {
                    newPlayer.getInventory().add(stack.copy());
                    oldMain.set(i, ItemStack.EMPTY);
                }
            }
        });

        // 2. Proteksi pemilik makam & pemulihan item saat blok Gravestone dibongkar pemain
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (!state.is(ModRegistry.GRAVESTONE_BLOCK)) {
                return true;
            }
            if (!GraveUtils.canBreakGrave(level, player, pos)) {
                return false;
            }
            if (level instanceof ServerLevel serverLevel
                && player instanceof ServerPlayer serverPlayer
                && blockEntity instanceof GraveStoneBlockEntity grave) {
                GraveStoneBlock.handlePlayerGravePickup(serverLevel, pos, serverPlayer, grave, false);
            }
            return true;
        });
    }

    /**
     * Dipanggil dari {@code PlayerDeathDropMixin} tepat sebelum {@code Inventory.dropAll()}
     * (setelah pemeriksaan {@code KEEP_INVENTORY} dan penghancuran item Curse of Vanishing).
     *
     * @return {@code true} bila makam berhasil dipasang dan drop vanilla harus dibatalkan;
     *         {@code false} bila makam gagal dipasang (item dibiarkan drop normal agar tidak hilang).
     */
    public static boolean handlePlayerDeathDrops(ServerPlayer player, ServerLevel level) {
        if (isKeepInventory(level)) {
            return false;
        }

        DeathRecord death = DeathRecord.fromPlayer(player);
        DeathManager.saveDeath(level, death);

        if (GravestoneConfig.get().enableObituary) {
            PENDING_OBITUARIES.put(player.getUUID(), death);
        }

        BlockPos gravePos = GraveUtils.getGraveStoneLocation(level, death.getBlockPos());
        if (gravePos == null) {
            GravestoneMod.LOGGER.info("Makam milik '{}' tidak dapat ditempatkan (tidak ada ruang kosong)", death.getPlayerName());
            GravestoneMod.LOGGER.info("Death ID milik '{}' adalah {}", death.getPlayerName(), death.getId());
            return false;
        }

        boolean waterlogged = level.getFluidState(gravePos).getType() == Fluids.WATER;
        Direction facing = player.getDirection().getOpposite();
        if (!facing.getAxis().isHorizontal()) {
            facing = Direction.NORTH;
        }

        BlockState graveState = ModRegistry.GRAVESTONE_BLOCK.defaultBlockState()
            .setValue(GraveStoneBlock.FACING, facing)
            .setValue(GraveStoneBlock.WATERLOGGED, waterlogged);

        level.setBlockAndUpdate(gravePos, graveState);

        BlockPos belowPos = gravePos.below();
        if (!level.isOutsideBuildHeight(belowPos) && GraveUtils.isReplaceable(level, belowPos)) {
            level.setBlockAndUpdate(belowPos, Blocks.DIRT.defaultBlockState());
        }

        BlockEntity be = level.getBlockEntity(gravePos);
        if (!(be instanceof GraveStoneBlockEntity grave)) {
            GravestoneMod.LOGGER.info("Makam milik '{}' gagal diisi item (BlockEntity tidak ditemukan)", death.getPlayerName());
            GravestoneMod.LOGGER.info("Death ID milik '{}' adalah {}", death.getPlayerName(), death.getId());
            return false;
        }

        grave.setDeath(death);

        // Kosongkan inventaris dan equipment pemain karena seluruh item sudah tersimpan di makam
        clearPlayerInventory(player);
        return true;
    }

    /**
     * Dipanggil di akhir {@code Player.dropEquipment(ServerLevel)} setelah drop/clear selesai,
     * menaruh item Obituary baru ke inventaris pemain lama agar ikut tersalin saat respawn
     * (termasuk bila pemain disconnect di layar kematian sebelum klik Respawn).
     */
    public static void finalizePendingObituary(ServerPlayer player) {
        DeathRecord pending = PENDING_OBITUARIES.remove(player.getUUID());
        if (pending == null || !GravestoneConfig.get().enableObituary) {
            return;
        }
        ItemStack obituaryStack = ModRegistry.OBITUARY_ITEM.toStack(pending);
        player.getInventory().add(obituaryStack);
    }

    private static void clearPlayerInventory(ServerPlayer player) {
        player.getInventory().clearContent();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        player.getInventory().setChanged();
    }

    public static boolean isKeepInventory(ServerLevel level) {
        try {
            return Boolean.TRUE.equals(level.getGameRules().get(GameRules.KEEP_INVENTORY));
        } catch (Exception ignored) {
            return false;
        }
    }
}
