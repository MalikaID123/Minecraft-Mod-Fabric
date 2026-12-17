package com.custom.gravestone.client.gui;

import com.custom.gravestone.death.DeathRecord;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Entitas pemain tiruan client-side untuk menampilkan preview 3D pemain lengkap
 * beserta skin, layer outer skin, dan equipment pada layar ObituaryScreen.
 */
public class DummyPlayer extends RemotePlayer {
    private static final AtomicInteger NEXT_DUMMY_ID = new AtomicInteger(-1);

    private final UUID skinUuid;
    private final byte modelCustomization;

    public DummyPlayer(ClientLevel level, DeathRecord death) {
        super(level, new GameProfile(
            death.getPlayerUuid() != null ? death.getPlayerUuid() : UUID.randomUUID(),
            death.getPlayerName().isEmpty() ? "Player" : death.getPlayerName()
        ));
        this.setId(allocateDummyEntityId());
        this.setPos(death.getPosition());
        this.skinUuid = death.getPlayerUuid();
        this.modelCustomization = death.getModelCustomization();

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack eq = death.getEquipment(slot);
            if (eq != null && !eq.isEmpty()) {
                this.setItemSlot(slot, eq.copy());
            }
        }
    }

    private static int allocateDummyEntityId() {
        int id = NEXT_DUMMY_ID.getAndDecrement();
        if (id >= 0) {
            NEXT_DUMMY_ID.set(-2);
            return -1;
        }
        return id;
    }

    @Override
    public boolean isSpectator() {
        return false;
    }

    @Override
    public boolean isModelPartShown(PlayerModelPart part) {
        return (this.modelCustomization & part.getMask()) == part.getMask();
    }

    @Override
    public PlayerSkin getSkin() {
        if (this.skinUuid != null && !DeathRecord.EMPTY_UUID.equals(this.skinUuid)) {
            return Minecraft.getInstance()
                .playerSkinRenderCache()
                .getOrDefault(ResolvableProfile.createUnresolved(this.skinUuid))
                .playerSkin();
        }
        return super.getSkin();
    }
}
