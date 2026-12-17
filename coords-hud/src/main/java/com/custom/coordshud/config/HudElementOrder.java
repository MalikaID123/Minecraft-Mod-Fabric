package com.custom.coordshud.config;

import net.minecraft.network.chat.Component;

/**
 * 6 kombinasi urutan elemen utama HUD (Koordinat XYZ, Arah Mata Angin, Waktu).
 */
public enum HudElementOrder {
    XYZ_DIR_TIME("xyz_dir_time", Part.COORDS, Part.DIRECTION, Part.TIME),
    XYZ_TIME_DIR("xyz_time_dir", Part.COORDS, Part.TIME, Part.DIRECTION),
    DIR_XYZ_TIME("dir_xyz_time", Part.DIRECTION, Part.COORDS, Part.TIME),
    DIR_TIME_XYZ("dir_time_xyz", Part.DIRECTION, Part.TIME, Part.COORDS),
    TIME_XYZ_DIR("time_xyz_dir", Part.TIME, Part.COORDS, Part.DIRECTION),
    TIME_DIR_XYZ("time_dir_xyz", Part.TIME, Part.DIRECTION, Part.COORDS);

    public enum Part {
        COORDS,
        DIRECTION,
        TIME
    }

    private final String id;
    private final Part[] parts;

    HudElementOrder(String id, Part first, Part second, Part third) {
        this.id = id;
        this.parts = new Part[] { first, second, third };
    }

    public Part[] getParts() {
        return parts.clone();
    }

    public String getTranslationKey() {
        return "order.coordshud." + id;
    }

    public Component getDisplayName() {
        return Component.translatable(getTranslationKey());
    }
}
