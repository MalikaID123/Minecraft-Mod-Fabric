package com.custom.gravestone;

import com.custom.gravestone.client.gui.ObituaryScreen;
import com.custom.gravestone.client.render.GravestoneBlockEntityRenderer;
import com.custom.gravestone.client.render.PlayerGhostRenderer;
import com.custom.gravestone.network.OpenObituaryPayload;
import com.custom.gravestone.registry.ModRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;

/**
 * Entrypoint sisi client mod Gravestone: mendaftarkan BlockEntityRenderer,
 * EntityRenderer Player Ghost, dan penerima paket S2C OpenObituaryPayload.
 */
public final class GravestoneClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(ModRegistry.GRAVESTONE_BLOCK_ENTITY, GravestoneBlockEntityRenderer::new);
        EntityRenderers.register(ModRegistry.PLAYER_GHOST, PlayerGhostRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(OpenObituaryPayload.TYPE, (payload, context) -> {
            context.client().execute(() ->
                context.client().gui.setScreen(new ObituaryScreen(payload.death()))
            );
        });
    }
}
