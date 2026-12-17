package com.custom.autorefill.mixin;

import com.custom.autorefill.runtime.AutoRefillController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.world.entity.EntityEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Shadow
    private ClientLevel level;

    /**
     * Mendeteksi aktivasi/pecahnya Totem of Undying (EntityEvent.PROTECTED_FROM_DEATH = 35)
     * untuk pemain lokal. Injeksi di TAIL menjamin eksekusi sudah berada di main client thread.
     */
    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void autorefill$onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (packet.getEventId() != EntityEvent.PROTECTED_FROM_DEATH || this.level == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && packet.getEntity(this.level) == client.player) {
            AutoRefillController.onTotemPopped(client);
        }
    }

    /**
     * Memicu respons sub-tick segera setelah server memperbarui slot container/inventory pemain.
     */
    @Inject(method = "handleContainerSetSlot", at = @At("TAIL"))
    private void autorefill$onContainerSetSlot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        AutoRefillController.onSlotPacketReceived(Minecraft.getInstance());
    }

    @Inject(method = "handleSetPlayerInventory", at = @At("TAIL"))
    private void autorefill$onSetPlayerInventory(ClientboundSetPlayerInventoryPacket packet, CallbackInfo ci) {
        AutoRefillController.onSlotPacketReceived(Minecraft.getInstance());
    }

    @Inject(method = "handleContainerContent", at = @At("TAIL"))
    private void autorefill$onContainerContent(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        AutoRefillController.onSlotPacketReceived(Minecraft.getInstance());
    }
}
