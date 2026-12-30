package com.sunelib.glass;

/**
 * One rounded liquid-glass surface queued for the frame. All coordinates are in GUI-scaled units
 * with the origin at the top-left corner of the screen.
 */
public final class GlassPanel {
    public final float x;
    public final float y;
    public final float w;
    public final float h;
    public final float radius;

    public float tintR;
    public float tintG;
    public float tintB;
    public float tintAlpha;

    public float accentR;
    public float accentG;
    public float accentB;
    public float accentAlpha;

    /** Edge profile strength (inner rim ring + glow). */
    public float rim = 0.40f;
    /** Outer drop shadow alpha. */
    public float shadow = 0.15f;
    /** Specular sheen strength (top glare / inner shading). */
    public float sheen = 0.35f;

    /** Refraction strength (0 = no lensing). */
    public float refraction = 1.0f;
    /** Chromatic dispersion added to the refraction band. */
    public float dispersion = 0.20f;
    /** Refraction band width in GUI units. */
    public float thickness = 10.0f;
    /** When true the panel is a crisp translucent fill + inner stroke (cards, rows, chips). */
    public boolean flat = false;

    public float edgeR;
    public float edgeG;
    public float edgeB;
    public float edgeAlpha = 0.78f;
    /** Stroke width in GUI units for flat panels. */
    public float edgeWidth = 1.0f;

    /** Shadow expand + vertical offset in GUI units. */
    public float shadowExpand = 8.0f;
    public float shadowOffsetY = 4.0f;
    /** 0..1 amount of luminance tone compression applied to the refracted backdrop. */
    public float tone = 0.75f;

    /** Optional clip rectangle in GUI units (x1, y1, x2, y2); disabled when x2 <= x1. */
    public float clipX1 = -1f;
    public float clipY1 = -1f;
    public float clipX2 = -1f;
    public float clipY2 = -1f;

    public GlassPanel(float x, float y, float w, float h, float radius, int tintRgb, float tintAlpha) {
        this.x = x;
        this.y = y;
        this.w = Math.max(1f, w);
        this.h = Math.max(1f, h);
        this.radius = Math.max(0f, radius);
        this.tintR = ((tintRgb >> 16) & 0xFF) / 255f;
        this.tintG = ((tintRgb >> 8) & 0xFF) / 255f;
        this.tintB = (tintRgb & 0xFF) / 255f;
        this.tintAlpha = clamp(tintAlpha);
    }

    public GlassPanel accent(int rgb, float alpha) {
        this.accentR = ((rgb >> 16) & 0xFF) / 255f;
        this.accentG = ((rgb >> 8) & 0xFF) / 255f;
        this.accentB = (rgb & 0xFF) / 255f;
        this.accentAlpha = clamp(alpha);
        return this;
    }

    public GlassPanel rim(float rim) {
        this.rim = clamp(rim);
        return this;
    }

    public GlassPanel shadow(float alpha, float expand, float offsetY) {
        this.shadow = clamp(alpha);
        this.shadowExpand = Math.max(0f, expand);
        this.shadowOffsetY = offsetY;
        return this;
    }

    public GlassPanel sheen(float sheen) {
        this.sheen = clamp(sheen);
        return this;
    }

    public GlassPanel refraction(float strength, float dispersion, float thickness) {
        this.refraction = Math.max(0f, strength);
        this.dispersion = Math.max(0f, dispersion);
        this.thickness = Math.max(0f, thickness);
        return this;
    }

    public GlassPanel flat(boolean flat) {
        this.flat = flat;
        return this;
    }

    public GlassPanel edge(int rgb, float alpha) {
        this.edgeR = ((rgb >> 16) & 0xFF) / 255f;
        this.edgeG = ((rgb >> 8) & 0xFF) / 255f;
        this.edgeB = (rgb & 0xFF) / 255f;
        this.edgeAlpha = clamp(alpha);
        return this;
    }

    public GlassPanel edgeWidth(float width) {
        this.edgeWidth = Math.max(0.2f, width);
        return this;
    }

    public GlassPanel tone(float tone) {
        this.tone = clamp(tone);
        return this;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
