package com.custom.autorefill.config;

import net.minecraft.network.chat.Component;

/**
 * Prioritas pemilihan stack saat ditemukan lebih dari satu slot item yang cocok di inventory.
 */
public enum StackPreference {
    LARGEST_FIRST("option.autorefill.stack_pref.largest_first"),
    SMALLEST_FIRST("option.autorefill.stack_pref.smallest_first"),
    FIRST_SLOT("option.autorefill.stack_pref.first_slot");

    private final String translationKey;

    StackPreference(String translationKey) {
        this.translationKey = translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }
}
