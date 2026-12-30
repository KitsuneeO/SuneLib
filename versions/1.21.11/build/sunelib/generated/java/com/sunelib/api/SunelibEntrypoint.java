package com.sunelib.api;

/**
 * Optional Fabric entrypoint for mods that want their configs registered without depending on
 * SuneLib's client initializer order.
 *
 * <p>Add the implementing class to the {@code "sunelib"} entrypoint array in {@code fabric.mod.json}.
 * SuneLib invokes every entrypoint before the configuration menu is built.</p>
 */
@FunctionalInterface
public interface SunelibEntrypoint {
    void registerConfigs();
}
