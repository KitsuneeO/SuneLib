package com.sunelib.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A named group of options shown as one page in the SuneLib menu. */
public final class SunePage {
    private final String id;
    private final String title;
    private final String description;
    private final String icon;
    private final List<SuneOption> options = new ArrayList<>();

    SunePage(String id, String title, String description, String icon) {
        this.id = Objects.requireNonNull(id, "id");
        this.title = title == null || title.isBlank() ? id : title;
        this.description = description == null ? "" : description;
        this.icon = icon == null || icon.isBlank() ? "#" : icon;
    }

    void add(SuneOption option) {
        options.add(option);
    }

    public String id() { return id; }
    public String title() { return title; }
    public String description() { return description; }
    public String icon() { return icon; }
    public List<SuneOption> options() { return Collections.unmodifiableList(options); }

    public SuneOption option(String optionId) {
        for (SuneOption option : options) {
            if (option.id().equals(optionId)) return option;
        }
        return null;
    }

    public int changedCount() {
        int count = 0;
        for (SuneOption option : options) {
            if (!option.isDefault()) count++;
        }
        return count;
    }
}
