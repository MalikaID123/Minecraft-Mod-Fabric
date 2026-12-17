package com.custom.autorefill.runtime;

import com.custom.autorefill.AutoRefillClient;
import com.custom.autorefill.config.AutoRefillConfig;
import com.custom.autorefill.config.StackPreference;
import com.custom.autorefill.config.TotemMode;
import com.custom.autorefill.logic.AutoRefillLogic;
import com.custom.autorefill.logic.ItemMatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

/**
 * State machine client-side yang mengatur seluruh deteksi konsumsi block/item,
 * pemecahan Totem (reaktif), serta mode opsional Auto-Equip Totem proaktif.
 */
public final class AutoRefillController {
    private static final int USE_WATCH_WINDOW_TICKS = 10;
    private static final int CONTINUOUS_USE_WATCH_WINDOW_TICKS = 12;
    private static final int PENDING_REFILL_TIMEOUT_TICKS = 20;
    private static final int PENDING_TOTEM_TIMEOUT_TICKS = 25;
    private static final int PROACTIVE_TOTEM_COOLDOWN_TICKS = 5;
    private static final int DROP_SUPPRESSION_TICKS = 3;

    private static final Map<InteractionHand, PendingRefill> pendingRefills = new EnumMap<>(InteractionHand.class);
    private static final Map<InteractionHand, ActiveUseWatch> activeUseWatches = new EnumMap<>(InteractionHand.class);
    private static PendingTotemRefill pendingTotemRefill = null;

    private static long tickCounter = 0L;
    private static long lastDropTick = -100L;
    private static int proactiveTotemCooldown = 0;

    private static ClientLevel lastLevel = null;
    private static int lastSelectedSlot = -1;
    private static ItemStack lastMainHandSnapshot = ItemStack.EMPTY;
    private static ItemStack lastOffhandSnapshot = ItemStack.EMPTY;

    private AutoRefillController() {
    }

    public static void reset() {
        pendingRefills.clear();
        activeUseWatches.clear();
        pendingTotemRefill = null;
        proactiveTotemCooldown = 0;
        lastDropTick = -100L;
        lastLevel = null;
        lastSelectedSlot = -1;
        lastMainHandSnapshot = ItemStack.EMPTY;
        lastOffhandSnapshot = ItemStack.EMPTY;
    }

    /**
     * Dipanggil saat pemain menekan Q / Ctrl+Q (MultiPlayerGameMode.dropItem) agar
     * pembuangan item secara sengaja tidak pernah memicu auto-refill.
     */
    public static void onPlayerDropItem() {
        lastDropTick = tickCounter;
        pendingRefills.remove(InteractionHand.MAIN_HAND);
        activeUseWatches.remove(InteractionHand.MAIN_HAND);
    }

    /**
     * Menangkap snapshot item sebelum aksi klik kanan (useItemOn, useItem, interact).
     */
    public static HandActionSnapshot captureBeforeAction(LocalPlayer player, InteractionHand hand) {
        AutoRefillConfig config = AutoRefillClient.getConfig();
        if (!canRunRefill(config, player, hand)) {
            return null;
        }
        ItemStack current = player.getItemInHand(hand);
        if (!ItemMatcher.isEligibleForAutoRefill(current)) {
            return null;
        }
        return new HandActionSnapshot(
            hand,
            player.getInventory().getSelectedSlot(),
            current.copy(),
            current.getCount()
        );
    }

    /**
     * Mengevaluasi hasil aksi klik kanan setelah metode selesai dijalankan.
     */
    public static void handleAfterAction(
        LocalPlayer player,
        HandActionSnapshot snapshot,
        InteractionResult result
    ) {
        if (snapshot == null || player == null || result == null || !result.consumesAction()) {
            return;
        }
        AutoRefillConfig config = AutoRefillClient.getConfig();
        if (!canRunRefill(config, player, snapshot.hand())) {
            return;
        }

        ItemStack after = getHandStack(player, snapshot.hand(), snapshot.hotbarSlot());
        if (after.isEmpty()) {
            // Item langsung habis pada prediksi client (mis. pasang block, lempar pearl/snowball)
            activeUseWatches.remove(snapshot.hand());
            enqueuePendingRefill(snapshot.hand(), snapshot.hotbarSlot(), snapshot.stackCopy(), config.refillDelayTicks);
        } else if (snapshot.countBefore() == 1) {
            // Item berjumlah 1 mungkin baru dikonsumsi di sisi server (mis. beri makan hewan, item frame, pot)
            activeUseWatches.put(
                snapshot.hand(),
                new ActiveUseWatch(
                    snapshot.hand(),
                    snapshot.hotbarSlot(),
                    snapshot.stackCopy(),
                    tickCounter + USE_WATCH_WINDOW_TICKS
                )
            );
        }
    }

