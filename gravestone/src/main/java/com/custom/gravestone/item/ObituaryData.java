package com.custom.gravestone.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * Data component yang tertanam pada item Obituary untuk menunjuk ke file DeathRecord di server.
 */
public record ObituaryData(UUID playerUuid, UUID deathId) {
    public static final Codec<ObituaryData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        UUIDUtil.CODEC.fieldOf("player_uuid").forGetter(ObituaryData::playerUuid),
        UUIDUtil.CODEC.fieldOf("death_id").forGetter(ObituaryData::deathId)
    ).apply(instance, ObituaryData::new));

    public static final StreamCodec<ByteBuf, ObituaryData> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, ObituaryData::playerUuid,
        UUIDUtil.STREAM_CODEC, ObituaryData::deathId,
        ObituaryData::new
    );
}
