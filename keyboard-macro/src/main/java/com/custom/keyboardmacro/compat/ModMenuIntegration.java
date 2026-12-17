package com.custom.keyboardmacro.compat;

import com.custom.keyboardmacro.gui.KeyboardMacroConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrasi opsional Mod Menu: tombol Config pada daftar Mods membuka KeyboardMacroConfigScreen.
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return KeyboardMacroConfigScreen::new;
    }
}