    /**
     * Dipanggil dari ClientPacketListenerMixin saat event EntityEvent.PROTECTED_FROM_DEATH (35)
     * diterima untuk pemain lokal.
     */
    public static void onTotemPopped(Minecraft client) {
        AutoRefillConfig config = AutoRefillClient.getConfig();
        if (client == null || client.player == null || !config.enabled || !config.autoTotemEnabled) {
            return;
        }
        LocalPlayer player = client.player;
        if (!player.isAlive() || player.hasInfiniteMaterials() || player.isSpectator()) {
            return;
        }

        ItemStack mainNow = player.getMainHandItem();
        ItemStack offNow = player.getOffhandItem();

        InteractionHand poppedHand = AutoRefillLogic.resolvePoppedTotemHand(
            ItemMatcher.isTotem(mainNow),
            ItemMatcher.isTotem(offNow),
            ItemMatcher.isTotem(lastMainHandSnapshot),
            ItemMatcher.isTotem(lastOffhandSnapshot),
            mainNow.isEmpty(),
            offNow.isEmpty()
        );

        int targetHotbarSlot = player.getInventory().getSelectedSlot();
        pendingTotemRefill = new PendingTotemRefill(
            poppedHand,
            targetHotbarSlot,
            config.totemDelayTicks,
            tickCounter + PENDING_TOTEM_TIMEOUT_TICKS
        );

        // Jika server sudah lebih dulu mengosongkan slot sebelum event 35 dan delay == 0, langsung swap
        if (config.totemDelayTicks == 0 && getHandStack(player, poppedHand, targetHotbarSlot).isEmpty()) {
            tryExecutePendingTotem(client, config);
        }
    }

    /**
     * Dipanggil tepat setelah client menerima paket pembaruan slot inventory dari server
     * (handleContainerSetSlot, handleSetPlayerInventory, handleContainerContent).
     */
    public static void onSlotPacketReceived(Minecraft client) {
        if (client == null || client.player == null || client.level == null) {
            return;
        }
        AutoRefillConfig config = AutoRefillClient.getConfig();
        if (!config.enabled) {
            return;
        }
        LocalPlayer player = client.player;
        if (!player.isAlive() || player.hasInfiniteMaterials() || player.isSpectator()) {
            return;
        }

        // 1. Prioritas tertinggi: respons sub-tick untuk Totem pop saat delay == 0
        if (pendingTotemRefill != null && config.autoTotemEnabled && pendingTotemRefill.remainingDelayTicks <= 0) {
            if (getHandStack(player, pendingTotemRefill.hand, pendingTotemRefill.hotbarSlot).isEmpty()) {
                tryExecutePendingTotem(client, config);
            }
        }

        // 2. Periksa watch konsumsi server-authoritative (makan / beri makan hewan / item frame)
        if (config.autoRefillEnabled && !activeUseWatches.isEmpty()) {
            checkActiveUseWatches(client, player, config);
        }
    }

