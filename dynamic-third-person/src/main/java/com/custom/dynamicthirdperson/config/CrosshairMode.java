package com.custom.dynamicthirdperson.config;

import net.minecraft.network.chat.Component;

/**
 * Mode tampilan crosshair ketika berada di mode Third Person.
 */
public enum CrosshairMode {
    DYNAMIC("option.dynamicthirdperson.crosshair.dynamic"),
    CENTERED("option.dynamicthirdperson.crosshair.centered"),
    HIDDEN("option.dynamicthirdperson.crosshair.hidden");

    private final String translationKey;

    CrosshairMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }
}
