package com.custom.chibiplayer.compat;

import com.custom.chibiplayer.gui.ChibiConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrasi opsional Mod Menu: tombol Config di daftar Mods membuka ChibiConfigScreen.
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return ChibiConfigScreen::new;
    }
}
