package com.custom.coordshud.config;

import net.minecraft.network.chat.Component;

/**
 * 6 preset posisi jangkar HUD di layar.
 */
public enum HudPosition {
    ABOVE_HOTBAR("above_hotbar"),
    TOP_LEFT("top_left"),
    TOP_CENTER("top_center"),
    TOP_RIGHT("top_right"),
    BOTTOM_LEFT("bottom_left"),
    BOTTOM_RIGHT("bottom_right");

    private final String id;

    HudPosition(String id) {
        this.id = id;
    }

    public String getTranslationKey() {
        return "position.coordshud." + id;
    }

    public Component getDisplayName() {
        return Component.translatable(getTranslationKey());
    }
}
