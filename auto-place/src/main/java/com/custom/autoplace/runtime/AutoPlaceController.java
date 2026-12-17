package com.custom.autoplace.runtime;

import com.custom.autoplace.AutoPlaceClient;
import com.custom.autoplace.config.AutoPlaceConfig;
import com.custom.autoplace.logic.RandomBlockSelector;
import com.custom.autoplace.mixin.MultiPlayerGameModeInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * State machine client-side untuk fitur Auto Place (baik mode Off-Hand maupun mode gabungan
 * dengan Random Block Place yang mengambil block acak dari slot hotbar terpilih secara mulus).
 */
public final class AutoPlaceController {
    private static final int PENDING_TIMEOUT_TICKS = 20;
    private static final int REBREAK_GUARD_TICKS = 6;
    private static final int MAX_PENDING_QUEUE = 16;

    private static final Deque<PendingAutoPlace> pendingPlacements = new ArrayDeque<>();
    private static final Map<BlockPos, Long> protectedPositions = new HashMap<>();

    private static long tickCounter = 0L;
    private static ClientLevel lastLevel = null;
    private static boolean executingInternalPlacement = false;

    private AutoPlaceController() {
    }

    public static void reset() {
        pendingPlacements.clear();
        protectedPositions.clear();
        lastLevel = null;
        executingInternalPlacement = false;
    }

    public static boolean isExecutingInternalPlacement() {
        return executingInternalPlacement;
    }

    /**
     * Dipanggil saat {@code MultiPlayerGameMode.destroyBlock} berhasil menghancurkan block.
     * Menjadwalkan pemasangan di END_CLIENT_TICK agar paket STOP_DESTROY_BLOCK selalu terkirim terlebih dulu.
     */
    public static void onBlockDestroyed(
        Minecraft client,
        BlockPos pos,
        Direction face,
        BlockState brokenState
    ) {
        if (client == null || client.player == null || client.level == null || client.gameMode == null || pos == null) {
            return;
        }
        AutoPlaceConfig config = AutoPlaceClient.getConfig();
        if (config == null || !config.autoPlaceEnabled) {
            return;
        }
        LocalPlayer player = client.player;
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }

        BlockPos immutablePos = pos.immutable();
        for (PendingAutoPlace existing : pendingPlacements) {
            if (existing.pos.equals(immutablePos)) {
                return;
            }
        }
        while (pendingPlacements.size() >= MAX_PENDING_QUEUE) {
            pendingPlacements.pollFirst();
        }

