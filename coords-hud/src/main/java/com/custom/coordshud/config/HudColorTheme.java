package com.custom.coordshud.config;

import net.minecraft.network.chat.Component;

/**
 * Preset kombinasi tema warna cepat untuk menu pengaturan Warna & Gaya.
 */
public enum HudColorTheme {
    VANILLA_GOLD("vanilla_gold", HudColor.GOLD, HudColor.WHITE, HudColor.GOLD, HudColor.GOLD),
    OCEAN_AQUA("ocean_aqua", HudColor.AQUA, HudColor.WHITE, HudColor.YELLOW, HudColor.AQUA),
    EMERALD("emerald", HudColor.GREEN, HudColor.WHITE, HudColor.YELLOW, HudColor.GREEN),
    AMETHYST("amethyst", HudColor.LIGHT_PURPLE, HudColor.WHITE, HudColor.AQUA, HudColor.LIGHT_PURPLE),
    CRIMSON("crimson", HudColor.RED, HudColor.WHITE, HudColor.GOLD, HudColor.RED),
    MONOCHROME("monochrome", HudColor.GRAY, HudColor.WHITE, HudColor.GRAY, HudColor.GRAY);

    private final String id;
    private final HudColor labelColor;
    private final HudColor coordsColor;
    private final HudColor directionColor;
    private final HudColor timeColor;

    HudColorTheme(
        String id,
        HudColor labelColor,
        HudColor coordsColor,
        HudColor directionColor,
        HudColor timeColor
    ) {
        this.id = id;
        this.labelColor = labelColor;
        this.coordsColor = coordsColor;
        this.directionColor = directionColor;
        this.timeColor = timeColor;
    }

    public HudColor getLabelColor() {
        return labelColor;
    }

    public HudColor getCoordsColor() {
        return coordsColor;
    }

    public HudColor getDirectionColor() {
        return directionColor;
    }

    public HudColor getTimeColor() {
        return timeColor;
    }

    public String getTranslationKey() {
        return "theme.coordshud." + id;
    }

    public Component getColoredLabel() {
        return Component.translatable(getTranslationKey())
            .withStyle(style -> style.withColor(labelColor.getRgb()));
    }

    public boolean matches(CoordsHudConfig config) {
        return config.labelColor == labelColor
            && config.coordsColor == coordsColor
            && config.directionColor == directionColor
            && config.timeColor == timeColor;
    }
}
