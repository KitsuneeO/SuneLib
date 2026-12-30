package com.sunelib.client;

import com.sunelib.api.SuneConfig;
import com.sunelib.api.SuneLib;
import com.sunelib.api.SuneKeys;
import com.sunelib.api.SunelibEntrypoint;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client initializer. Registers the built-in SuneLib showcase config and invokes every
 * {@code sunelib} entrypoint declared by connected mods authored by KitsuneeO. The same bootstrap
 * runs lazily from the Mod Menu factory, so configs are available even if a mod only ships a
 * Mod Menu integration.
 */
public final class SuneLibClient implements ClientModInitializer {
    /** Only configs coming from mods listing this author are shown in the SuneLib menu. */
    public static final String AUTHOR = "KitsuneeO";
    private static final Logger LOGGER = LoggerFactory.getLogger("SuneLib");
    private static boolean bootstrapped;

    public static synchronized void bootstrap() {
        if (bootstrapped) return;
        bootstrapped = true;

        registerDemoConfig();

        FabricLoader loader = FabricLoader.getInstance();
        for (EntrypointContainer<SunelibEntrypoint> container : loader.getEntrypointContainers("sunelib", SunelibEntrypoint.class)) {
            ModMetadata metadata = container.getProvider().getMetadata();
            if (!isAuthoredByKitsuneeO(metadata)) {
                LOGGER.info("[SuneLib] Ignoring config entrypoint from '{}' because its author is not {}", metadata.getId(), AUTHOR);
                continue;
            }
            try {
                container.getEntrypoint().registerConfigs();
            } catch (Throwable t) {
                LOGGER.error("[SuneLib] Failed to run sunelib entrypoint from {}", metadata.getId(), t);
            }
        }
        LOGGER.info("[SuneLib] Loaded {} config(s) by {}", SuneLib.configs().size(), AUTHOR);
    }

    /** Returns true when the mod metadata lists KitsuneeO as one of its authors. */
    public static boolean isAuthoredByKitsuneeO(ModMetadata metadata) {
        if (metadata == null) return false;
        for (Person author : metadata.getAuthors()) {
            if (author != null && author.getName() != null && AUTHOR.equalsIgnoreCase(author.getName().trim())) {
                return true;
            }
        }
        return false;
    }

    private static void registerDemoConfig() {
        if (SuneLib.isRegistered(SuneLib.MOD_ID)) return;
        SuneConfig.builder(SuneLib.MOD_ID, "SuneLib Showcase")
                .description("A config / utility library for KitsuneeO mods. Third-party notices: see THIRD_PARTY_NOTICES.md (includes MIT-licensed WalksyLib code).")
                .icon("SL")
                .accentColor(0x6EA8FF)
                .page("general", "General", "Toggles, choices and key bindings", "G", page -> page
                        .toggle("glass_enabled", "Liquid glass", "Render the whole menu with SuneLib's glass compositor", true)
                        .toggle("glass_animation", "Ambient aurora", "Animate the ambient backdrop behind the glass", true)
                        .choice("corner_style", "Corner style", "How round the panels and pills look", "Rounded", "Rounded", "Soft", "Sharp")
                        .choice("ui_density", "Row density", "Amount of vertical room each option takes", "Comfortable", "Comfortable", "Compact", "Spacious")
                        .keybind("menu_key", "Open menu key", "Default key other mods may use to open this menu", SuneKeys.KEY_RIGHT_SHIFT))
                .page("appearance", "Appearance", "Sliders and colour controls for the glass pass", "A", page -> page
                        .slider("glass_strength", "Glass strength", "Tint strength of the glass surface", 0.72, 0.0, 1.0, 0.01)
                        .slider("glass_saturation", "Blur saturation", "Saturation boost applied to the frosted backdrop", 1.10, 0.5, 2.0, 0.05)
                        .intSlider("blur_passes", "Blur quality", "Number of blur iterations", 3, 1, 6, 1)
                        .intSlider("border_glow", "Border glow", "Intensity of the rim light around panels", 75, 0, 100, 5, "%")
                        .color("accent_color", "Accent colour", "Accent used by highlights, fills and badges", 0x6EA8FF)
                        .toggle("panel_shadows", "Panel shadows", "Soft drop shadows under glass surfaces", true))
                .page("controls", "Controls", "Text inputs, key binds and more sliders", "C", page -> page
                        .text("display_name", "Display name", "Name shown in the header badge", "KitsuneeO", 24)
                        .text("command_prefix", "Command prefix", "Prefix used for example commands", "!sunelib", 16)
                        .keybind("quick_toggle", "Quick toggle key", "Key used to toggle the glass pass", SuneKeys.KEY_F6)
                        .keybind("secondary_key", "Secondary key", "An extra key binding with no default", 0)
                        .slider("ui_scale", "HUD scale", "Scale multiplier for example HUD elements", 1.0, 0.5, 2.0, 0.05, "x")
                        .intSlider("fade_ticks", "Fade duration", "Fade in and out duration in ticks", 12, 0, 40, 1, "t")
                        .color("highlight_color", "Highlight colour", "Colour used for selected rows", 0xFFB86B))
                .page("scrolling", "Scrolling", "A longer page to exercise the scrollable list", "L", page -> page
                        .slider("item_spacing", "Item spacing", "Gap in pixels between list entries", 4.0, 0.0, 12.0, 0.5, "px")
                        .slider("item_radius", "Item radius", "Corner radius of list entries", 10.0, 0.0, 18.0, 1.0, "px")
                        .slider("shadow_depth", "Shadow depth", "Strength of the drop shadow", 0.4, 0.0, 1.0, 0.05)
                        .slider("sheen", "Top sheen", "Brightness of the specular sheen", 0.55, 0.0, 1.0, 0.05)
                        .slider("animation_speed", "Animation speed", "How quickly hover highlights settle", 14.0, 4.0, 30.0, 1.0)
                        .intSlider("max_rows", "Max visible rows", "Soft cap for list previews", 8, 3, 20, 1)
                        .choice("sort_mode", "Sort mode", "How options are ordered in previews", "Default", "Default", "Alphabetical", "By type")
                        .text("filter", "Filter text", "Example text filter", "", 32)
                        .color("row_tint", "Row tint", "Tint blended into option rows", 0x16223C)
                        .toggle("compact_rows", "Compact rows", "Reduce row height in previews", false)
                        .toggle("show_descriptions", "Show descriptions", "Display option descriptions under labels", true)
                        .toggle("remember_scroll", "Remember scroll", "Restore the last scroll position per page", true)
                        .keybind("jump_first", "Jump to first", "Scroll back to the top of a page", SuneKeys.KEY_HOME))
                .register();
    }

    @Override
    public void onInitializeClient() {
        bootstrap();
    }
}
