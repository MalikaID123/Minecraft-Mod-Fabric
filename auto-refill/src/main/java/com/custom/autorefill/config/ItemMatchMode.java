package com.custom.autorefill.config;

import net.minecraft.network.chat.Component;

/**
 * Mode pencocokan item pengganti di inventory.
 */
public enum ItemMatchMode {
    EXACT_COMPONENTS("option.autorefill.match_mode.exact_components"),
    SAME_ITEM("option.autorefill.match_mode.same_item");

    private final String translationKey;

    ItemMatchMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }
}