    /**
     * Siklus tick utama di akhir setiap client tick.
     */
    public static void onEndClientTick(Minecraft client) {
        tickCounter++;

        if (client == null || client.player == null || client.level == null) {
            if (lastLevel != null || !pendingRefills.isEmpty() || !activeUseWatches.isEmpty() || pendingTotemRefill != null) {
                reset();
            }
            return;
        }

        LocalPlayer player = client.player;
        if (client.level != lastLevel || !player.isAlive()) {
            reset();
            lastLevel = client.level;
            return;
        }
        lastLevel = client.level;

        if (proactiveTotemCooldown > 0) {
            proactiveTotemCooldown--;
        }

        int currentSelectedSlot = player.getInventory().getSelectedSlot();
        ItemStack currentMain = player.getMainHandItem();
        ItemStack currentOff = player.getOffhandItem();

        // Deteksi perpindahan slot hotbar: batalkan watch main-hand agar tidak false-positive
        if (lastSelectedSlot != -1 && currentSelectedSlot != lastSelectedSlot) {
            activeUseWatches.remove(InteractionHand.MAIN_HAND);
        }

        // Deteksi swap tangan (F): jika item hanya berpindah antar Main Hand <-> Offhand, batalkan watch
        if (detectManualHandSwap(currentMain, currentOff)) {
            activeUseWatches.clear();
            pendingRefills.clear();
        }

        AutoRefillConfig config = AutoRefillClient.getConfig();
        if (config.enabled && !player.hasInfiniteMaterials() && !player.isSpectator()) {
            // Lacak item yang sedang digunakan terus-menerus (mis. makan steak/apel terakhir)
            if (config.autoRefillEnabled && player.isUsingItem()) {
                InteractionHand usedHand = player.getUsedItemHand();
                ItemStack useStack = player.getUseItem();
                if (canRunRefill(config, player, usedHand)
                    && useStack.getCount() == 1
                    && ItemMatcher.isEligibleForAutoRefill(useStack)) {
                    activeUseWatches.put(
                        usedHand,
                        new ActiveUseWatch(
                            usedHand,
                            currentSelectedSlot,
                            useStack.copy(),
                            tickCounter + CONTINUOUS_USE_WATCH_WINDOW_TICKS
                        )
                    );
                }
            }

            // Evaluasi watch yang aktif
            if (config.autoRefillEnabled && !activeUseWatches.isEmpty()) {
                checkActiveUseWatches(client, player, config);
            }

            // Proses PendingTotemRefill (prioritas lebih tinggi dari block/item refill)
            processPendingTotemTick(client, player, config);

            // Proses PendingRefill untuk block/item
            processPendingRefillsTick(client, player, config);

            // Opsi proaktif Auto-Equip Totem ke Offhand (hanya jika mode != ON_POP)
            processProactiveTotem(client, player, config);
        } else {
            pendingRefills.clear();
            activeUseWatches.clear();
            pendingTotemRefill = null;
        }

        // Perbarui snapshot akhir tick
        lastSelectedSlot = currentSelectedSlot;
        lastMainHandSnapshot = currentMain.isEmpty() ? ItemStack.EMPTY : currentMain.copy();
        lastOffhandSnapshot = currentOff.isEmpty() ? ItemStack.EMPTY : currentOff.copy();
    }

    private static void enqueuePendingRefill(
        InteractionHand hand,
        int hotbarSlot,
        ItemStack templateCopy,
        int delayTicks
    ) {
        if (hand == InteractionHand.MAIN_HAND && (tickCounter - lastDropTick) <= DROP_SUPPRESSION_TICKS) {
            return;
        }
        pendingRefills.put(
            hand,
            new PendingRefill(
                hand,
                hotbarSlot,
                templateCopy,
                Math.max(0, delayTicks),
                tickCounter + PENDING_REFILL_TIMEOUT_TICKS
            )
        );
    }

