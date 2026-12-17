package com.custom.gravestone;

import com.custom.gravestone.command.RestoreCommand;
import com.custom.gravestone.config.GravestoneConfig;
import com.custom.gravestone.event.DeathEventHandler;
import com.custom.gravestone.network.OpenObituaryPayload;
import com.custom.gravestone.registry.ModRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entrypoint utama (common/server) mod Gravestone untuk Minecraft 26.3 Fabric.
 */
public final class GravestoneMod implements ModInitializer {
    public static final String MOD_ID = "gravestone";
    public static final Logger LOGGER = LoggerFactory.getLogger("Gravestone");

    @Override
    public void onInitialize() {
        GravestoneConfig.get();
        ModRegistry.initialize();

        PayloadTypeRegistry.clientboundPlay().register(
            OpenObituaryPayload.TYPE,
            OpenObituaryPayload.STREAM_CODEC
        );

        DeathEventHandler.registerFabricEvents();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            RestoreCommand.register(dispatcher)
        );

        LOGGER.info("Gravestone Mod initialized for Minecraft 26.3 (Fabric).");
    }
}