        pendingPlacements.addLast(new PendingAutoPlace(
            immutablePos,
            face != null ? face : Direction.UP,
            brokenState,
            Math.max(0, config.placeDelayTicks),
            tickCounter + PENDING_TIMEOUT_TICKS
        ));
    }

    /**
     * Mencegah penghancuran ulang block yang baru saja dipasang oleh Auto Place selama pemain
     * masih menahan tombol serang (klik-kiri) pada posisi yang sama.
     */
    public static boolean shouldBlockReBreak(BlockPos pos, Minecraft client) {
        if (pos == null) {
            return false;
        }
        AutoPlaceConfig config = AutoPlaceClient.getConfig();
        if (config == null || !config.autoPlaceEnabled || !config.antiRebreakGuard) {
            return false;
        }
        Long expiresAt = protectedPositions.get(pos);
        if (expiresAt == null) {
            return false;
        }
        if (tickCounter > expiresAt) {
            protectedPositions.remove(pos);
            return false;
        }
        if (client != null && !client.options.keyAttack.isDown()) {
            protectedPositions.remove(pos);
            return false;
        }
        // Perpanjang proteksi secara singkat selama pemain masih menahan klik-kiri pada posisi yang sama
        protectedPositions.put(pos.immutable(), tickCounter + 2);
        return true;
    }

    /**
     * Dipanggil setiap akhir client tick untuk mengeksekusi antrean Auto Place yang siap.
     */
    public static void onEndClientTick(Minecraft client) {
        tickCounter++;

        if (client == null || client.player == null || client.level == null || client.gameMode == null) {
            if (lastLevel != null || !pendingPlacements.isEmpty() || !protectedPositions.isEmpty()) {
                reset();
            }
            return;
        }

        LocalPlayer player = client.player;
        if (client.level != lastLevel || !player.isAlive() || player.isSpectator()) {
            reset();
            lastLevel = client.level;
            return;
        }
        lastLevel = client.level;

        // Bersihkan proteksi re-break jika tombol klik-kiri dilepas atau sudah kedaluwarsa
        if (!protectedPositions.isEmpty()) {
            if (!client.options.keyAttack.isDown()) {
                protectedPositions.clear();
            } else {
                protectedPositions.entrySet().removeIf(entry -> tickCounter > entry.getValue());
            }
        }

        AutoPlaceConfig config = AutoPlaceClient.getConfig();
        if (config == null || !config.autoPlaceEnabled) {
            pendingPlacements.clear();
            return;
        }

        if (pendingPlacements.isEmpty()) {
            return;
        }

        // Jangan mengeksekusi Auto Place saat pemain membuka GUI/Inventory
        if (client.gui.screen() != null) {
            pendingPlacements.clear();
            return;
        }

        Iterator<PendingAutoPlace> it = pendingPlacements.iterator();
        while (it.hasNext()) {
            PendingAutoPlace task = it.next();
            if (tickCounter > task.expiresAtTick) {
                it.remove();
                continue;
            }
            if (task.remainingDelayTicks > 0) {
                task.remainingDelayTicks--;
                continue;
            }

            it.remove();
            executeAutoPlace(client, player, client.level, config, task);
        }
    }

    private static void executeAutoPlace(
        Minecraft client,
        LocalPlayer player,
        ClientLevel level,
        AutoPlaceConfig config,
        PendingAutoPlace task
    ) {
        if (!level.getBlockState(task.pos).canBeReplaced()) {
            return;
        }
        if (!player.isWithinBlockInteractionRange(task.pos, 1.0)) {
            return;
        }

        BlockHitResult hitResult = new BlockHitResult(
            Vec3.atCenterOf(task.pos),
            task.face,
            task.pos,
            false
        );

        Block excludedBlock = (config.skipSameBlock && task.brokenState != null)
            ? task.brokenState.getBlock()
            : null;

        // 1. Mode gabungan: Auto Place + Random Block Place aktif -> ambil block acak langsung dari hotbar terpilih
        if (config.isCombinedRandomAutoPlaceActive()) {
            Inventory inventory = player.getInventory();
            int chosenSlot = RandomBlockController.pickNextHotbarSlot(config, inventory, excludedBlock);
            if (chosenSlot != RandomBlockSelector.NOT_FOUND) {
                placeFromHotbarSlotWithoutScrambling(client, player, inventory, chosenSlot, hitResult, config, task.pos);
                return;
            }
            // Fallback ke Off-Hand jika seluruh slot hotbar terpilih kosong / bukan block
        }

        // 2. Mode standar: pasang block yang berada di Off-Hand
        ItemStack offhand = player.getOffhandItem();
        if (!RandomBlockController.isPlaceableBlock(offhand)) {
            return;
        }
        if (excludedBlock != null && ((BlockItem) offhand.getItem()).getBlock() == excludedBlock) {
            return;
        }

        executingInternalPlacement = true;
        try {
            InteractionResult result = client.gameMode.useItemOn(player, InteractionHand.OFF_HAND, hitResult);
            if (result != null && result.consumesAction()) {
                if (config.swingHandOnAutoPlace) {
                    player.swing(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, false);
                }
                if (config.antiRebreakGuard) {
                    protectPosition(task.pos);
                }
            }
        } finally {
            executingInternalPlacement = false;
        }
    }

    /**
     * Memasang block dari slot hotbar terpilih dengan silent switch slot -> useItemOn(MAIN_HAND)
     * -> kembalikan slot asal + sinkronisasi paket, sehingga posisi item di hotbar dan tool di
     * Main Hand tetap aman dan tidak teracak.
     */
    private static void placeFromHotbarSlotWithoutScrambling(
        Minecraft client,
        LocalPlayer player,
        Inventory inventory,
        int chosenSlot,
        BlockHitResult hitResult,
        AutoPlaceConfig config,
        BlockPos pos
    ) {
        int originalSlot = inventory.getSelectedSlot();
        executingInternalPlacement = true;
        try {
            if (chosenSlot != originalSlot) {
                inventory.setSelectedSlot(chosenSlot);
            }
            InteractionResult result = client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);
            if (result != null && result.consumesAction()) {
                if (config.swingHandOnAutoPlace) {
                    player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
                }
                if (config.antiRebreakGuard) {
                    protectPosition(pos);
                }
            }
        } finally {
            if (inventory.getSelectedSlot() != originalSlot) {
                inventory.setSelectedSlot(originalSlot);
            }
            ((MultiPlayerGameModeInvoker) client.gameMode).autoplace$syncCarriedItem();
            executingInternalPlacement = false;
        }
    }

    private static void protectPosition(BlockPos pos) {
        protectedPositions.put(pos.immutable(), tickCounter + REBREAK_GUARD_TICKS);
    }

    private static final class PendingAutoPlace {
        final BlockPos pos;
        final Direction face;
        final BlockState brokenState;
        int remainingDelayTicks;
        final long expiresAtTick;

        PendingAutoPlace(
            BlockPos pos,
            Direction face,
            BlockState brokenState,
            int remainingDelayTicks,
            long expiresAtTick
        ) {
            this.pos = pos;
            this.face = face;
            this.brokenState = brokenState;
            this.remainingDelayTicks = remainingDelayTicks;
            this.expiresAtTick = expiresAtTick;
        }
    }
}