    private static void checkActiveUseWatches(Minecraft client, LocalPlayer player, AutoRefillConfig config) {
        if (client.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
            activeUseWatches.clear();
            return;
        }

        InteractionHand[] hands = InteractionHand.values();
        for (InteractionHand hand : hands) {
            ActiveUseWatch watch = activeUseWatches.get(hand);
            if (watch == null) {
                continue;
            }
            if (tickCounter > watch.expiresAtTick) {
                activeUseWatches.remove(hand);
                continue;
            }
            if (hand == InteractionHand.MAIN_HAND && (tickCounter - lastDropTick) <= DROP_SUPPRESSION_TICKS) {
                activeUseWatches.remove(hand);
                continue;
            }

            ItemStack current = getHandStack(player, hand, watch.hotbarSlot);
            if (current.isEmpty()) {
                // Pastikan item tidak baru saja dipindah ke tangan sebelah (tombol F)
                InteractionHand otherHand = (hand == InteractionHand.MAIN_HAND)
                    ? InteractionHand.OFF_HAND
                    : InteractionHand.MAIN_HAND;
                ItemStack otherNow = player.getItemInHand(otherHand);
                ItemStack otherPrev = (otherHand == InteractionHand.MAIN_HAND)
                    ? lastMainHandSnapshot
                    : lastOffhandSnapshot;

                boolean movedToOtherHand = !otherNow.isEmpty()
                    && ItemStack.isSameItemSameComponents(otherNow, watch.expectedStack)
                    && (otherPrev.isEmpty() || !ItemStack.isSameItemSameComponents(otherPrev, watch.expectedStack));

                activeUseWatches.remove(hand);
                if (!movedToOtherHand) {
                    enqueuePendingRefill(hand, watch.hotbarSlot, watch.expectedStack, config.refillDelayTicks);
                }
            } else if (!ItemStack.isSameItem(current, watch.expectedStack)) {
                // Slot berganti menjadi item lain (mis. sup -> mangkuk, potion -> botol kaca)
                activeUseWatches.remove(hand);
            }
        }
    }

    private static void processPendingTotemTick(Minecraft client, LocalPlayer player, AutoRefillConfig config) {
        if (pendingTotemRefill == null) {
            return;
        }
        if (!config.autoTotemEnabled || tickCounter > pendingTotemRefill.expiresAtTick) {
            pendingTotemRefill = null;
            return;
        }

        if (pendingTotemRefill.remainingDelayTicks > 0) {
            pendingTotemRefill.remainingDelayTicks--;
            return;
        }

        ItemStack targetStack = getHandStack(player, pendingTotemRefill.hand, pendingTotemRefill.hotbarSlot);
        if (targetStack.isEmpty()) {
            tryExecutePendingTotem(client, config);
        } else if (!ItemMatcher.isTotem(targetStack)) {
            // Pemain sudah manual mengganti isi slot tersebut dengan item non-totem -> batalkan
            pendingTotemRefill = null;
        }
    }

    private static void tryExecutePendingTotem(Minecraft client, AutoRefillConfig config) {
        PendingTotemRefill task = pendingTotemRefill;
        if (task == null || client.player == null) {
            return;
        }
        LocalPlayer player = client.player;
        if (!config.allowTotemSwapInGui && (client.gui.screen() != null || player.containerMenu != player.inventoryMenu)) {
            // Biarkan task tetap menunggu hingga GUI ditutup (selama belum timeout)
            return;
        }

        Inventory inventory = player.getInventory();
        int excludedHotbarSlot = (task.hand == InteractionHand.MAIN_HAND)
            ? task.hotbarSlot
            : inventory.getSelectedSlot();

        int sourceSlot = AutoRefillLogic.findBestSlot(
            AutoRefillLogic.MAIN_INVENTORY_SIZE,
            inventory::getItem,
            ItemMatcher::isTotem,
            ItemStack::getCount,
            excludedHotbarSlot,
            config.totemSearchHotbar,
            StackPreference.FIRST_SLOT
        );

        pendingTotemRefill = null;
        if (sourceSlot == AutoRefillLogic.NOT_FOUND) {
            if (config.showTotemNotice) {
                player.sendOverlayMessage(
                    Component.translatable("message.autorefill.totem_empty")
                        .withStyle(ChatFormatting.RED)
                );
            }
            return;
        }

        boolean swapped = InventorySwapExecutor.executeSwap(
            client,
            sourceSlot,
            task.hand,
            task.hotbarSlot,
            config.allowTotemSwapInGui
        );

        if (swapped) {
            if (config.playRefillSound) {
                player.playSound(SoundEvents.ITEM_PICKUP, 0.35f, 1.35f);
            }
            if (config.showTotemNotice) {
                int remaining = InventorySwapExecutor.countRemainingSpareTotems(
                    inventory,
                    task.hand,
                    task.hotbarSlot
                );
                player.sendOverlayMessage(
                    Component.translatable("message.autorefill.totem_switched", remaining)
                        .withStyle(remaining > 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD)
                );
            }
        }
    }

