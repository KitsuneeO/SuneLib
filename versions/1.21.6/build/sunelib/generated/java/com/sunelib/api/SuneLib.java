package com.sunelib.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Global registry of configs connected to SuneLib. Mods normally call
 * {@code SuneConfig.builder(...).page(...).register()} or implement {@link SunelibEntrypoint}.
 */
public final class SuneLib {
    public static final String MOD_ID = "sunelib";
    public static final String MOD_NAME = "SuneLib";
    public static final String VERSION = "1.0.0";

    private static final Map<String, SuneConfig> CONFIGS = new LinkedHashMap<>();

    private SuneLib() {}

    /** Registers a config, replacing any previous registration for the same mod id. */
    public static synchronized SuneConfig register(SuneConfig config) {
        SuneConfig previous = CONFIGS.put(config.modId(), config);
        if (previous != config) {
            config.load();
        }
        return config;
    }

    public static synchronized SuneConfig get(String modId) {
        return CONFIGS.get(modId);
    }

    public static synchronized List<SuneConfig> configs() {
        return Collections.unmodifiableList(new ArrayList<>(CONFIGS.values()));
    }

    public static synchronized boolean isRegistered(String modId) {
        return CONFIGS.containsKey(modId);
    }

    public static synchronized void saveAllDirty() {
        for (SuneConfig config : CONFIGS.values()) {
            config.saveIfDirty();
        }
    }
}
