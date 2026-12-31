package dev.freeframes;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public final class MenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<OptionsScreen> getModConfigScreenFactory() {
        return OptionsScreen::new;
    }
}