    private static void processPendingRefillsTick(Minecraft client, LocalPlayer player, AutoRefillConfig config) {
        if (pendingRefills.isEmpty()) {
            return;
        }
        if (!config.autoRefillEnabled) {
            pendingRefills.clear();
            return;
        }

        for (InteractionHand hand : InteractionHand.values()) {
            PendingRefill task = pendingRefills.get(hand);
            if (task == null) {
                continue;
            }
            if (tickCounter > task.expiresAtTick) {
                pendingRefills.remove(hand);
                continue;
            }
            if (task.remainingDelayTicks > 0) {
                task.remainingDelayTicks--;
                continue;
            }

            // Jangan ganggu pemain saat sedang membuka GUI/Container
            if (client.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
                pendingRefills.remove(hand);
                continue;
            }

            // Pastikan slot tujuan benar-benar kosong agar tidak menimpa item lain
            ItemStack targetStack = getHandStack(player, task.hand, task.hotbarSlot);
            if (!targetStack.isEmpty()) {
                pendingRefills.remove(hand);
                continue;
            }

            Inventory inventory = player.getInventory();
            int excludedHotbarSlot = (task.hand == InteractionHand.MAIN_HAND)
                ? task.hotbarSlot
                : inventory.getSelectedSlot();

            int sourceSlot = AutoRefillLogic.findBestSlot(
                AutoRefillLogic.MAIN_INVENTORY_SIZE,
                inventory::getItem,
                candidate -> ItemMatcher.matches(candidate, task.templateStack, config.itemMatchMode),
                ItemStack::getCount,
                excludedHotbarSlot,
                config.searchHotbarFallback,
                config.stackPreference
            );

            pendingRefills.remove(hand);
            if (sourceSlot == AutoRefillLogic.NOT_FOUND) {
                continue;
            }

            boolean swapped = InventorySwapExecutor.executeSwap(
                client,
                sourceSlot,
                task.hand,
                task.hotbarSlot,
                false
            );

            if (swapped) {
                if (config.playRefillSound) {
                    player.playSound(SoundEvents.ITEM_PICKUP, 0.25f, 1.25f);
                }
                if (config.showRefillActionbar) {
                    player.sendOverlayMessage(
                        Component.translatable("message.autorefill.item_refilled", task.templateStack.getHoverName())
                            .withStyle(ChatFormatting.GREEN)
                    );
                }
            }
        }
    }

    private static void processProactiveTotem(Minecraft client, LocalPlayer player, AutoRefillConfig config) {
        if (!config.autoTotemEnabled
            || config.totemMode == TotemMode.ON_POP
            || pendingTotemRefill != null
            || proactiveTotemCooldown > 0) {
            return;
        }
        if (client.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
            return;
        }

        boolean holdingTotem = ItemMatcher.isTotem(player.getMainHandItem())
            || ItemMatcher.isTotem(player.getOffhandItem());
        boolean offhandEmpty = player.getOffhandItem().isEmpty();

        boolean shouldEquip = AutoRefillLogic.shouldTriggerProactiveTotem(
            config.totemMode,
            holdingTotem,
            offhandEmpty,
            player.getHealth(),
            config.totemLowHealthThreshold,
            config.lowHealthReplaceOffhand
        );
        if (!shouldEquip) {
            return;
        }

        Inventory inventory = player.getInventory();
        int sourceSlot = AutoRefillLogic.findBestSlot(
            AutoRefillLogic.MAIN_INVENTORY_SIZE,
            inventory::getItem,
            ItemMatcher::isTotem,
            ItemStack::getCount,
            inventory.getSelectedSlot(),
            config.totemSearchHotbar,
            StackPreference.FIRST_SLOT
        );
        if (sourceSlot == AutoRefillLogic.NOT_FOUND) {
            return;
        }

        boolean swapped = InventorySwapExecutor.executeSwap(
            client,
            sourceSlot,
            InteractionHand.OFF_HAND,
            inventory.getSelectedSlot(),
            false
        );
        if (swapped) {
            proactiveTotemCooldown = PROACTIVE_TOTEM_COOLDOWN_TICKS;
            if (config.playRefillSound) {
                player.playSound(SoundEvents.ITEM_PICKUP, 0.3f, 1.3f);
            }
            if (config.showTotemNotice) {
                int remaining = InventorySwapExecutor.countRemainingSpareTotems(
                    inventory,
                    InteractionHand.OFF_HAND,
                    inventory.getSelectedSlot()
                );
                player.sendOverlayMessage(
                    Component.translatable("message.autorefill.totem_equipped", remaining)
                        .withStyle(ChatFormatting.GOLD)
                );
            }
        }
    }

