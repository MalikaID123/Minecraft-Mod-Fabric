package com.custom.durabilityguard;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/**
 * Registrasi Fabric API events untuk memblokir aksi tool/weapon pada durability 1,
 * termasuk penghentian bersih pada loop multi-block break seperti FTB Ultimine.
 */
public final class DurabilityGuardEvents {

    private DurabilityGuardEvents() {
    }

    public static void register() {
        // 1. Batalkan penghancuran blok sebelum terjadi (krusial untuk loop 64-blok FTB Ultimine)
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (DurabilityGuardLogic.isExemptCreative(player)) {
                return true;
            }
            ItemStack mainHand = player.getMainHandItem();
            if (DurabilityGuardLogic.isLockedToolOrWeapon(mainHand)) {
                DurabilityGuardFeedback.notifyToolLocked(player, mainHand);
                return false;
            }
            return true;
        });

        // 2. Cegah memulai penambangan blok saat tool/weapon sudah di durability 1
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (player.isSpectator() || DurabilityGuardLogic.isExemptCreative(player)) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            if (DurabilityGuardLogic.isLockedToolOrWeapon(held)) {
                DurabilityGuardFeedback.notifyToolLocked(player, held);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // 3. Cegah menyerang entitas dengan weapon/tool pada durability 1
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (player.isSpectator() || DurabilityGuardLogic.isExemptCreative(player)) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            if (DurabilityGuardLogic.isLockedToolOrWeapon(held)) {
                DurabilityGuardFeedback.notifyToolLocked(player, held);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // 4. Cegah interaksi entitas khusus (Brush ke Armadillo, Flint & Steel ke Creeper, Shears ke Sheep/dll.)
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (player.isSpectator() || DurabilityGuardLogic.isExemptCreative(player)) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            if (DurabilityGuardLogic.isLockedForEntityInteract(held)) {
                DurabilityGuardFeedback.notifyToolLocked(player, held);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // 5. Bersihkan cache cooldown notifikasi ketika pemain keluar dari server
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            DurabilityGuardFeedback.clearCooldown(handler.player.getUUID())
        );
    }
}
