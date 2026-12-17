package com.custom.gravestone.network;

import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.registry.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Paket S2C yang dikirim server saat pemain mengklik-kanan item Obituary untuk membuka layar ObituaryScreen di client.
 */
public record OpenObituaryPayload(DeathRecord death) implements CustomPacketPayload {
    public static final Type<OpenObituaryPayload> TYPE = new Type<>(ModRegistry.id("open_obituary"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenObituaryPayload> STREAM_CODEC =
        StreamCodec.composite(
            DeathRecord.STREAM_CODEC,
            OpenObituaryPayload::death,
            OpenObituaryPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
