package com.leverfall.musichud;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Integrates MusicHUD configuration screen into Mod Menu.
 * Author: by leverfall_
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return MusicHudConfigScreen::new;
    }
}
