package com.sunelib.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A single persisted configuration value.
 *
 * <p>Options are created through {@link SunePageBuilder}; mods normally only read values with the
 * typed getters and update them through {@link #setValue(Object)} or the generated menu.</p>
 */
public final class SuneOption {
    private final String id;
    private final String label;
    private final String description;
    private final OptionType type;
    private final Object defaultValue;
    private Object value;

    private double min;
    private double max;
    private double step;
    private String suffix = "";
    private List<String> choices = Collections.emptyList();
    private int maxLength = 256;
    private boolean palettePicker;
    private Consumer<SuneOption> changeListener;

    SuneOption(String id, String label, String description, OptionType type, Object defaultValue) {
        this.id = Objects.requireNonNull(id, "id");
        this.label = Objects.requireNonNull(label, "label");
        this.description = description == null ? "" : description;
        this.type = Objects.requireNonNull(type, "type");
        this.defaultValue = normalize(defaultValue);
        this.value = this.defaultValue;
    }

    SuneOption range(double min, double max, double step) {
        this.min = min;
        this.max = max;
        this.step = step <= 0 ? 1.0 : step;
        this.value = normalize(this.value);
        return this;
    }

    SuneOption choices(List<String> choices) {
        this.choices = List.copyOf(choices);
        this.value = normalize(this.value);
        return this;
    }

    SuneOption maxLength(int maxLength) {
        this.maxLength = Math.max(1, maxLength);
        this.value = normalize(this.value);
        return this;
    }

    SuneOption suffix(String suffix) {
        this.suffix = suffix == null ? "" : suffix;
        return this;
    }

    SuneOption listener(Consumer<SuneOption> listener) {
        this.changeListener = listener;
        return this;
    }

    SuneOption palettePicker(boolean enabled) {
        this.palettePicker = enabled;
        return this;
    }

    public String id() { return id; }
    public String label() { return label; }
    public String description() { return description; }
    public OptionType type() { return type; }
    public Object defaultValueRaw() { return defaultValue; }
    public Object valueRaw() { return value; }
    public double min() { return min; }
    public double max() { return max; }
    public double step() { return step; }
    public String suffix() { return suffix; }
    public List<String> choices() { return choices; }
    public int maxLength() { return maxLength; }
    /** True when this colour option uses the opt-in preset palette and hex picker. */
    public boolean hasPalettePicker() { return palettePicker; }

    public boolean isDefault() {
        return Objects.equals(value, defaultValue);
    }

    public boolean getBoolean() { return (Boolean) value; }
    public double getDouble() { return ((Number) value).doubleValue(); }
    public int getInt() { return ((Number) value).intValue(); }
    public String getString() { return String.valueOf(value); }
    public int getColor() { return ((Number) value).intValue() & 0xFFFFFF; }
    public int getKeyCode() { return ((Number) value).intValue(); }

    public int getChoiceIndex() {
        int index = choices.indexOf(String.valueOf(value));
        return Math.max(0, index);
    }

    /** Returns a 0..1 slider fraction for numeric options. */
    public float fraction() {
        if (max <= min) return 0f;
        return (float) Math.max(0.0, Math.min(1.0, (getDouble() - min) / (max - min)));
    }

    public void setFraction(double fraction) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        double raw = min + clamped * (max - min);
        double snapped = min + Math.round((raw - min) / step) * step;
        snapped = Math.max(min, Math.min(max, snapped));
        if (type == OptionType.INTEGER) {
            setValue((int) Math.round(snapped));
        } else {
            setValue(snapped);
        }
    }

    public void setValue(Object newValue) {
        Object normalized = normalize(newValue);
        if (Objects.equals(value, normalized)) return;
        value = normalized;
        if (changeListener != null) {
            changeListener.accept(this);
        }
    }

    /** Sets the value without firing the change listener (used while loading JSON). */
    void applyLoaded(Object loaded) {
        this.value = normalize(loaded);
    }

    public void reset() {
        setValue(defaultValue);
    }

    Object normalize(Object input) {
        if (input == null) return defaultValue != null ? defaultValue : fallbackForType();
        switch (type) {
            case BOOLEAN:
                if (input instanceof Boolean b) return b;
                if (input instanceof Number n) return n.intValue() != 0;
                return Boolean.parseBoolean(input.toString());
            case INTEGER:
            case DOUBLE: {
                double parsed;
                if (input instanceof Number n) {
                    parsed = n.doubleValue();
                } else {
                    try {
                        parsed = Double.parseDouble(input.toString());
                    } catch (NumberFormatException e) {
                        parsed = defaultValue instanceof Number n ? n.doubleValue() : 0.0;
                    }
                }
                if (max > min) {
                    parsed = Math.max(min, Math.min(max, parsed));
                }
                if (step > 0 && max > min) {
                    parsed = min + Math.round((parsed - min) / step) * step;
                    parsed = Math.max(min, Math.min(max, parsed));
                }
                if (type == OptionType.INTEGER) {
                    return (int) Math.round(parsed);
                }
                // Trim floating point noise from step snapping.
                return Math.round(parsed * 1_000_000.0) / 1_000_000.0;
            }
            case CHOICE: {
                String text = String.valueOf(input);
                if (!choices.isEmpty() && !choices.contains(text)) {
                    return choices.contains(String.valueOf(defaultValue)) ? String.valueOf(defaultValue) : choices.get(0);
                }
                return text;
            }
            case TEXT: {
                String text = String.valueOf(input);
                return text.length() > maxLength ? text.substring(0, maxLength) : text;
            }
            case COLOR: {
                int rgb;
                if (input instanceof Number n) {
                    rgb = n.intValue();
                } else {
                    try {
                        String s = input.toString().trim();
                        if (s.startsWith("#")) s = s.substring(1);
                        if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
                        rgb = (int) Long.parseLong(s, 16);
                    } catch (NumberFormatException e) {
                        rgb = 0;
                    }
                }
                return rgb & 0xFFFFFF;
            }
            case KEYBIND: {
                if (input instanceof Number n) return n.intValue();
                try {
                    return Integer.parseInt(input.toString().trim());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
            default:
                return input;
        }
    }

    private Object fallbackForType() {
        switch (type) {
            case BOOLEAN: return Boolean.FALSE;
            case INTEGER: case KEYBIND: case COLOR: return 0;
            case DOUBLE: return 0.0;
            case CHOICE: return choices.isEmpty() ? "" : choices.get(0);
            default: return "";
        }
    }

    /** Public helper used by config deserializers. */
    public static List<String> listOf(String... values) {
        List<String> list = new ArrayList<>();
        Collections.addAll(list, values);
        return List.copyOf(list);
    }
}
