package com.custom.dynamicthirdperson.render;

/**
 * Akses state tambahan pada LivingEntityRenderState untuk menandai LocalPlayer
 * saat menghitung transparansi karakter dekat tembok.
 */
public interface PlayerFadeStateAccess {
    boolean dynamicthirdperson$isLocalPlayer();

    void dynamicthirdperson$setLocalPlayer(boolean localPlayer);
}
