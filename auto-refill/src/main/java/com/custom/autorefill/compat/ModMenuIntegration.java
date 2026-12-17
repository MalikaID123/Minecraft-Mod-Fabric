package com.custom.autorefill.compat;

import com.custom.autorefill.gui.AutoRefillConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrasi opsional Mod Menu: tombol Config pada daftar Mods membuka AutoRefillConfigScreen.
 */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return AutoRefillConfigScreen::new;
    }
}
