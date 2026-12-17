package com.custom.autorefill.logic;

import com.custom.autorefill.config.StackPreference;
import com.custom.autorefill.config.TotemMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Logika murni (bebas dependensi Minecraft client runtime) untuk pencarian slot,
 * pemetaan indeks Inventory <-> InventoryMenu, resolusi tangan Totem pecah, dan aturan proaktif.
 */
public final class AutoRefillLogic {
    public static final int HOTBAR_START = 0;
    public static final int HOTBAR_SIZE = 9;
    public static final int BACKPACK_START = 9;
    public static final int MAIN_INVENTORY_SIZE = 36;
    public static final int NOT_FOUND = -1;

    private AutoRefillLogic() {
    }

    /**
     * Mengonversi indeks Inventory pemain (0..35) menjadi indeks slot pada InventoryMenu (containerId = 0).
     * <ul>
     *   <li>Hotbar 0..8 -> 36..44 ({@link InventoryMenu#USE_ROW_SLOT_START} + invSlot)</li>
     *   <li>Main inventory / backpack 9..35 -> 9..35</li>
     * </ul>
     */
    public static int inventoryIndexToMenuSlot(int invSlot) {
        if (invSlot >= HOTBAR_START && invSlot < HOTBAR_SIZE) {
            return InventoryMenu.USE_ROW_SLOT_START + invSlot;
        }
        if (invSlot >= BACKPACK_START && invSlot < MAIN_INVENTORY_SIZE) {
            return invSlot;
        }
        return NOT_FOUND;
    }

    /**
     * Mengembalikan nilai buttonNum untuk {@code ContainerInput.SWAP} pada Minecraft 26.3:
     * 0..8 untuk slot hotbar aktif (MAIN_HAND) atau 40 ({@link Inventory#SLOT_OFFHAND}) untuk OFF_HAND.
     */
    public static int targetSwapButton(InteractionHand hand, int selectedHotbarSlot) {
        if (hand == InteractionHand.OFF_HAND) {
            return Inventory.SLOT_OFFHAND;
        }
        if (selectedHotbarSlot < HOTBAR_START || selectedHotbarSlot >= HOTBAR_SIZE) {
            return NOT_FOUND;
        }
        return selectedHotbarSlot;
    }

    /**
     * Mencari slot pengganti terbaik di inventory pemain.
     * <ol>
     *   <li>Selalu memindai main inventory / backpack (slot 9..35) terlebih dahulu agar hotbar tetap rapi.</li>
     *   <li>Jika tidak ditemukan di backpack dan {@code searchHotbarFallback} aktif, memindai slot hotbar lain
     *       (0..8) selain {@code excludedHotbarSlot}.</li>
     * </ol>
     */
    public static <T> int findBestSlot(
        int inventorySize,
        IntFunction<T> slotReader,
        Predicate<T> matcher,
        ToIntFunction<T> countExtractor,
        int excludedHotbarSlot,
        boolean searchHotbarFallback,
        StackPreference preference
    ) {
        int clampedSize = Math.min(inventorySize, MAIN_INVENTORY_SIZE);
        StackPreference effectivePref = preference != null ? preference : StackPreference.LARGEST_FIRST;

        // 1. Prioritas utama: main inventory / backpack (9..35)
        int backpackMatch = searchRange(
            BACKPACK_START,
            clampedSize,
            slotReader,
            matcher,
            countExtractor,
            NOT_FOUND,
            effectivePref
        );
        if (backpackMatch != NOT_FOUND) {
            return backpackMatch;
        }

        // 2. Fallback opsional: hotbar lain (0..8) selain slot yang dikecualikan
        if (searchHotbarFallback) {
            int hotbarLimit = Math.min(clampedSize, HOTBAR_SIZE);
            return searchRange(
                HOTBAR_START,
                hotbarLimit,
                slotReader,
                matcher,
                countExtractor,
                excludedHotbarSlot,
                effectivePref
            );
        }

        return NOT_FOUND;
    }

    private static <T> int searchRange(
        int startInclusive,
        int endExclusive,
        IntFunction<T> slotReader,
        Predicate<T> matcher,
        ToIntFunction<T> countExtractor,
        int excludedSlot,
        StackPreference preference
    ) {
        int bestSlot = NOT_FOUND;
        int bestCount = 0;

        for (int slot = startInclusive; slot < endExclusive; slot++) {
            if (slot == excludedSlot) {
                continue;
            }
            T candidate = slotReader.apply(slot);
            if (candidate == null || !matcher.test(candidate)) {
                continue;
            }
            int count = countExtractor.applyAsInt(candidate);
            if (count <= 0) {
                continue;
            }

            if (preference == StackPreference.FIRST_SLOT) {
                return slot;
            }

            if (bestSlot == NOT_FOUND) {
                bestSlot = slot;
                bestCount = count;
            } else if (preference == StackPreference.LARGEST_FIRST && count > bestCount) {
                bestSlot = slot;
                bestCount = count;
            } else if (preference == StackPreference.SMALLEST_FIRST && count < bestCount) {
                bestSlot = slot;
                bestCount = count;
            }
        }

        return bestSlot;
    }

    /**
     * Menentukan tangan mana yang baru saja memecahkan Totem saat event PROTECTED_FROM_DEATH (35) diterima.
     * Urutan mengikuti {@code LivingEntity.checkTotemDeathProtection}: MAIN_HAND lebih dulu, lalu OFF_HAND.
     * Jika server sudah lebih dulu mengosongkan slot sebelum event 35 tiba, gunakan snapshot tick sebelumnya.
     */
    public static InteractionHand resolvePoppedTotemHand(
        boolean mainHandHasTotemNow,
        boolean offhandHasTotemNow,
        boolean prevMainHandHadTotem,
        boolean prevOffhandHadTotem,
        boolean mainHandEmptyNow,
        boolean offhandEmptyNow
    ) {
        if (mainHandHasTotemNow) {
            return InteractionHand.MAIN_HAND;
        }
        if (offhandHasTotemNow) {
            return InteractionHand.OFF_HAND;
        }
        if (prevMainHandHadTotem && mainHandEmptyNow) {
            return InteractionHand.MAIN_HAND;
        }
        if (prevOffhandHadTotem && offhandEmptyNow) {
            return InteractionHand.OFF_HAND;
        }
        if (prevMainHandHadTotem) {
            return InteractionHand.MAIN_HAND;
        }
        return InteractionHand.OFF_HAND;
    }

    /**
     * Menentukan apakah Auto-Equip Totem proaktif (opsi non-default) harus memasang Totem ke Offhand.
     */
    public static boolean shouldTriggerProactiveTotem(
        TotemMode mode,
        boolean holdingTotemInEitherHand,
        boolean offhandEmpty,
        float currentHealth,
        int lowHealthThreshold,
        boolean lowHealthReplaceOffhand
    ) {
        if (mode == null || mode == TotemMode.ON_POP || holdingTotemInEitherHand) {
            return false;
        }
        if (mode == TotemMode.ALWAYS_OFFHAND) {
            return offhandEmpty;
        }
        if (mode == TotemMode.LOW_HEALTH) {
            if (currentHealth <= 0.0f || currentHealth > lowHealthThreshold) {
                return false;
            }
            return offhandEmpty || lowHealthReplaceOffhand;
        }
        return false;
    }
}
