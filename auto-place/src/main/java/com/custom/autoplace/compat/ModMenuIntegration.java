package com.custom.autoplace.compat;

import com.custom.autoplace.gui.AutoPlaceConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrasi opsional Mod Menu: tombol Config pada daftar Mods membuka AutoPlaceConfigScreen.
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return AutoPlaceConfigScreen::new;
    }
}
