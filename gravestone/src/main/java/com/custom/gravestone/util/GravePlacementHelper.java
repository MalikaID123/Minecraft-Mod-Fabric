package com.custom.gravestone.util;

import java.util.function.IntPredicate;

/**
 * Algoritma pencarian koordinat Y penempatan makam yang murni dan independen dari instance Level,
 * memudahkan pengujian menyeluruh untuk kasus normal, di bawah void, blok solid, maupun batas langit.
 */
public final class GravePlacementHelper {

    private GravePlacementHelper() {
    }

    /**
     * Mencari koordinat Y valid pertama mulai dari {@code startY} bergerak ke atas hingga {@code maxY} (inklusif).
     * Bila pemain mati di bawah {@code minY} (jatuh ke Void), pencarian dimulai dari {@code minY + 1}.
     *
     * @param startY         posisi Y kematian
     * @param minY           batas bawah build height dunia ({@code level.getMinY()})
     * @param maxY           batas atas build height dunia ({@code level.getMaxY()})
     * @param isReplaceableY predikat yang mengembalikan true bila blok pada koordinat Y tersebut dapat ditimpa
     * @return koordinat Y tujuan, atau {@code null} bila tidak ditemukan ruang hingga {@code maxY}
     */
    public static Integer findPlacementY(int startY, int minY, int maxY, IntPredicate isReplaceableY) {
        int y = startY;
        if (y <= minY) {
            y = minY + 1;
        }
        while (y <= maxY) {
            if (isReplaceableY.test(y)) {
                return y;
            }
            y++;
        }
        return null;
    }
}
