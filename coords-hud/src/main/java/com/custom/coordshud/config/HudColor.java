package com.custom.coordshud.config;

import net.minecraft.network.chat.Component;

/**
 * Seluruh 16 warna resmi Minecraft (setara palet ChatFormatting standar).
 */
public enum HudColor {
    BLACK("black", 0x000000),
    DARK_BLUE("dark_blue", 0x0000AA),
    DARK_GREEN("dark_green", 0x00AA00),
    DARK_AQUA("dark_aqua", 0x00AAAA),
    DARK_RED("dark_red", 0xAA0000),
    DARK_PURPLE("dark_purple", 0xAA00AA),
    GOLD("gold", 0xFFAA00),
    GRAY("gray", 0xAAAAAA),
    DARK_GRAY("dark_gray", 0x555555),
    BLUE("blue", 0x5555FF),
    GREEN("green", 0x55FF55),
    AQUA("aqua", 0x55FFFF),
    RED("red", 0xFF5555),
    LIGHT_PURPLE("light_purple", 0xFF55FF),
    YELLOW("yellow", 0xFFFF55),
    WHITE("white", 0xFFFFFF);

    private final String id;
    private final int rgb;

    HudColor(String id, int rgb) {
        this.id = id;
        this.rgb = rgb;
    }

    public String getId() {
        return id;
    }

    public int getRgb() {
        return rgb;
    }

    public String getTranslationKey() {
        return "color.coordshud." + id;
    }

    public Component getColoredLabel() {
        return Component.translatable(getTranslationKey())
            .withStyle(style -> style.withColor(this.rgb));
    }
}
