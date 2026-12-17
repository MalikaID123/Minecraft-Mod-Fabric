package com.autocinematic.compat;

import com.autocinematic.gui.AutoCinematicConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Optional Mod Menu integration providing direct access to {@link AutoCinematicConfigScreen}.
 * Only loaded when Mod Menu is installed.
 */
public class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return AutoCinematicConfigScreen::new;
	}
}
