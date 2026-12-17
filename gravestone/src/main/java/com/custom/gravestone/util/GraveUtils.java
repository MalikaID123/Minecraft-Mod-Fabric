package com.custom.gravestone.util;

import com.custom.gravestone.block.entity.GraveStoneBlockEntity;
import com.custom.gravestone.config.GravestoneConfig;
import com.custom.gravestone.death.DeathRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Utilitas pencarian lokasi makam, pengecekan blok replaceable, format tanggal, dan izin membongkar makam.
 */
public final class GraveUtils {

    private GraveUtils() {
    }

    public static BlockPos getGraveStoneLocation(Level level, BlockPos deathPos) {
        int minY = level.getMinY();
        int maxY = level.getMaxY();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(deathPos.getX(), deathPos.getY(), deathPos.getZ());

        Integer foundY = GravePlacementHelper.findPlacementY(deathPos.getY(), minY, maxY, y -> {
            cursor.setY(y);
            return isReplaceable(level, cursor);
        });
        if (foundY == null) {
            return null;
        }
        return new BlockPos(deathPos.getX(), foundY, deathPos.getZ());
    }

    public static boolean isReplaceable(Level level, BlockPos pos) {
        if (level.isEmptyBlock(pos)) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        List<String> specs = GravestoneConfig.get().replaceableBlocks;
        for (String spec : specs) {
            if (matchesBlockSpec(state, spec)) {
                return true;
            }
        }
        return false;
    }

    public static boolean matchesBlockSpec(BlockState state, String spec) {
        if (spec == null || spec.isBlank()) {
            return false;
        }
        String trimmed = spec.trim();
        if (trimmed.startsWith("#")) {
            Identifier tagId = Identifier.tryParse(trimmed.substring(1));
            if (tagId == null) {
                return false;
            }
            TagKey<Block> tagKey = TagKey.create(Registries.BLOCK, tagId);
            return state.is(tagKey);
        }
        Identifier blockId = Identifier.tryParse(trimmed);
        if (blockId == null) {
            return false;
        }
        Block target = BuiltInRegistries.BLOCK.getOptional(blockId).orElse(null);
        return target != null && state.is(target);
    }

    public static MutableComponent formatDate(long timestamp) {
        if (timestamp <= 0L) {
            return null;
        }
        String pattern = Component.translatable("gui.gravestone.date_format").getString();
        SimpleDateFormat fmt;
        try {
            fmt = new SimpleDateFormat(pattern);
        } catch (IllegalArgumentException ignored) {
            fmt = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss");
        }
        return Component.literal(fmt.format(new Date(timestamp)));
    }

    public static boolean canBreakGrave(BlockGetter level, Player player, BlockPos pos) {
        if (!GravestoneConfig.get().onlyOwnersCanBreak) {
            return true;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof GraveStoneBlockEntity grave)) {
            return true;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (serverPlayer.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                return true;
            }
        } else if (player.isCreative()) {
            // Di client, pemain creative/OP tidak diblokir getDestroyProgress; verifikasi final tetap di server
            return true;
        }

        UUID owner = grave.getDeath().getPlayerUuid();
        if (DeathRecord.EMPTY_UUID.equals(owner)) {
            return true;
        }
        return player.getUUID().equals(owner);
    }
}
