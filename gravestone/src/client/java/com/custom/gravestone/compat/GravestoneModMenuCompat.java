package com.custom.gravestone.compat;

import com.custom.gravestone.client.gui.GravestoneConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrasi opsional Mod Menu untuk membuka layar konfigurasi Gravestone dari menu Mods.
 */
public final class GravestoneModMenuCompat implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return GravestoneConfigScreen::new;
    }
}
