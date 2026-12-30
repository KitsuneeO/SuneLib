package com.sunelib.api;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Fluent builder for one {@link SunePage}. Every method returns this builder. */
public final class SunePageBuilder {
    private final SunePage page;

    SunePageBuilder(SunePage page) {
        this.page = page;
    }

    public SunePageBuilder toggle(String id, String label, String description, boolean defaultValue) {
        return toggle(id, label, description, defaultValue, null);
    }

    public SunePageBuilder toggle(String id, String label, String description, boolean defaultValue, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.BOOLEAN, defaultValue).listener(onChange));
        return this;
    }

    public SunePageBuilder slider(String id, String label, String description, double defaultValue, double min, double max, double step) {
        return slider(id, label, description, defaultValue, min, max, step, "", null);
    }

    public SunePageBuilder slider(String id, String label, String description, double defaultValue, double min, double max, double step, Consumer<SuneOption> onChange) {
        return slider(id, label, description, defaultValue, min, max, step, "", onChange);
    }

    public SunePageBuilder slider(String id, String label, String description, double defaultValue, double min, double max, double step, String suffix, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.DOUBLE, defaultValue).range(min, max, step).suffix(suffix).listener(onChange));
        return this;
    }

    /** Decimal slider with a display suffix, no callback. */
    public SunePageBuilder slider(String id, String label, String description, double defaultValue, double min, double max, double step, String suffix) {
        return slider(id, label, description, defaultValue, min, max, step, suffix, null);
    }

    /** Integer slider with a display suffix, no callback. */
    public SunePageBuilder intSlider(String id, String label, String description, int defaultValue, int min, int max, int step, String suffix) {
        return intSlider(id, label, description, defaultValue, min, max, step, suffix, null);
    }

    public SunePageBuilder intSlider(String id, String label, String description, int defaultValue, int min, int max, int step) {
        return intSlider(id, label, description, defaultValue, min, max, step, "", null);
    }

    public SunePageBuilder intSlider(String id, String label, String description, int defaultValue, int min, int max, int step, Consumer<SuneOption> onChange) {
        return intSlider(id, label, description, defaultValue, min, max, step, "", onChange);
    }

    public SunePageBuilder intSlider(String id, String label, String description, int defaultValue, int min, int max, int step, String suffix, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.INTEGER, defaultValue).range(min, max, step).suffix(suffix).listener(onChange));
        return this;
    }

    public SunePageBuilder choice(String id, String label, String description, String defaultValue, String... choices) {
        return choice(id, label, description, defaultValue, Arrays.asList(choices), null);
    }

    public SunePageBuilder choice(String id, String label, String description, String defaultValue, List<String> choices, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.CHOICE, defaultValue).choices(choices).listener(onChange));
        return this;
    }

    public SunePageBuilder choice(String id, String label, String description, String defaultValue, Consumer<SuneOption> onChange, String... choices) {
        return choice(id, label, description, defaultValue, Arrays.asList(choices), onChange);
    }

    public SunePageBuilder text(String id, String label, String description, String defaultValue, int maxLength) {
        return text(id, label, description, defaultValue, maxLength, null);
    }

    public SunePageBuilder text(String id, String label, String description, String defaultValue, int maxLength, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.TEXT, defaultValue == null ? "" : defaultValue).maxLength(maxLength).listener(onChange));
        return this;
    }

    public SunePageBuilder color(String id, String label, String description, int defaultRgb) {
        return color(id, label, description, defaultRgb, null);
    }

    public SunePageBuilder color(String id, String label, String description, int defaultRgb, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.COLOR, defaultRgb & 0xFFFFFF).listener(onChange));
        return this;
    }

    /** Colour option with the opt-in preset palette and editable hex field. */
    public SunePageBuilder paletteColor(String id, String label, String description, int defaultRgb) {
        return paletteColor(id, label, description, defaultRgb, null);
    }

    /** Colour option with the opt-in preset palette and editable hex field plus change callback. */
    public SunePageBuilder paletteColor(String id, String label, String description, int defaultRgb, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.COLOR, defaultRgb & 0xFFFFFF)
                .palettePicker(true)
                .listener(onChange));
        return this;
    }

    public SunePageBuilder keybind(String id, String label, String description, int defaultKeyCode) {
        return keybind(id, label, description, defaultKeyCode, null);
    }

    public SunePageBuilder keybind(String id, String label, String description, int defaultKeyCode, Consumer<SuneOption> onChange) {
        add(new SuneOption(id, label, description, OptionType.KEYBIND, defaultKeyCode).listener(onChange));
        return this;
    }

    private void add(SuneOption option) {
        if (page.option(option.id()) != null) {
            throw new IllegalArgumentException("Duplicate option id '" + option.id() + "' in page '" + page.id() + "'");
        }
        page.add(option);
    }
}
