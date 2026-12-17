package com.custom.autoplace.logic;

import java.util.Arrays;
import java.util.function.DoubleSupplier;

/**
 * Logika murni pemilihan slot hotbar secara acak berbobot, normalisasi persentase,
 * serta pembagian rata 100% (bebas dependensi Minecraft runtime agar mudah diuji unit).
 */
public final class RandomBlockSelector {
    public static final int HOTBAR_SIZE = 9;
    public static final int NOT_FOUND = -1;

    private RandomBlockSelector() {
    }

    /**
     * Memilih indeks slot hotbar (0..8) secara acak berdasarkan bobot persentase.
     * Hanya slot yang {@code selectedSlots[i] == true}, {@code slotHasValidBlock[i] == true},
     * dan {@code weights[i] > 0} yang diikutsertakan; slot kosong/non-block dilewati otomatis.
     *
     * @param selectedSlots     array boolean panjang 9 untuk slot yang dipilih pengguna
     * @param weights           array bobot persentase (0..100) panjang 9
     * @param slotHasValidBlock array boolean panjang 9 menandakan slot berisi block valid
     * @param randomUnit        supplier angka acak dalam rentang [0.0, 1.0)
     * @return indeks slot terpilih (0..8) atau {@link #NOT_FOUND} jika tidak ada kandidat valid
     */
    public static int pickWeightedSlot(
        boolean[] selectedSlots,
        int[] weights,
        boolean[] slotHasValidBlock,
        DoubleSupplier randomUnit
    ) {
        if (selectedSlots == null || weights == null || slotHasValidBlock == null || randomUnit == null) {
            return NOT_FOUND;
        }
        int len = Math.min(HOTBAR_SIZE, Math.min(selectedSlots.length, Math.min(weights.length, slotHasValidBlock.length)));
        int totalWeight = 0;
        int lastEligible = NOT_FOUND;

        for (int i = 0; i < len; i++) {
            if (isEligible(selectedSlots, weights, slotHasValidBlock, i)) {
                totalWeight += weights[i];
                lastEligible = i;
            }
        }

        if (totalWeight <= 0) {
            return NOT_FOUND;
        }

        double u = randomUnit.getAsDouble();
        if (Double.isNaN(u) || u < 0.0) {
            u = 0.0;
        } else if (u >= 1.0) {
            u = 1.0 - 1e-12;
        }

        double target = u * totalWeight;
        int cumulative = 0;
        for (int i = 0; i < len; i++) {
            if (isEligible(selectedSlots, weights, slotHasValidBlock, i)) {
                cumulative += weights[i];
                if (target < cumulative) {
                    return i;
                }
            }
        }
        return lastEligible;
    }

    /**
     * Menghitung persentase efektif (0.0..100.0) tiap slot berdasarkan slot terpilih yang masih valid.
     */
    public static double[] computeEffectivePercentages(
        boolean[] selectedSlots,
        int[] weights,
        boolean[] slotHasValidBlock
    ) {
        double[] result = new double[HOTBAR_SIZE];
        if (selectedSlots == null || weights == null || slotHasValidBlock == null) {
            return result;
        }
        int len = Math.min(HOTBAR_SIZE, Math.min(selectedSlots.length, Math.min(weights.length, slotHasValidBlock.length)));
        int totalWeight = 0;
        for (int i = 0; i < len; i++) {
            if (isEligible(selectedSlots, weights, slotHasValidBlock, i)) {
                totalWeight += weights[i];
            }
        }
        if (totalWeight <= 0) {
            return result;
        }
        for (int i = 0; i < len; i++) {
            if (isEligible(selectedSlots, weights, slotHasValidBlock, i)) {
                result[i] = (weights[i] * 100.0) / totalWeight;
            }
        }
        return result;
    }

    /**
     * Menghitung persentase efektif bulat (0..100) yang jumlah seluruh slot validnya tepat 100
     * menggunakan metode Largest Remainder (Hamilton) agar konsisten untuk ditampilkan pada HUD/GUI.
     */
    public static int[] computeRoundedEffectivePercentages(
        boolean[] selectedSlots,
        int[] weights,
        boolean[] slotHasValidBlock
    ) {
        double[] exact = computeEffectivePercentages(selectedSlots, weights, slotHasValidBlock);
        return roundToExactHundred(exact);
    }

