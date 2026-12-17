package com.custom.autoplace.config;

import net.minecraft.network.chat.Component;

/**
 * Pilihan warna penanda visual slot hotbar untuk fitur Random Block Place.
 */
public enum MarkerColor {
    AQUA("color.autoplace.aqua", 0xFF33EEFF, 0x3833EEFF, 0x55FFFF),
    GOLD("color.autoplace.gold", 0xFFFFCC33, 0x38FFCC33, 0xFFCC44),
    GREEN("color.autoplace.green", 0xFF55FF77, 0x3855FF77, 0x55FF55),
    MAGENTA("color.autoplace.magenta", 0xFFFF66EE, 0x38FF66EE, 0xFF66EE),
    RED("color.autoplace.red", 0xFFFF5555, 0x38FF5555, 0xFF5555),
    WHITE("color.autoplace.white", 0xFFFFFFFF, 0x33FFFFFF, 0xFFFFFF);

    private final String translationKey;
    private final int borderArgb;
    private final int tintArgb;
    private final int textRgb;

    MarkerColor(String translationKey, int borderArgb, int tintArgb, int textRgb) {
        this.translationKey = translationKey;
        this.borderArgb = borderArgb;
        this.tintArgb = tintArgb;
        this.textRgb = textRgb;
    }

    public int borderArgb() {
        return borderArgb;
    }

    public int tintArgb() {
        return tintArgb;
    }

    public int textRgb() {
        return textRgb;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey).withStyle(s -> s.withColor(textRgb));
    }
}
