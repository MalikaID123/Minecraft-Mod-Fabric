package com.custom.gravestone.mixin;

import com.custom.gravestone.event.DeathEventHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin pada {@link Player#dropEquipment(ServerLevel)} untuk menangkap inventaris pemain tepat
 * setelah pemeriksaan {@code KEEP_INVENTORY} dan {@code destroyVanishingCursedItems()}, namun sebelum
 * item dijatuhkan ke tanah oleh {@code Inventory.dropAll()}.
 */
@Mixin(Player.class)
public abstract class PlayerDeathDropMixin {

    @Inject(
        method = "dropEquipment(Lnet/minecraft/server/level/ServerLevel;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;dropAll()V"
        ),
        cancellable = true
    )
    private void gravestone$captureDeathDrops(ServerLevel level, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer serverPlayer) {
            if (DeathEventHandler.handlePlayerDeathDrops(serverPlayer, level)) {
                DeathEventHandler.finalizePendingObituary(serverPlayer);
                ci.cancel();
            }
        }
    }

    @Inject(
        method = "dropEquipment(Lnet/minecraft/server/level/ServerLevel;)V",
        at = @At("TAIL")
    )
    private void gravestone$finalizePendingObituaryIfNotCancelled(ServerLevel level, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer serverPlayer) {
            DeathEventHandler.finalizePendingObituary(serverPlayer);
        }
    }
}
