package com.sunelib.api;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A persisted configuration document belonging to one mod. Each config owns ordered pages of
 * options and is stored as {@code config/sunelib/<modId>.json}.
 */
public final class SuneConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final String modId;
    private final String displayName;
    private final String description;
    private final String icon;
    private final int accentColor;
    private final List<SunePage> pages;
    private final List<Consumer<SuneConfig>> saveListeners = new ArrayList<>();
    private boolean dirty;

    private SuneConfig(Builder builder) {
        this.modId = builder.modId;
        this.displayName = builder.displayName;
        this.description = builder.description;
        this.icon = builder.icon;
        this.accentColor = builder.accentColor & 0xFFFFFF;
        this.pages = List.copyOf(builder.pages);
    }

    public static Builder builder(String modId, String displayName) {
        return new Builder(modId, displayName);
    }

    public String modId() { return modId; }
    public String displayName() { return displayName; }
    public String description() { return description; }
    public String icon() { return icon; }
    public int accentColor() { return accentColor; }
    public List<SunePage> pages() { return pages; }
    public boolean isDirty() { return dirty; }

    public Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("sunelib").resolve(modId + ".json");
    }

    public SunePage page(String pageId) {
        for (SunePage page : pages) {
            if (page.id().equals(pageId)) return page;
        }
        return null;
    }

    public SuneOption option(String pageId, String optionId) {
        SunePage page = page(pageId);
        return page == null ? null : page.option(optionId);
    }

    public int optionCount() {
        int count = 0;
        for (SunePage page : pages) count += page.options().size();
        return count;
    }

    public int changedCount() {
        int count = 0;
        for (SunePage page : pages) count += page.changedCount();
        return count;
    }

    public void markDirty() {
        dirty = true;
    }

    public void onSave(Consumer<SuneConfig> listener) {
        saveListeners.add(listener);
    }

    /** Reads the JSON file if present and applies stored values without firing callbacks. */
    public void load() {
        Path path = path();
        if (!Files.isRegularFile(path)) {
            dirty = false;
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonObject()) return;
            JsonObject object = root.getAsJsonObject();
            for (SunePage page : pages) {
                for (SuneOption option : page.options()) {
                    String key = page.id() + "." + option.id();
                    JsonElement element = object.get(key);
                    if (element != null && !element.isJsonNull()) {
                        option.applyLoaded(jsonToJava(element, option.type()));
                    }
                }
            }
            dirty = false;
        } catch (Exception e) {
            System.err.println("[SuneLib] Failed to read config for " + modId + ": " + e.getMessage());
        }
    }

    /** Writes all values to disk. Callbacks registered through {@link #onSave} are invoked. */
    public boolean save() {
        Path path = path();
        JsonObject object = new JsonObject();
        object.addProperty("_format", 1);
        for (SunePage page : pages) {
            for (SuneOption option : page.options()) {
                object.add(page.id() + "." + option.id(), javaToJson(option.valueRaw(), option.type()));
            }
        }
        try {
            Files.createDirectories(path.getParent());
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                GSON.toJson(object, writer);
            }
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicUnsupported) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
            for (Consumer<SuneConfig> listener : saveListeners) {
                try {
                    listener.accept(this);
                } catch (RuntimeException e) {
                    System.err.println("[SuneLib] Save listener failed for " + modId + ": " + e.getMessage());
                }
            }
            return true;
        } catch (IOException e) {
            System.err.println("[SuneLib] Failed to save config for " + modId + ": " + e.getMessage());
            return false;
        }
    }

    public boolean saveIfDirty() {
        return !dirty || save();
    }

    public void resetAll() {
        for (SunePage page : pages) {
            for (SuneOption option : page.options()) {
                option.reset();
            }
        }
    }

    public void resetPage(SunePage page) {
        for (SuneOption option : page.options()) {
            option.reset();
        }
    }

    private static JsonElement javaToJson(Object value, OptionType type) {
        switch (type) {
            case BOOLEAN:
                return GSON.toJsonTree((Boolean) value);
            case INTEGER:
            case KEYBIND:
            case COLOR:
                return GSON.toJsonTree(((Number) value).intValue());
            case DOUBLE:
                return GSON.toJsonTree(((Number) value).doubleValue());
            default:
                return GSON.toJsonTree(String.valueOf(value));
        }
    }

    private static Object jsonToJava(JsonElement element, OptionType type) {
        switch (type) {
            case BOOLEAN:
                return element.getAsBoolean();
            case INTEGER:
            case KEYBIND:
            case COLOR:
                return element.getAsInt();
            case DOUBLE:
                return element.getAsDouble();
            default:
                return element.getAsString();
        }
    }

    /** Fluent builder for {@link SuneConfig}. */
    public static final class Builder {
        private final String modId;
        private final String displayName;
        private String description = "";
        private String icon = "SL";
        private int accentColor = 0x7C5CFF;
        private final List<SunePage> pages = new ArrayList<>();

        private Builder(String modId, String displayName) {
            this.modId = Objects.requireNonNull(modId, "modId");
            this.displayName = displayName == null || displayName.isBlank() ? modId : displayName;
        }

        public Builder description(String description) { this.description = description == null ? "" : description; return this; }
        public Builder icon(String icon) { this.icon = icon == null || icon.isBlank() ? "SL" : icon; return this; }
        public Builder accentColor(int rgb) { this.accentColor = rgb & 0xFFFFFF; return this; }

        public Builder page(String id, String title, String description, String icon, Consumer<SunePageBuilder> writer) {
            SunePage page = new SunePage(id, title, description, icon);
            SunePageBuilder pageBuilder = new SunePageBuilder(page);
            writer.accept(pageBuilder);
            if (pages.stream().anyMatch(p -> p.id().equals(id))) {
                throw new IllegalArgumentException("Duplicate page id '" + id + "' in config '" + modId + "'");
            }
            pages.add(page);
            return this;
        }

        public Builder page(String id, String title, String icon, Consumer<SunePageBuilder> writer) {
            return page(id, title, "", icon, writer);
        }

        public SuneConfig build() {
            if (pages.isEmpty()) {
                throw new IllegalStateException("Config '" + modId + "' needs at least one page");
            }
            return new SuneConfig(this);
        }

        /** Builds the config, registers it with SuneLib and loads any persisted values. */
        public SuneConfig register() {
            return SuneLib.register(build());
        }
    }
}