    /**
     * Menghitung persentase bulat konfigurasi (menganggap seluruh slot terpilih tersedia),
     * berguna untuk pratinjau di layar pengaturan.
     */
    public static int[] computeConfiguredRoundedPercentages(boolean[] selectedSlots, int[] weights) {
        boolean[] allAvailable = new boolean[HOTBAR_SIZE];
        Arrays.fill(allAvailable, true);
        return computeRoundedEffectivePercentages(selectedSlots, weights, allAvailable);
    }

    /**
     * Membagi tepat 100% secara merata ke seluruh slot yang dipilih; slot tidak dipilih diset 0.
     */
    public static void distributeEqually(boolean[] selectedSlots, int[] weights) {
        if (selectedSlots == null || weights == null) {
            return;
        }
        int len = Math.min(HOTBAR_SIZE, Math.min(selectedSlots.length, weights.length));
        int count = 0;
        for (int i = 0; i < len; i++) {
            if (selectedSlots[i]) {
                count++;
            }
        }
        for (int i = 0; i < len; i++) {
            weights[i] = 0;
        }
        if (count == 0) {
            return;
        }
        int base = 100 / count;
        int remainder = 100 % count;
        for (int i = 0; i < len; i++) {
            if (selectedSlots[i]) {
                weights[i] = base + (remainder > 0 ? 1 : 0);
                if (remainder > 0) {
                    remainder--;
                }
            }
        }
    }

    /**
     * Menskalakan bobot slot terpilih saat ini secara proporsional agar berjumlah tepat 100%.
     * Jika semua slot terpilih bernilai 0, jatuh ke {@link #distributeEqually(boolean[], int[])}.
     */
    public static void normalizeToHundred(boolean[] selectedSlots, int[] weights) {
        if (selectedSlots == null || weights == null) {
            return;
        }
        int len = Math.min(HOTBAR_SIZE, Math.min(selectedSlots.length, weights.length));
        int total = 0;
        for (int i = 0; i < len; i++) {
            if (selectedSlots[i] && weights[i] > 0) {
                total += weights[i];
            }
        }
        if (total <= 0) {
            distributeEqually(selectedSlots, weights);
            return;
        }
        int[] normalized = computeConfiguredRoundedPercentages(selectedSlots, weights);
        for (int i = 0; i < len; i++) {
            weights[i] = selectedSlots[i] ? normalized[i] : 0;
        }
    }

    private static boolean isEligible(boolean[] selectedSlots, int[] weights, boolean[] slotHasValidBlock, int index) {
        return selectedSlots[index] && slotHasValidBlock[index] && weights[index] > 0;
    }

    private static int[] roundToExactHundred(double[] exact) {
        int[] rounded = new int[HOTBAR_SIZE];
        double[] remainders = new double[HOTBAR_SIZE];
        int floorSum = 0;
        boolean anyPositive = false;

        for (int i = 0; i < HOTBAR_SIZE; i++) {
            if (exact[i] > 0.0) {
                anyPositive = true;
                int floor = (int) Math.floor(exact[i]);
                rounded[i] = floor;
                remainders[i] = exact[i] - floor;
                floorSum += floor;
            }
        }

        if (!anyPositive) {
            return rounded;
        }

        int leftover = 100 - floorSum;
        while (leftover > 0) {
            int bestIdx = NOT_FOUND;
            double bestRem = -1.0;
            for (int i = 0; i < HOTBAR_SIZE; i++) {
                if (exact[i] > 0.0 && remainders[i] > bestRem) {
                    bestRem = remainders[i];
                    bestIdx = i;
                }
            }
            if (bestIdx == NOT_FOUND) {
                break;
            }
            rounded[bestIdx]++;
            remainders[bestIdx] = -1.0;
            leftover--;
        }

        return rounded;
    }
}
