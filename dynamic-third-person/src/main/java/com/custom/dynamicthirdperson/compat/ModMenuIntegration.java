package com.custom.dynamicthirdperson.compat;

import com.custom.dynamicthirdperson.gui.DynamicCameraConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrasi opsional Mod Menu: tombol Config pada daftar Mods membuka DynamicCameraConfigScreen.
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return DynamicCameraConfigScreen::new;
    }
}
