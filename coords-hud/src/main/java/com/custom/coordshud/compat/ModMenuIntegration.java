package com.custom.coordshud.compat;

import com.custom.coordshud.gui.CoordsHudConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrasi opsional Mod Menu: tombol Config di daftar Mods membuka CoordsHudConfigScreen.
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return CoordsHudConfigScreen::new;
    }
}
