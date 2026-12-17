package com.custom.dynamicthirdperson.mixin;

import com.custom.dynamicthirdperson.render.PlayerFadeStateAccess;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Menyimpan penanda apakah state entitas yang dirender milik LocalPlayer.
 */
@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements PlayerFadeStateAccess {
    @Unique
    private boolean dynamicthirdperson$localPlayer;

    @Override
    public boolean dynamicthirdperson$isLocalPlayer() {
        return this.dynamicthirdperson$localPlayer;
    }

    @Override
    public void dynamicthirdperson$setLocalPlayer(boolean localPlayer) {
        this.dynamicthirdperson$localPlayer = localPlayer;
    }
}