    private static boolean detectManualHandSwap(ItemStack currentMain, ItemStack currentOff) {
        if (lastMainHandSnapshot.isEmpty() && lastOffhandSnapshot.isEmpty()) {
            return false;
        }
        boolean mainMatchesPrevOff = (currentMain.isEmpty() && lastOffhandSnapshot.isEmpty())
            || (!currentMain.isEmpty()
                && !lastOffhandSnapshot.isEmpty()
                && ItemStack.isSameItemSameComponents(currentMain, lastOffhandSnapshot)
                && currentMain.getCount() == lastOffhandSnapshot.getCount());
        boolean offMatchesPrevMain = (currentOff.isEmpty() && lastMainHandSnapshot.isEmpty())
            || (!currentOff.isEmpty()
                && !lastMainHandSnapshot.isEmpty()
                && ItemStack.isSameItemSameComponents(currentOff, lastMainHandSnapshot)
                && currentOff.getCount() == lastMainHandSnapshot.getCount());

        if (!mainMatchesPrevOff || !offMatchesPrevMain) {
            return false;
        }
        // Pastikan bukan kondisi sama persis (kedua tangan identik sebelumnya)
        boolean mainUnchanged = (currentMain.isEmpty() && lastMainHandSnapshot.isEmpty())
            || (!currentMain.isEmpty()
                && !lastMainHandSnapshot.isEmpty()
                && ItemStack.isSameItemSameComponents(currentMain, lastMainHandSnapshot)
                && currentMain.getCount() == lastMainHandSnapshot.getCount());
        return !mainUnchanged;
    }

    private static boolean canRunRefill(AutoRefillConfig config, LocalPlayer player, InteractionHand hand) {
        if (config == null || !config.enabled || !config.autoRefillEnabled || player == null) {
            return false;
        }
        if (!player.isAlive() || player.hasInfiniteMaterials() || player.isSpectator()) {
            return false;
        }
        return hand == InteractionHand.MAIN_HAND || config.refillOffhand;
    }

    private static ItemStack getHandStack(LocalPlayer player, InteractionHand hand, int hotbarSlot) {
        if (hand == InteractionHand.OFF_HAND) {
            return player.getOffhandItem();
        }
        if (hotbarSlot >= AutoRefillLogic.HOTBAR_START && hotbarSlot < AutoRefillLogic.HOTBAR_SIZE) {
            return player.getInventory().getItem(hotbarSlot);
        }
        return player.getMainHandItem();
    }

    public record HandActionSnapshot(
        InteractionHand hand,
        int hotbarSlot,
        ItemStack stackCopy,
        int countBefore
    ) {
    }

    private static final class PendingRefill {
        final InteractionHand hand;
        final int hotbarSlot;
        final ItemStack templateStack;
        int remainingDelayTicks;
        final long expiresAtTick;

        PendingRefill(
            InteractionHand hand,
            int hotbarSlot,
            ItemStack templateStack,
            int remainingDelayTicks,
            long expiresAtTick
        ) {
            this.hand = hand;
            this.hotbarSlot = hotbarSlot;
            this.templateStack = templateStack;
            this.remainingDelayTicks = remainingDelayTicks;
            this.expiresAtTick = expiresAtTick;
        }
    }

    private record ActiveUseWatch(
        InteractionHand hand,
        int hotbarSlot,
        ItemStack expectedStack,
        long expiresAtTick
    ) {
    }

    private static final class PendingTotemRefill {
        final InteractionHand hand;
        final int hotbarSlot;
        int remainingDelayTicks;
        final long expiresAtTick;

        PendingTotemRefill(
            InteractionHand hand,
            int hotbarSlot,
            int remainingDelayTicks,
            long expiresAtTick
        ) {
            this.hand = hand;
            this.hotbarSlot = hotbarSlot;
            this.remainingDelayTicks = remainingDelayTicks;
            this.expiresAtTick = expiresAtTick;
        }
    }
}
