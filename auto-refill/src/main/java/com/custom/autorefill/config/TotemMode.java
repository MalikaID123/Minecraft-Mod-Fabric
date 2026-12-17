package com.custom.autorefill.config;

import net.minecraft.network.chat.Component;

/**
 * Mode kerja Auto Switch Totem.
 */
public enum TotemMode {
    /**
     * Hanya mengganti Totem secara reaktif saat Totem yang sedang dipegang (Offhand/Main Hand) pecah.
     */
    ON_POP("option.autorefill.totem_mode.on_pop"),

    /**
     * Reaktif saat pecah + otomatis pasang Totem ke Offhand saat HP berada di bawah atau sama dengan batas.
     */
    LOW_HEALTH("option.autorefill.totem_mode.low_health"),

    /**
     * Reaktif saat pecah + otomatis mengisi Offhand setiap kali Offhand kosong dan ada Totem di inventory.
     */
    ALWAYS_OFFHAND("option.autorefill.totem_mode.always_offhand");

    private final String translationKey;

    TotemMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }
}
