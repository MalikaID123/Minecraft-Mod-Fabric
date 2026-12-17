package com.custom.autoplace.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Invoker untuk menyinkronkan slot hotbar aktif ke server (ServerboundSetCarriedItemPacket)
 * tepat setelah silent switch pada mode gabungan Auto Place + Random Block Place.
 */
@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeInvoker {
    @Invoker("ensureHasSentCarriedItem")
    void autoplace$syncCarriedItem();
}
