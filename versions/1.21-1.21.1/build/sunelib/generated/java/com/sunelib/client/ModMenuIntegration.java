package com.sunelib.client;

import com.sunelib.api.SuneConfig;
import com.sunelib.api.SuneLib;
import com.sunelib.client.ui.SuneConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mod Menu entrypoint. The "Configure" button on SuneLib's own row opens the showcase config;
 * connected mods get their own entry in Mod Menu's config screen map.
 */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            SuneLibClient.bootstrap();
            SuneConfig config = SuneLib.get(SuneLib.MOD_ID);
            if (config == null) {
                if (SuneLib.configs().isEmpty()) return parent;
                config = SuneLib.configs().get(0);
            }
            return new SuneConfigScreen(parent, config);
        };
    }

    @Override
    public Map<String, ConfigScreenFactory<?>> getProvidedConfigScreenFactories() {
        SuneLibClient.bootstrap();
        Map<String, ConfigScreenFactory<?>> screens = new LinkedHashMap<>();
        for (SuneConfig config : SuneLib.configs()) {
            if (SuneLib.MOD_ID.equals(config.modId())) continue;
            screens.put(config.modId(), parent -> new SuneConfigScreen(parent, config));
        }
        return screens;
    }
}
