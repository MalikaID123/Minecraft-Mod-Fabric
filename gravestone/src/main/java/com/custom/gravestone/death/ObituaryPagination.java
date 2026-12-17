package com.custom.gravestone.death;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Helper paginasi murni (10 item per halaman) untuk daftar item pada layar Obituary GUI.
 * Generik sehingga mudah diuji dengan unit test JUnit 5.
 */
public final class ObituaryPagination<T> {
    public static final int ITEMS_PER_PAGE = 10;

    private final List<List<T>> pages;

    public ObituaryPagination(List<T> items) {
        List<List<T>> built = new ArrayList<>();
        if (items != null && !items.isEmpty()) {
            List<T> current = new ArrayList<>(ITEMS_PER_PAGE);
            for (T item : items) {
                if (item == null) {
                    continue;
                }
                current.add(item);
                if (current.size() >= ITEMS_PER_PAGE) {
                    built.add(Collections.unmodifiableList(current));
                    current = new ArrayList<>(ITEMS_PER_PAGE);
                }
            }
            if (!current.isEmpty()) {
                built.add(Collections.unmodifiableList(current));
            }
        }
        this.pages = Collections.unmodifiableList(built);
    }

    public int getPageCount() {
        return pages.size();
    }

    public List<T> getPage(int zeroBasedIndex) {
        if (pages.isEmpty()) {
            return List.of();
        }
        int clamped = Math.max(0, Math.min(zeroBasedIndex, pages.size() - 1));
        return pages.get(clamped);
    }
}
