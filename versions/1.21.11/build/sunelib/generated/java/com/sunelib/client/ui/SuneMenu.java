package com.sunelib.client.ui;

import com.sunelib.api.OptionType;
import com.sunelib.api.SuneConfig;
import com.sunelib.api.SuneKeys;
import com.sunelib.api.SuneLib;
import com.sunelib.api.SuneOption;
import com.sunelib.api.SunePage;
import com.sunelib.glass.GlassRenderer;
import com.sunelib.glass.GlassText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Version-independent liquid-glass configuration menu. {@link #queueGlass} lays out the whole
 * screen, queues every glass surface, icon and text run into {@link GlassRenderer}; the version
 * adapter then flushes the glass pass. {@link #drawText(MenuCanvas)} is kept as a no-op for
 * adapter compatibility because all text is rasterised inside the glass pass itself.
 */
public final class SuneMenu {
    // Theme (dark) — ARGB text colours and RGB fills.
    private static final int LABEL = 0xFFFFFFFF;
    private static final int LABEL_SOFT = 0xE6FFFFFF;
    private static final int SECONDARY = 0x8CFFFFFF;
    private static final int TERTIARY = 0x40FFFFFF;
    private static final int DESTRUCTIVE = 0xFFFF4F44;
    private static final int SEPARATOR_RGB = 0xFFFFFF;
    private static final float SEPARATOR_ALPHA = 0x24 / 255f;
    private static final int WHITE = 0xFFFFFF;
    private static final int ACCENT_BLUE = 0x6EA8FF;
    private static final float CAP_RATIO = 0.59043f;

    // Layout constants in design pixels (multiplied by u every frame).
    private static final float U_SCALE = 1.42f;
    private static final float PANEL_FRACTION = Math.min(0.96f, 0.6085f * U_SCALE);
    private static final float PANEL_RADIUS = 18f;
    private static final float SIDEBAR_MARGIN = 8f;
    private static final float SIDEBAR_RADIUS = 10f;
    private static final float SIDEBAR_PADDING = 12f;
    private static final float SIDEBAR_CONTENT_TOP = 18f;
    private static final float MODS_HEADER_HEIGHT = 6f;
    private static final float MODS_HEADER_GAP = 8f;
    private static final float SIDEBAR_ROW_H = 20f;
    private static final float SIDEBAR_ROW_GAP = 2f;
    private static final float SEARCH_W = 160f;
    private static final float SEARCH_H = 18f;
    private static final float RESET_GAP = 8f;
    private static final float TITLE_SIZE = 17f;
    private static final float AUTHOR_SIZE = 10f;
    private static final float SUBTITLE_SIZE = 11f;
    private static final float SUBTITLE_LINE_ADV = 14f;
    private static final float TITLE_AUTHOR_GAP = 6f;
    private static final float TITLE_SUBTITLE_GAP = 2f;
    private static final float TITLE_TABS_GAP = 10f;
    private static final float TAB_BAR_H = 26f;
    private static final float TAB_TEXT_SIZE = 11f;
    private static final float TAB_PAD_X = 14f;
    private static final float TAB_OUTER_PAD = 6f;
    private static final float TAB_INSET = 3f;
    private static final float TAB_SCROLL_GAP = 8f;
    private static final float GROUP_HEADER_H = 18f;
    private static final float GROUP_GAP = 14f;
    private static final float GROUP_TEXT_SIZE = 13f;
    private static final float ROW_BASE_H = 22f;
    private static final float ROW_PAD_X = 8f;
    private static final float LABEL_SIZE = 11f;
    private static final float DESC_SIZE = 10f;
    private static final float DESC_LINE_ADV = 12.8f;
    private static final float CARD_RADIUS = 6f;
    private static final float TOGGLE_W = 30f;
    private static final float TOGGLE_H = 13f;
    private static final float TOGGLE_INSET = 1.2f;
    private static final float KNOB_RATIO = 1.5f;
    private static final float SLIDER_KNOB_H = 12f;
    private static final float SLIDER_TRACK_H = 5f;
    private static final float SLIDER_FIELD_H = 18f;
    private static final float FIELD_TEXT_RATIO = 0.55f;
    private static final float PILL_H = 16f;
    private static final float KEYBIND_H = 15.4f;
    private static final float TEXT_FIELD_RATIO = 0.72f;
    private static final float TEXT_INSET = 5f;
    private static final float SWATCH_H = 14.3f;
    private static final float SWATCH_RATIO = 1.9f;
    private static final float COLOR_BAND_H = 24f;
    private static final float COLOR_PALETTE_BAND_H = 60f;
    private static final float COLOR_TOP_H = 25.5f;
    private static final float COLOR_SWATCH_SIZE = 11f;
    private static final float COLOR_SWATCH_GAP = 3.5f;
    private static final int COLOR_PALETTE_COLS = 10;
    private static final float CHOICE_ROW_RATIO = 1.4f;
    private static final float SCROLLBAR_W = 2.5f;
    private static final float SCROLLBAR_GUTTER = 6f;
    private static final float SCROLL_STEP = 30f;
    private static final float SCROLL_RATE = 14f;

    private final List<SuneConfig> configs;
    private SuneConfig config;
    private int pageIndex;

    // Interaction state
    private SuneOption editingText;
    private int textCaret;
    private SuneOption listeningKey;
    private SuneOption expandedColor;
    private SuneOption hexEditing;
    private String hexBuffer = "";
    private int hexCaret;
    private boolean hexSelectAll;
    private int hexOriginalRgb;
    private SuneOption draggingOption;
    private int draggingChannel = -2; // -2 idle, -1 main slider, 0..2 RGB channels
    private SuneOption pressedToggle;
    private float togglePressX;
    private boolean toggleDragged;
    private float toggleDragT;
    private String pressedId;
    private SuneOption choiceOpenOption;
    private Rect choiceOpenAnchor;
    private float popScroll;
    private float popScrollTarget;
    private float popMaxScroll;
    private float popOpenAnim;
    private boolean searchEditing;
    private String searchQuery = "";

    // Scroll state
    private float contentScroll;
    private float contentScrollTarget;
    private float contentMaxScroll;
    private float sideScroll;
    private float sideScrollTarget;
    private float sideMaxScroll;

    // Animation / timing
    private long lastFrameNanos;
    private float time;
    private float dt;
    private final Map<String, Float> hoverAnim = new HashMap<>();
    private final Map<String, Float> pressAnim = new HashMap<>();
    private final Map<String, ToggleAnim> toggleAnims = new HashMap<>();
    private final Map<String, SliderAnim> sliderAnims = new HashMap<>();
    private final Map<String, Float> colorExpandAnim = new HashMap<>();

    // Dual-spring liquid tab indicator
    private final Spring1D tabLeft = new Spring1D(0f);
    private final Spring1D tabRight = new Spring1D(0f);
    private boolean tabSpringInit;
    private int lastTabIndex = -1;
    private String lastTabModId = "";
    private float tabGlow;
    private float tabLastTargetL;
    private float pageTrans = 1f;
    private float pageSlideDir = 1f;

    // Smooth sliding sidebar highlight
    private final Spring1D sidePillY = new Spring1D(0f);
    private boolean sideSpringInit;

    // Button feedback: reset icon spin + pill value bounce
    private float resetSpin;
    private final Map<String, Spring1D> valuePops = new HashMap<>();
    private final Map<String, String> lastValues = new HashMap<>();

    // Status line
    private String status = "";
    private long statusUntilMs;

    // Per-frame layout
    private float u = 1f;
    private float frameW, frameH, mx, my;
    private float panelX, panelY, panelW, panelH;
    private float sideX, sideY, sideW, sideH, sideListX, sideListW, sideListTop, sideListBottom;
    private float contentX, contentY, contentW;
    private float scrollTop, scrollBottom, scrollX, scrollW;
    private float tabsY;
    private float searchX, searchY, searchW, searchH;
    private float resetX, resetY, resetW, resetH;
    private int accent;
    private boolean searching;
    private String searchLower = "";
    private boolean mouseCoveredByPopover;
    private boolean popoverOpenThisFrame;
    private SuneMenu.Rect searchRect, searchClearRect, resetRect;

    // Views rebuilt every frame
    private final List<TabView> tabViews = new ArrayList<>();
    private final List<SideView> sideViews = new ArrayList<>();
    private final List<OptionView> optionViews = new ArrayList<>();
    private final Map<SuneOption, OptionView> optionViewMap = new HashMap<>();
    private PopoverView popoverView;

    // Live look/behaviour driven by SuneLib's own showcase config.
    private boolean showcase;
    private boolean optGlass = true;
    private boolean optAurora = true;
    private float optCorner = 1f;
    private float optUiScale = 1f;
    private boolean optPanelShadows = true;
    private boolean optCompactRows = false;
    private boolean optShowDescriptions = true;
    private boolean optRememberScroll = true;
    private int optAccentColor = ACCENT_BLUE;
    private int optHighlight = 0xFFB86B;
    private int optRowTint = 0x16223C;
    private int optMenuKey = SuneKeys.KEY_RIGHT_SHIFT;
    private int optQuickToggle = SuneKeys.KEY_F6;
    private int optJumpFirst = SuneKeys.KEY_HOME;
    private int optFadeTicks = 12;
    private int optMaxRows = 8;
    private float optGlassStrength = 0.72f;
    private float optSaturation = 1.1f;
    private int optBlurPasses = 4;
    private float optBorderGlow = 75f;
    private float optItemSpacing = 4f;
    private float optItemRadius = 10f;
    private float optShadowDepth = 0.4f;
    private float optSheen = 0.55f;
    private float optAnimSpeed = 14f;
    private float optRowMul = 1f;
    private String optSort = "Default";
    private String optFilter = "";
    private String optDisplayName = "KitsuneeO";
    private String optCommandPrefix = "!sunelib";
    private final Map<String, Float> pageScrollMemory = new HashMap<>();

    public SuneMenu(SuneConfig initial) {
        this.configs = new ArrayList<>(SuneLib.configs());
        SuneConfig selected = initial;
        if (selected != null) {
            int existing = -1;
            for (int i = 0; i < configs.size(); i++) {
                if (configs.get(i).modId().equals(selected.modId())) {
                    existing = i;
                    break;
                }
            }
            if (existing >= 0) configs.set(existing, selected);
            else configs.add(selected);
        }
        if (selected == null && !configs.isEmpty()) selected = configs.get(0);
        if (selected == null) throw new IllegalStateException("SuneMenu requires at least one registered config");
        this.config = selected;
    }

    public SuneConfig config() {
        return config;
    }

    private SuneOption showcaseOption(String pageId, String optionId) {
        if (!SuneLib.MOD_ID.equals(config.modId())) return null;
        return config.option(pageId, optionId);
    }

    private void refreshShowcaseOptions() {
        showcase = SuneLib.MOD_ID.equals(config.modId());
        optGlass = true;
        optAurora = true;
        optCorner = 1f;
        optUiScale = 1f;
        optPanelShadows = true;
        optCompactRows = false;
        optShowDescriptions = true;
        optRememberScroll = true;
        optAccentColor = config.accentColor();
        optHighlight = 0xFFB86B;
        optRowTint = 0x16223C;
        optMenuKey = SuneKeys.KEY_RIGHT_SHIFT;
        optQuickToggle = SuneKeys.KEY_F6;
        optJumpFirst = SuneKeys.KEY_HOME;
        optFadeTicks = 12;
        optMaxRows = 8;
        optGlassStrength = 0.72f;
        optSaturation = 1f;
        optBlurPasses = 4;
        optBorderGlow = 75f;
        optItemSpacing = 4f;
        optItemRadius = 10f;
        optShadowDepth = 0.4f;
        optSheen = 0.55f;
        optAnimSpeed = 14f;
        optSort = "Default";
        optFilter = "";
        optDisplayName = "KitsuneeO";
        optCommandPrefix = "!sunelib";
        float density = 1f;
        if (!showcase) {
            optRowMul = 1f;
            return;
        }
        SuneOption o;
        if ((o = showcaseOption("general", "glass_enabled")) != null) optGlass = o.getBoolean();
        if ((o = showcaseOption("general", "glass_animation")) != null) optAurora = o.getBoolean();
        if ((o = showcaseOption("general", "corner_style")) != null) {
            String cs = o.getString();
            optCorner = "Sharp".equals(cs) ? 0.10f : "Soft".equals(cs) ? 0.55f : 1f;
        }
        if ((o = showcaseOption("general", "ui_density")) != null) {
            String ds = o.getString();
            density = "Compact".equals(ds) ? 0.80f : "Spacious".equals(ds) ? 1.30f : 1f;
        }
        if ((o = showcaseOption("general", "menu_key")) != null) optMenuKey = o.getKeyCode();

        if ((o = showcaseOption("appearance", "glass_strength")) != null) optGlassStrength = (float) o.getDouble();
        if ((o = showcaseOption("appearance", "glass_saturation")) != null) optSaturation = (float) o.getDouble();
        if ((o = showcaseOption("appearance", "blur_passes")) != null) optBlurPasses = o.getInt();
        if ((o = showcaseOption("appearance", "border_glow")) != null) optBorderGlow = (float) o.getDouble();
        if ((o = showcaseOption("appearance", "accent_color")) != null) optAccentColor = o.getColor();
        if ((o = showcaseOption("appearance", "panel_shadows")) != null) optPanelShadows = o.getBoolean();

        if ((o = showcaseOption("controls", "display_name")) != null) optDisplayName = o.getString();
        if ((o = showcaseOption("controls", "command_prefix")) != null) optCommandPrefix = o.getString();
        if ((o = showcaseOption("controls", "quick_toggle")) != null) optQuickToggle = o.getKeyCode();
        if ((o = showcaseOption("controls", "ui_scale")) != null) optUiScale = (float) o.getDouble();
        if ((o = showcaseOption("controls", "fade_ticks")) != null) optFadeTicks = o.getInt();
        if ((o = showcaseOption("controls", "highlight_color")) != null) optHighlight = o.getColor();

        if ((o = showcaseOption("scrolling", "item_spacing")) != null) optItemSpacing = (float) o.getDouble();
        if ((o = showcaseOption("scrolling", "item_radius")) != null) optItemRadius = (float) o.getDouble();
        if ((o = showcaseOption("scrolling", "shadow_depth")) != null) optShadowDepth = (float) o.getDouble();
        if ((o = showcaseOption("scrolling", "sheen")) != null) optSheen = (float) o.getDouble();
        if ((o = showcaseOption("scrolling", "animation_speed")) != null) optAnimSpeed = (float) o.getDouble();
        if ((o = showcaseOption("scrolling", "max_rows")) != null) optMaxRows = Math.max(2, o.getInt());
        if ((o = showcaseOption("scrolling", "sort_mode")) != null) optSort = o.getString();
        if ((o = showcaseOption("scrolling", "filter")) != null) optFilter = o.getString();
        if ((o = showcaseOption("scrolling", "row_tint")) != null) optRowTint = o.getColor();
        if ((o = showcaseOption("scrolling", "compact_rows")) != null) optCompactRows = o.getBoolean();
        if ((o = showcaseOption("scrolling", "show_descriptions")) != null) optShowDescriptions = o.getBoolean();
        if ((o = showcaseOption("scrolling", "remember_scroll")) != null) optRememberScroll = o.getBoolean();
        if ((o = showcaseOption("scrolling", "jump_first")) != null) optJumpFirst = o.getKeyCode();

        optRowMul = density * (optCompactRows ? 0.86f : 1f);
    }

    public boolean isEditingText() {
        return editingText != null || searchEditing || hexEditing != null;
    }

    public boolean isListeningKey() {
        return listeningKey != null;
    }

    /** Saves the active config if dirty and stops any pending edit. Safe to call more than once. */
    public void onClose() {
        finishHexEdit(true, false);
        editingText = null;
        listeningKey = null;
        draggingOption = null;
        draggingChannel = -2;
        choiceOpenOption = null;
        popoverView = null;
        searchEditing = false;
        config.saveIfDirty();
    }

    // =======================================================================
    // Frame layout + glass queueing
    // =======================================================================

    public void queueGlass(int width, int height, int mouseX, int mouseY, MenuCanvas canvas) {
        long now = System.nanoTime();
        dt = lastFrameNanos == 0L ? 0.016f : Math.min(0.1f, Math.max(0f, (now - lastFrameNanos) / 1_000_000_000f));
        lastFrameNanos = now;
        time += dt;
        resetSpin = approach(resetSpin, 0f, 4.5f);
        refreshShowcaseOptions();

        this.frameW = Math.max(1, width);
        this.frameH = Math.max(1, height);
        this.mx = mouseX;
        this.my = mouseY;
        float baseU = Math.max(0.35f, Math.min(frameW / 1280f, frameH / 720f) * U_SCALE);
        this.u = baseU * (0.82f + 0.18f * optUiScale);
        int baseAccent = showcase ? optAccentColor : config.accentColor();
        this.accent = optAurora ? auroraAccent(baseAccent, time) : baseAccent;

        // Remember popover coverage from the previous frame so base rows do not hover under it.
        this.mouseCoveredByPopover = popoverView != null && popoverView.rect.contains(mx, my);
        this.popoverView = null;
        this.popoverOpenThisFrame = false;
        tabViews.clear();
        sideViews.clear();
        optionViews.clear();
        optionViewMap.clear();
        resetRect = null;
        searchRect = null;
        searchClearRect = null;

        GlassRenderer.begin(Math.round(this.frameW), Math.round(this.frameH));
        GlassRenderer.setStyle(optGlass, optSaturation, optBlurPasses, optBorderGlow / 75f,
                optPanelShadows ? optShadowDepth / 0.4f : 0f, optSheen / 0.55f);

        // ---- Panel geometry ----
        float u = this.u;
        this.panelW = (int) (frameW * PANEL_FRACTION);
        this.panelH = (int) (frameH * PANEL_FRACTION);
        this.panelX = (frameW - panelW) * 0.5f;
        this.panelY = (frameH - panelH) * 0.5f;

        // Main glass sheet.
        float panelTintA = clamp(0.06f + 0.68f * optGlassStrength, 0.03f, 0.86f);
        GlassRenderer.add(panelX, panelY, panelW, panelH, PANEL_RADIUS * u * optCorner, 0x15171D, panelTintA)
                .refraction(1.0f, 0.25f, 12f * u)
                .rim(0.85f)
                .shadow(0.15f, 16f * u, 6f * u)
                .sheen(0.50f)
                .edge(0x000000, 0.80f)
                .edgeWidth(0.9f * u)
                .tone(1.0f);

        // ---- Geometry used by the header and sidebar ----
        float margin = SIDEBAR_MARGIN * u;
        sideX = panelX + margin;
        sideY = panelY + margin;
        sideH = panelH - margin * 2f;
        float sideMin = Math.min(128f * u, panelW * 0.32f);
        sideW = clamp(panelW * 0.208f, sideMin, 208f * u);
        contentX = sideX + sideW + margin;
        contentY = sideY;
        contentW = (panelX + panelW - margin) - contentX;

        // ---- Sidebar glass shell ----
        float sideTintA = clamp(0.05f + 0.62f * optGlassStrength, 0.03f, 0.82f);
        GlassRenderer.add(sideX, sideY, sideW, sideH, SIDEBAR_RADIUS * u * optCorner, 0x17191F, sideTintA)
                .refraction(0.9f, 0.22f, 9f * u)
                .rim(0.75f)
                .shadow(0.12f, 6f * u, 2f * u)
                .sheen(0.45f)
                .edge(0x000000, 0.55f)
                .edgeWidth(0.85f * u)
                .tone(1.0f);

        // ---- Top-right chrome geometry ----
        searchW = SEARCH_W * u;
        searchH = SEARCH_H * u;
        searchX = panelX + panelW - margin - searchW;
        searchY = panelY + margin;
        float resetTextSize = clamp(searchH * 0.5f, 10f * u, 17f * u);
        float resetIconSize = resetTextSize * 1.25f;
        resetW = Math.max(searchH, (float) Math.ceil(resetIconSize + 4f * u + GlassText.width("Reset", GlassText.MEDIUM, resetTextSize) + 20f * u));
        resetH = searchH;
        resetX = searchX - RESET_GAP * u - resetW;
        resetY = searchY;
        resetRect = new Rect(resetX, resetY, resetW, resetH);
        searchRect = new Rect(searchX, searchY, searchW, searchH);

        drawSidebar();
        drawHeaderAndChrome(resetTextSize);
        boolean showTabs = drawTabs();
        if (showTabs) {
            scrollTop = tabsY + TAB_BAR_H * u + TAB_SCROLL_GAP * u;
        } else {
            scrollTop = tabsY;
        }
        scrollBottom = panelY + panelH - 6f * u;
        if (showcase && optMaxRows > 0) {
            scrollBottom = Math.min(scrollBottom, scrollTop + optMaxRows * 46f * u);
        }
        scrollX = contentX;
        scrollW = contentW - (SCROLLBAR_W + SCROLLBAR_GUTTER) * u;
        drawContentAndPopover();
    }

    /** No-op: text is rendered inside the glass pass. Kept for version adapters. */
    public void drawText(MenuCanvas canvas) {
    }

    // =======================================================================
    // Sidebar
    // =======================================================================

    private void drawSidebar() {
        float u = this.u;
        float pad = SIDEBAR_PADDING * u;
        sideListX = sideX + pad;
        sideListW = sideW - pad * 2f;
        sideListTop = sideY + SIDEBAR_CONTENT_TOP * u + MODS_HEADER_HEIGHT * u + MODS_HEADER_GAP * u;
        sideListBottom = sideY + sideH - 26f * u;

        // "MODS" section header inside the 6u-high header band at y = sideY + 18u.
        String header = "MODS";
        float headerSize = 11f * u;
        float headerCenterY = sideY + SIDEBAR_CONTENT_TOP * u + MODS_HEADER_HEIGHT * u * 0.5f;
        text(header, sideListX, GlassText.topForCapCenter(headerCenterY, GlassText.MEDIUM, headerSize) - 0.5f * u,
                headerSize, GlassText.MEDIUM, SECONDARY);

        // Rows
        float rowH = SIDEBAR_ROW_H * u;
        float rowGap = SIDEBAR_ROW_GAP * u;
        float viewH = Math.max(1f, sideListBottom - sideListTop);
        int n = configs.size();
        float total = n <= 0 ? 0f : n * rowH + (n - 1) * rowGap;
        sideMaxScroll = Math.max(0f, total - viewH);
        sideScrollTarget = clamp(sideScrollTarget, 0f, sideMaxScroll);
        sideScroll = approach(sideScroll, sideScrollTarget, SCROLL_RATE);
        sideScroll = clamp(sideScroll, 0f, sideMaxScroll);

        GlassRenderer.pushClip(sideListX, sideListTop, sideListX + sideListW, sideListBottom);
        // Smooth sliding active highlight pill behind sidebar rows.
        int activeIdx = -1;
        for (int i = 0; i < n; i++) {
            if (configs.get(i).modId().equals(config.modId())) {
                activeIdx = i;
                break;
            }
        }
        if (activeIdx >= 0) {
            float targetY = sideListTop + activeIdx * (rowH + rowGap) - sideScroll;
            if (!sideSpringInit) {
                sidePillY.reset(targetY);
                sideSpringInit = true;
            } else {
                sidePillY.step(targetY, 320f, 30f, dt);
            }
            float py = sidePillY.value;
            if (py + rowH >= sideListTop - 1f && py <= sideListBottom + 1f) {
                GlassRenderer.add(sideListX, py, sideListW, rowH, 6f * u * optCorner, WHITE, 0.14f)
                        .refraction(0.8f, 0.16f, 6f * u)
                        .rim(0.55f)
                        .shadow(0.14f, 4f * u, 1.5f * u)
                        .sheen(0.42f)
                        .edge(WHITE, 0.18f)
                        .edgeWidth(0.75f * u)
                        .accent(optHighlight, 0.36f)
                        .tone(0.6f);
            }
        }
        for (int i = 0; i < n; i++) {
            SuneConfig entry = configs.get(i);
            float ry = sideListTop + i * (rowH + rowGap) - sideScroll;
            if (ry + rowH < sideListTop - 1f || ry > sideListBottom + 1f) continue;
            boolean active = entry.modId().equals(config.modId());
            Rect row = new Rect(sideListX, ry, sideListW, rowH);
            boolean hovered = row.contains(mx, my) && my >= sideListTop && my <= sideListBottom && !mouseCoveredByPopover;
            float hv = hover("side:" + entry.modId(), hovered);
            if (!active && hv > 0.01f) {
                flat(row.x, row.y, row.w, row.h, 6f * u * optCorner, WHITE, 0.09f * hv, WHITE, 0.08f * hv, 0.25f);
            }

            // Liquid-glass mod emblem with a crisp vector sparkle mark for SuneLib.
            float chip = 15f * u;
            float chipX = row.x + 5f * u;
            float chipY = ry + (rowH - chip) * 0.5f;
            int eAccent = entry.accentColor();
            GlassRenderer.add(chipX, chipY, chip, chip, 4.8f * u * optCorner, eAccent, 0.50f + 0.16f * (active ? 1f : hv))
                    .refraction(1.15f, 0.22f, 5.5f * u)
                    .rim(0.95f)
                    .shadow(0.28f, 3.5f * u, 1.5f * u)
                    .sheen(0.90f)
                    .edge(0x000000, 0.46f)
                    .edgeWidth(0.8f * u)
                    .accent(eAccent, active ? 0.42f : 0.14f * hv)
                    .tone(0.78f);
            float ecx = chipX + chip * 0.5f;
            float ecy = chipY + chip * 0.5f;
            if (SuneLib.MOD_ID.equals(entry.modId())) {
                addStar(ecx, ecy, chip * 0.42f, chip * 0.14f, 0x38FFFFFF);
                addStar(ecx, ecy, chip * 0.33f, chip * 0.108f, 0xF8FFFFFF);
                addArc(ecx, ecy, chip * 0.055f, 0f, 0f, (float) (Math.PI * 2.0), 0xCCFFFFFF, 10);
            } else {
                String icon = entry.icon();
                if (icon.isEmpty()) icon = entry.displayName().substring(0, 1).toUpperCase(Locale.ROOT);
                else if (icon.length() > 1) icon = icon.substring(0, 1).toUpperCase(Locale.ROOT);
                float iconSize = 8.4f * u;
                float iw = GlassText.width(icon, GlassText.BOLD, iconSize);
                text(icon, chipX + (chip - iw) * 0.5f,
                        GlassText.topForCapCenter(ecy, GlassText.BOLD, iconSize),
                        iconSize, GlassText.BOLD, LABEL);
            }

            // Label
            float labelX = row.x + 25.5f * u;
            float labelMax = Math.max(8f, row.w - 25.5f * u - 5f * u);
            int weight = active ? GlassText.MEDIUM : GlassText.REGULAR;
            String label = GlassText.fit(entry.displayName(), weight, 11f * u, labelMax);
            text(label, labelX, GlassText.topForCapCenter(ry + rowH * 0.5f, weight, 11f * u),
                    11f * u, weight, active ? LABEL : lerpColor(0xB8FFFFFF, LABEL, hv));

            sideViews.add(new SideView(i, row));
        }
        GlassRenderer.popClip();

        // Scrollbar
        if (sideMaxScroll > 0.5f) {
            float barX = sideX + sideW - 11f * u;
            float trackH = Math.max(1f, viewH);
            float thumbH = Math.max(16f * u, trackH * trackH / total);
            float thumbY = sideListTop + (trackH - thumbH) * (sideScroll / sideMaxScroll);
            flat(barX, sideListTop, SCROLLBAR_W * u, trackH, SCROLLBAR_W * u * 0.5f, WHITE, 0.05f, WHITE, 0f, 0f);
            flat(barX, thumbY, SCROLLBAR_W * u, thumbH, SCROLLBAR_W * u * 0.5f, WHITE, 0.30f, WHITE, 0.08f, 0.15f);
        }

        // Footer status line
        long nowMs = System.currentTimeMillis();
        String footer;
        int footerColor;
        if (!status.isEmpty() && nowMs < statusUntilMs) {
            footer = status;
            footerColor = SECONDARY;
        } else {
            int changed = config.changedCount();
            if (changed > 0) {
                footer = changed + (changed == 1 ? " value changed" : " values changed");
                footerColor = withAlpha(accent, 0.85f);
            } else {
                String pref = optCommandPrefix == null ? "" : optCommandPrefix.trim();
                footer = showcase && !pref.isEmpty()
                        ? "SuneLib 1.0.0 · " + pref + (pref.endsWith(" ") ? "help" : " help")
                        : "SuneLib 1.0.0";
                footerColor = TERTIARY;
            }
        }
        footer = GlassText.fit(footer, GlassText.REGULAR, 10f * u, sideListW);
        text(footer, sideListX, GlassText.topForCapCenter(sideY + sideH - 16f * u, GlassText.REGULAR, 10f * u),
                10f * u, GlassText.REGULAR, footerColor);
    }

    // =======================================================================
    // Header + top-right chrome (Reset, Search)
    // =======================================================================

    private void drawHeaderAndChrome(float resetTextSize) {
        float u = this.u;
        float controlsLeft = resetX;

        // ---- Title + author ----
        String title = config.displayName();
        float titleSize = TITLE_SIZE * u;
        String titleMax = null;
        float titleMaxW = Math.max(20f * u, controlsLeft - 4f * u - contentX);
        String shownTitle = GlassText.fit(title, GlassText.BOLD, titleSize, titleMaxW);
        text(shownTitle, contentX, contentY, titleSize, GlassText.BOLD, LABEL);

        float titleW = GlassText.width(shownTitle, GlassText.BOLD, titleSize);
        float titleBaseline = contentY + GlassText.ascent(GlassText.BOLD, titleSize);
        String author = "By KitsuneeO";
        float authorSize = AUTHOR_SIZE * u;
        float authorX = contentX + titleW + TITLE_AUTHOR_GAP * u;
        float authorW = GlassText.width(author, GlassText.REGULAR, authorSize);
        if (authorX + authorW <= controlsLeft - 4f * u) {
            text(author, authorX, GlassText.topForBaseline(titleBaseline, GlassText.REGULAR, authorSize),
                    authorSize, GlassText.REGULAR, TERTIARY);
        }
        String badgeText = optDisplayName == null ? "" : optDisplayName.trim();
        if (showcase && !badgeText.isEmpty()) {
            float badgeSize = 9.5f * u;
            float badgeW = GlassText.width(badgeText, GlassText.MEDIUM, badgeSize) + 14f * u;
            float badgeH = 14f * u;
            float badgeX = authorX + authorW + 8f * u;
            if (badgeX + badgeW <= controlsLeft - 4f * u) {
                float badgeY = contentY + (titleSize - badgeH) * 0.5f + 1.5f * u;
                GlassRenderer.add(badgeX, badgeY, badgeW, badgeH, badgeH * 0.5f * optCorner, accent, 0.30f)
                        .refraction(0.8f, 0.14f, 4f * u)
                        .rim(0.85f)
                        .shadow(0.16f, 3f * u, 1.2f * u)
                        .sheen(0.70f)
                        .edge(0x000000, 0.30f)
                        .edgeWidth(0.75f * u)
                        .accent(accent, 0.26f)
                        .tone(0.75f);
                text(GlassText.fit(badgeText, GlassText.MEDIUM, badgeSize, badgeW - 10f * u),
                        badgeX + 7f * u, GlassText.topForCapCenter(badgeY + badgeH * 0.5f, GlassText.MEDIUM, badgeSize),
                        badgeSize, GlassText.MEDIUM, LABEL);
            }
        }

        // ---- Subtitle (wrapped, max 3 lines, shifts below the chrome when line 0 would collide) ----
        float subtitleSize = SUBTITLE_SIZE * u;
        List<String> subLines = wrap(config.description(), GlassText.REGULAR, subtitleSize, contentW, 3);
        float subtitleTopBase = contentY + titleSize + TITLE_SUBTITLE_GAP * u;
        float controlsBottom = searchY + searchH + 4f * u;
        float shift = 0f;
        if (!subLines.isEmpty()) {
            float line0W = Math.min(GlassText.width(subLines.get(0), GlassText.REGULAR, subtitleSize), contentW);
            if (contentX + line0W > controlsLeft) {
                shift = Math.max(0f, controlsBottom - subtitleTopBase);
            }
        }
        float subtitleRowH = subLines.isEmpty() ? 0f
                : subtitleSize + (subLines.size() - 1) * (SUBTITLE_LINE_ADV * u) + TITLE_SUBTITLE_GAP * u + shift;
        float titleRowHeight = titleSize + 6f * u + subtitleRowH;
        tabsY = contentY + titleRowHeight + TITLE_TABS_GAP * u;

        float subTop = subtitleTopBase + shift;
        for (int i = 0; i < subLines.size(); i++) {
            text(subLines.get(i), contentX, subTop + i * (SUBTITLE_LINE_ADV * u), subtitleSize, GlassText.REGULAR, SECONDARY);
        }

        // ---- Reset pill (bevelled liquid-glass button with refresh glyph) ----
        boolean resetHovered = resetRect.contains(mx, my) && !mouseCoveredByPopover;
        boolean resetPressed = "reset".equals(pressedId) && resetHovered;
        float resetHover = hover("reset", resetHovered);
        float resetPress = press("reset", resetPressed);
        glassButton(resetX, resetY, resetW, resetH,
                lerpRgb(0xE9EEF8, accent, 0.10f + 0.12f * resetHover), 0.12f + 0.05f * resetHover,
                resetHover, resetPress, false, accent, 0.04f, resetSpin * 0.55f);
        float resetScale = 1f + 0.045f * resetPress;
        float rIconSize = resetTextSize * 1.25f * resetScale;
        float rLabelSize = resetTextSize * resetScale;
        float rLabelW = GlassText.width("Reset", GlassText.MEDIUM, rLabelSize);
        float rContentW = rIconSize + 4f * u + rLabelW;
        float rStartX = resetX + (resetW - rContentW) * 0.5f;
        int rTextColor = lerpColor(0xFFE3EAF6, LABEL, Math.max(resetHover, resetPress));
        float rCenterY = resetY + resetH * 0.5f;
        addRefreshIcon(rStartX + rIconSize * 0.5f, rCenterY, rIconSize, resetSpin * (float) (Math.PI * 2.0), rTextColor);
        text("Reset", rStartX + rIconSize + 4f * u,
                GlassText.topForCapCenter(rCenterY, GlassText.MEDIUM, rLabelSize),
                rLabelSize, GlassText.MEDIUM, rTextColor);

        // ---- Search pill (liquid glass capsule) ----
        boolean searchHovered = searchRect.contains(mx, my) && !mouseCoveredByPopover;
        float searchHover = hover("search", searchHovered);
        glassButton(searchX, searchY, searchW, searchH, WHITE, searchEditing ? 0.13f : 0.10f,
                searchHover, 0f, searchEditing, accent, 0.03f, searchEditing ? 0.35f : 0f);
        // magnifier icon
        float iconCx = searchX + searchH * 0.5f;
        float iconCy = searchY + searchH * 0.5f;
        float iconSize = searchH * 0.55f;
        int iconColor = 0xE6FFFFFF;
        float ringCx = iconCx - iconSize * 0.08f;
        float ringCy = iconCy - iconSize * 0.08f;
        float ringR = iconSize * 0.30f;
        float ringTh = iconSize * 0.13f;
        addArc(ringCx, ringCy, ringR, ringR - ringTh, 0f, (float) (Math.PI * 2.0), iconColor, 20);
        float hx0 = ringCx + (float) Math.cos(Math.PI * 0.25) * (ringR - ringTh * 0.3f);
        float hy0 = ringCy + (float) Math.sin(Math.PI * 0.25) * (ringR - ringTh * 0.3f);
        float hx1 = iconCx + iconSize * 0.36f;
        float hy1 = iconCy + iconSize * 0.36f;
        addLine(hx0, hy0, hx1, hy1, iconSize * 0.14f, iconColor);

        // search text
        float searchTextSize = clamp(searchH * 0.5f, 10f * u, 15f * u);
        float textX = searchX + searchH;
        boolean hasQuery = !searchQuery.isEmpty();
        float reserveRight = hasQuery ? 15f * u : 5f * u;
        float avail = Math.max(6f, searchW - searchH - reserveRight);
        float searchCenterY = searchY + searchH * 0.5f;
        if (searchEditing) {
            int start = 0;
            while (start < searchQuery.length()
                    && GlassText.width(searchQuery.substring(start), GlassText.REGULAR, searchTextSize) > avail - 2f) {
                start++;
            }
            String shown = searchQuery.substring(start);
            text(shown, textX, GlassText.topForCapCenter(searchCenterY, GlassText.REGULAR, searchTextSize) - 0.5f * u,
                    searchTextSize, GlassText.REGULAR, LABEL);
            if ((time * 1.6f) % 1f < 0.6f) {
                float caretX = textX + Math.min(avail - 1.5f * u, GlassText.width(shown, GlassText.REGULAR, searchTextSize));
                flat(caretX, searchCenterY - 5.5f * u, Math.max(1f * u, 1.1f * u), 11f * u, 0.5f * u, WHITE, 0.9f, WHITE, 0f, 0.3f);
            }
        } else if (hasQuery) {
            String shown = GlassText.fit(searchQuery, GlassText.REGULAR, searchTextSize, avail);
            text(shown, textX, GlassText.topForCapCenter(searchCenterY, GlassText.REGULAR, searchTextSize) - 0.5f * u,
                    searchTextSize, GlassText.REGULAR, LABEL);
        } else {
            text("Search", textX, GlassText.topForCapCenter(searchCenterY, GlassText.REGULAR, searchTextSize) - 0.5f * u,
                    searchTextSize, GlassText.REGULAR, SECONDARY);
        }
        if (hasQuery) {
            searchClearRect = new Rect(searchX + searchW - 16f * u, searchY, 14f * u, searchH);
            float chv = hover("searchClear", searchClearRect.contains(mx, my));
            float clearSize = 11f * u;
            String cross = "\u00D7";
            float cw = GlassText.width(cross, GlassText.MEDIUM, clearSize);
            text(cross, searchClearRect.x + (searchClearRect.w - cw) * 0.5f,
                    GlassText.topForCapCenter(searchCenterY, GlassText.MEDIUM, clearSize) - 0.3f * u,
                    clearSize, GlassText.MEDIUM, lerpColor(SECONDARY, LABEL, chv));
        }
    }

    // =======================================================================
    // Tabs
    // =======================================================================

    private boolean drawTabs() {
        float u = this.u;
        List<SunePage> pages = config.pages();
        boolean show = pages.size() > 1 && !searching;
        if (!show) return false;

        float textSize = TAB_TEXT_SIZE * u;
        int n = pages.size();
        float[] textWs = new float[n];
        float totalSeg = 0f;
        for (int i = 0; i < n; i++) {
            textWs[i] = GlassText.width(pages.get(i).title(), GlassText.MEDIUM, textSize);
            totalSeg += textWs[i] + 2f * TAB_PAD_X * u;
        }
        float padX = TAB_PAD_X * u;
        float outerPad = TAB_OUTER_PAD * u;
        float barW = totalSeg + 2f * outerPad;
        if (barW > contentW) {
            float overflow = barW - contentW;
            float shrink = Math.min(padX - 3f * u, overflow / (2f * n));
            padX = Math.max(3f * u, padX - shrink);
            totalSeg = 0f;
            for (int i = 0; i < n; i++) totalSeg += textWs[i] + 2f * padX;
            barW = Math.min(contentW, totalSeg + 2f * outerPad);
            outerPad = Math.max(2f * u, (barW - totalSeg) * 0.5f);
        }

        // Tab bar glass track (liquid-glass capsule).
        GlassRenderer.add(contentX, tabsY, barW, TAB_BAR_H * u, TAB_BAR_H * 0.5f * u * optCorner, WHITE, 0.075f)
                .refraction(1.0f, 0.20f, 8f * u)
                .rim(0.90f)
                .shadow(0.22f, 6f * u, 2.2f * u)
                .sheen(0.70f)
                .edge(0x000000, 0.46f)
                .edgeWidth(0.85f * u)
                .tone(0.80f);

        if (pageIndex >= n) pageIndex = 0;
        float segX = contentX + outerPad;
        float inset = TAB_INSET * u;
        float centerY = tabsY + TAB_BAR_H * 0.5f * u;
        float[] segXs = new float[n];
        float[] segWs = new float[n];
        int visibleCount = 0;
        for (int i = 0; i < n; i++) {
            float sw = textWs[i] + 2f * padX;
            if (segX + sw > contentX + barW - outerPad + 0.5f) break;
            segXs[i] = segX;
            segWs[i] = sw;
            visibleCount++;
            segX += sw;
        }
        int clampedIdx = Math.max(0, Math.min(pageIndex, Math.max(0, visibleCount - 1)));
        if (visibleCount > 0) {
            float targetL = segXs[clampedIdx] + inset;
            float targetR = segXs[clampedIdx] + segWs[clampedIdx] - inset;
            if (!tabSpringInit || !config.modId().equals(lastTabModId)) {
                tabLeft.reset(targetL);
                tabRight.reset(targetR);
                tabLastTargetL = targetL;
                tabSpringInit = true;
                lastTabIndex = clampedIdx;
                lastTabModId = config.modId();
            } else {
                boolean movingRight = targetL > tabLastTargetL + 0.1f;
                boolean movingLeft = targetL < tabLastTargetL - 0.1f;
                if (movingRight || movingLeft) {
                    tabLastTargetL = targetL;
                    tabGlow = 1f;
                }
                // Leading edge shoots ahead, trailing edge glides behind (liquid stretching pill!).
                boolean goRight = targetL > tabLeft.value;
                float lStiff = goRight ? 165f : 390f;
                float lDamp = goRight ? 19f : 26f;
                float rStiff = goRight ? 390f : 165f;
                float rDamp = goRight ? 26f : 19f;
                tabLeft.step(targetL, lStiff, lDamp, dt);
                tabRight.step(targetR, rStiff, rDamp, dt);
            }
            float travel = Math.abs(targetL - tabLeft.value) + Math.abs(targetR - tabRight.value);
            float movingAmt = clamp(travel / (18f * u), 0f, 1f);
            tabGlow = approach(tabGlow, movingAmt * 0.9f, movingAmt > tabGlow ? 28f : 10f);

            float pillL = Math.max(contentX + inset * 0.6f, Math.min(tabLeft.value, tabRight.value - 8f * u));
            float pillR = Math.min(contentX + barW - inset * 0.6f, Math.max(tabRight.value, pillL + 8f * u));
            float pillHBase = TAB_BAR_H * u - 2f * inset;
            float pillH = pillHBase * (1f + 0.10f * tabGlow);
            float pillY = centerY - pillH * 0.5f;
            GlassRenderer.add(pillL, pillY, pillR - pillL, pillH, pillH * 0.5f * optCorner,
                            WHITE, 0.17f + 0.05f * tabGlow)
                    .refraction(1.15f + 0.55f * tabGlow, 0.24f + 0.18f * tabGlow, (6.5f + 3f * tabGlow) * u)
                    .rim(0.97f + 0.03f * tabGlow)
                    .shadow(0.28f + 0.10f * tabGlow, (4.5f + 2f * tabGlow) * u, 1.7f * u)
                    .sheen(0.92f)
                    .edge(0x000000, 0.38f)
                    .edgeWidth(0.8f * u)
                    .accent(accent, 0.18f + 0.30f * tabGlow)
                    .tone(0.76f);
        }

        for (int i = 0; i < visibleCount; i++) {
            SunePage page = pages.get(i);
            float sx = segXs[i];
            float sw = segWs[i];
            Rect hit = new Rect(sx, tabsY, sw, TAB_BAR_H * u);
            boolean selected = i == clampedIdx;
            float hv = hover("tab:" + config.modId() + ":" + page.id(), hit.contains(mx, my) && !mouseCoveredByPopover);
            if (!selected && hv > 0.01f) {
                float hh = TAB_BAR_H * u - 2f * inset;
                GlassRenderer.add(sx + inset, tabsY + inset, Math.max(2f * u, sw - 2f * inset), hh, hh * 0.5f * optCorner,
                                WHITE, 0.07f * hv)
                        .refraction(1.0f, 0.18f, 5f * u)
                        .rim(0.85f * hv)
                        .shadow(0f, 0f, 0f)
                        .sheen(0.55f * hv)
                        .edge(0x000000, 0.28f * hv)
                        .edgeWidth(0.75f * u)
                        .accent(accent, 0.08f * hv)
                        .tone(0.75f);
            }
            String shown = GlassText.fit(page.title(), GlassText.MEDIUM, textSize, Math.max(4f, sw - 2f * inset - 6f * u));
            float tw = GlassText.width(shown, GlassText.MEDIUM, textSize);
            int tabColor = selected ? opaque(lerpRgb(accent, 0xFFFFFF, 0.22f)) : lerpColor(0xCCFFFFFF, LABEL, hv);
            text(shown, sx + (sw - tw) * 0.5f, GlassText.topForCapCenter(centerY, GlassText.MEDIUM, textSize),
                    textSize, GlassText.MEDIUM, tabColor);
            tabViews.add(new TabView(i, hit));
        }
        return true;
    }

    // =======================================================================
    // Scrollable content, groups, rows
    // =======================================================================

    private void drawContentAndPopover() {
        float u = this.u;
        float rowW = scrollW;
        float descWidth = rowW < 260f * u ? rowW - 16f * u : rowW * 0.55f - 8f * u;

        // Build groups + row metrics (with optional showcase filter + sort).
        List<GroupPlan> groups = new ArrayList<>();
        if (searching) {
            for (SunePage page : config.pages()) {
                boolean pageHit = page.title().toLowerCase(Locale.ROOT).contains(searchLower);
                List<SuneOption> matches = new ArrayList<>();
                for (SuneOption option : page.options()) {
                    if (pageHit || matchesQuery(option)) matches.add(option);
                }
                matches = arrangeOptions(matches);
                if (!matches.isEmpty()) {
                    List<RowMetrics> rows = new ArrayList<>();
                    for (SuneOption option : matches) rows.add(planRow(option, descWidth));
                    groups.add(new GroupPlan(page.title(), rows));
                }
            }
        } else {
            SunePage page = currentPage();
            if (page != null) {
                List<SuneOption> arranged = arrangeOptions(page.options());
                if (!arranged.isEmpty()) {
                    List<RowMetrics> rows = new ArrayList<>();
                    for (SuneOption option : arranged) rows.add(planRow(option, descWidth));
                    groups.add(new GroupPlan(page.title(), rows));
                }
            }
        }

        float totalH = 0f;
        for (int gi = 0; gi < groups.size(); gi++) {
            GroupPlan g = groups.get(gi);
            if (gi > 0) totalH += GROUP_GAP * u;
            totalH += GROUP_HEADER_H * u;
            for (RowMetrics rm : g.rows) totalH += rm.rowH;
        }

        float viewH = Math.max(1f, scrollBottom - scrollTop);
        contentMaxScroll = Math.max(0f, totalH - viewH);
        contentScrollTarget = clamp(contentScrollTarget, 0f, contentMaxScroll);
        contentScroll = approach(contentScroll, contentScrollTarget, SCROLL_RATE);
        contentScroll = clamp(contentScroll, 0f, contentMaxScroll);
        if (contentMaxScroll <= 0.01f) {
            contentScroll = 0f;
            contentScrollTarget = 0f;
        }

        if (groups.isEmpty()) {
            String empty = searching ? "No options match \"" + searchQuery.trim() + "\"" : "No options";
            float size = 11f * u;
            String shown = GlassText.fit(empty, GlassText.REGULAR, size, rowW);
            float tw = GlassText.width(shown, GlassText.REGULAR, size);
            text(shown, contentX + (contentW - tw) * 0.5f,
                    GlassText.topForCapCenter(scrollTop + 34f * u, GlassText.REGULAR, size),
                    size, GlassText.REGULAR, SECONDARY);
            return;
        }

        // Subtle page transition slide when switching tabs/configs.
        pageTrans = approach(pageTrans, 1f, clamp(200f / Math.max(2f, optFadeTicks + 3f), 4f, 36f));
        if (Math.abs(1f - pageTrans) < 0.003f) pageTrans = 1f;
        float pageOffsetX = (1f - pageTrans) * 14f * u * pageSlideDir;

        // Clip the scrolling region to the content pane.
        GlassRenderer.pushClip(contentX, scrollTop, contentX + contentW, scrollBottom);
        float y = scrollTop - contentScroll + (1f - pageTrans) * 4f * u;
        float origContentX = contentX;
        contentX = origContentX + pageOffsetX;
        for (int gi = 0; gi < groups.size(); gi++) {
            GroupPlan g = groups.get(gi);
            if (gi > 0) y += GROUP_GAP * u;
            float headerTop = y;
            float headerH = GROUP_HEADER_H * u;
            y += headerH;
            if (headerTop + headerH >= scrollTop - 2f && headerTop <= scrollBottom + 2f) {
                float size = GROUP_TEXT_SIZE * u;
                float cap = GlassText.capHeight(GlassText.BOLD, size);
                float baseline = headerTop + (headerH - 3f * u) * 0.5f + cap * 0.5f;
                String title = GlassText.fit(g.title, GlassText.BOLD, size, rowW);
                text(title, contentX, GlassText.topForBaseline(baseline, GlassText.BOLD, size), size, GlassText.BOLD, LABEL);
            }

            float cardH = 0f;
            for (RowMetrics rm : g.rows) cardH += rm.rowH;
            boolean cardVisible = y + cardH >= scrollTop - 2f && y <= scrollBottom + 2f;
            if (cardVisible && cardH > 0.5f) {
                float cardRadius = Math.max(0f, optItemRadius * 0.6f) * u * optCorner;
                int cardRgb = showcase ? optRowTint : WHITE;
                float cardAlpha = showcase ? 0.30f : 0.06f;
                flat(contentX, y, rowW, cardH, cardRadius, cardRgb, cardAlpha, WHITE, 0.14f, 0.20f);
            }

            float rowY = y;
            for (int ri = 0; ri < g.rows.size(); ri++) {
                RowMetrics rm = g.rows.get(ri);
                float rowBottom = rowY + rm.rowH;
                boolean visible = rowBottom >= scrollTop - 2f && rowY <= scrollBottom + 2f;
                if (visible) {
                    drawRow(rm, rowY, rowW, descWidth);
                    if (ri < g.rows.size() - 1) {
                        float sepH = 0.75f * u;
                        flat(contentX + ROW_PAD_X * u, rowBottom - sepH * 0.5f, rowW - 2f * ROW_PAD_X * u, sepH, 0f,
                                SEPARATOR_RGB, SEPARATOR_ALPHA, WHITE, 0f, 0f);
                    }
                }
                rowY = rowBottom;
            }
            y += cardH;
        }
        contentX = origContentX;
        GlassRenderer.popClip();

        // Thin scrollbar in the right gutter.
        if (contentMaxScroll > 0.5f) {
            float barX = contentX + contentW - SCROLLBAR_W * u;
            float total = Math.max(totalH, 1f);
            float thumbH = Math.max(16f * u, viewH * viewH / total);
            float thumbY = scrollTop + (viewH - thumbH) * (contentScroll / contentMaxScroll);
            flat(barX, scrollTop, SCROLLBAR_W * u, viewH, SCROLLBAR_W * u * 0.5f, WHITE, 0.05f, WHITE, 0f, 0f);
            flat(barX, thumbY, SCROLLBAR_W * u, thumbH, SCROLLBAR_W * u * 0.5f, WHITE, 0.30f, WHITE, 0.10f, 0.15f);
        }

        // Dropdown popover for an open choice control (drawn in the overlay layer).
        if (choiceOpenOption != null) {
            OptionView anchor = optionViewMap.get(choiceOpenOption);
            if (anchor != null && anchor.choicePill != null) {
                drawChoicePopover(anchor);
            } else {
                choiceOpenOption = null;
                popScroll = 0f;
                popScrollTarget = 0f;
            }
        }
    }

    private List<SuneOption> arrangeOptions(List<SuneOption> source) {
        String filterLower = showcase ? optFilter.trim().toLowerCase(Locale.ROOT) : "";
        List<SuneOption> list = new ArrayList<>();
        for (SuneOption option : source) {
            if (!filterLower.isEmpty() && !(showcase && "filter".equals(option.id()))) {
                String hay = (option.id() + " " + option.label() + " " + option.description()).toLowerCase(Locale.ROOT);
                if (!hay.contains(filterLower)) continue;
            }
            list.add(option);
        }
        if (showcase && list.size() > 1) {
            if ("Alphabetical".equals(optSort)) {
                list.sort(Comparator.comparing(o -> o.label().toLowerCase(Locale.ROOT)));
            } else if ("By type".equals(optSort)) {
                list.sort(Comparator.comparingInt((SuneOption o) -> o.type().ordinal())
                        .thenComparing(o -> o.label().toLowerCase(Locale.ROOT)));
            }
        }
        return list;
    }

    private RowMetrics planRow(SuneOption option, float descWidth) {
        float u = this.u;
        RowMetrics rm = new RowMetrics();
        rm.option = option;
        rm.rowBase = ROW_BASE_H * optRowMul * u;
        rm.padV = showcase ? optItemSpacing * 0.5f * u : 0f;
        boolean showDesc = optShowDescriptions && !(showcase && optCompactRows);
        rm.descLines = showDesc ? wrap(option.description(), GlassText.REGULAR, DESC_SIZE * u, descWidth, 4) : List.of();
        rm.descH = rm.descLines.isEmpty() ? 0f : 1f * u + rm.descLines.size() * (DESC_LINE_ADV * u) + 4f * u;
        boolean colorOpen = option.type() == OptionType.COLOR && option == expandedColor;
        String expKey = config.modId() + "/" + option.id();
        float expandTarget = colorOpen ? 1f : 0f;
        float expand = colorExpandAnim.getOrDefault(expKey, colorOpen ? 1f : 0f);
        if (option.type() == OptionType.COLOR) {
            expand = approach(expand, expandTarget, 14f);
            if (Math.abs(expandTarget - expand) < 0.004f) expand = expandTarget;
            colorExpandAnim.put(expKey, expand);
        } else {
            expand = 0f;
        }
        rm.colorOpen = colorOpen;
        rm.colorExpand = expand;
        rm.colorExtra = expand > 0.005f ? (colorBandHeight(option) + 2f) * u * expand : 0f;
        rm.rowH = rm.rowBase + rm.padV + rm.colorExtra + rm.descH;
        return rm;
    }

    private static float colorBandHeight(SuneOption option) {
        return option.hasPalettePicker() ? COLOR_PALETTE_BAND_H : COLOR_BAND_H;
    }

    private void drawRow(RowMetrics rm, float rowY, float rowW, float descWidth) {
        float u = this.u;
        SuneOption option = rm.option;
        String key = config.modId() + "/" + option.id();

        float rowX = contentX;
        float rowH = rm.rowH;
        float padTop = rm.padV * 0.5f;
        float centerY = rowY + padTop + rm.rowBase * 0.5f;
        Rect rowRect = new Rect(rowX, rowY, rowW, rowH);
        boolean insideView = my >= scrollTop && my <= scrollBottom && mx >= contentX && mx <= contentX + contentW;
        boolean hovered = insideView && rowRect.contains(mx, my) && !mouseCoveredByPopover;
        float hv = hover("row:" + key, hovered);

        // Subtle row hover tint.
        if (hv > 0.01f) {
            flat(rowX + 1f * u, rowY + 0.5f * u, rowW - 2f * u, rowH - 1f * u, 5f * u * optCorner,
                    optHighlight, showcase ? 0.08f * hv : 0f, WHITE, showcase ? 0f : 0.02f * hv, 0.15f);
        }

        // Label band.
        float labelX = rowX + ROW_PAD_X * u;
        float controlStart = rowX + rowW * 0.55f;
        float controlRight = rowX + rowW - ROW_PAD_X * u;
        float labelSize = LABEL_SIZE * u;
        boolean changed = !option.isDefault();
        float labelReserve = changed ? 17.1f * u : 0f;
        float labelMaxW = Math.max(12f * u, controlStart - labelX - 6f * u - labelReserve);
        String label = GlassText.fit(option.label(), GlassText.REGULAR, labelSize, labelMaxW);
        float cap = GlassText.capHeight(GlassText.REGULAR, labelSize);
        float labelTop = GlassText.topForBaseline(centerY + cap * 0.5f, GlassText.REGULAR, labelSize);
        text(label, labelX, labelTop, labelSize, GlassText.REGULAR, LABEL);
        float labelW = GlassText.width(label, GlassText.REGULAR, labelSize);

        OptionView v = new OptionView();
        v.option = option;
        v.row = rowRect;
        v.colorExpanded = rm.colorOpen;

        // Per-option reset arrow.
        if (changed) {
            float arrowSize = labelSize * 1.1f;
            float ax = labelX + labelW + 5f * u;
            float ay = centerY - arrowSize * 0.5f;
            Rect arrowRect = new Rect(ax - 3f * u, ay - 3f * u, arrowSize + 6f * u, arrowSize + 6f * u);
            v.resetRect = arrowRect;
            boolean arrowHover = insideView && arrowRect.contains(mx, my) && !mouseCoveredByPopover;
            float av = hover("arrow:" + key, arrowHover);
            int arrowColor = lerpColor(TERTIARY, LABEL, av);
            String glyph = "\u21BB";
            float gw = GlassText.width(glyph, GlassText.MEDIUM, arrowSize);
            text(glyph, ax + (arrowSize - gw) * 0.5f,
                    GlassText.topForCapCenter(centerY, GlassText.MEDIUM, arrowSize) - arrowSize * 0.04f,
                    arrowSize, GlassText.MEDIUM, arrowColor);
        }

        // Description block (under the label band, or under the colour band when expanded).
        if (!rm.descLines.isEmpty()) {
            float linesTop = rowY + padTop + rm.rowBase + rm.colorExtra + 1f * u;
            float descSize = DESC_SIZE * u;
            for (int i = 0; i < rm.descLines.size(); i++) {
                float lineTop = linesTop + i * (DESC_LINE_ADV * u);
                float baseline = lineTop + 8f * u;
                text(rm.descLines.get(i), labelX, GlassText.topForBaseline(baseline, GlassText.REGULAR, descSize),
                        descSize, GlassText.REGULAR, SECONDARY);
            }
        }

        // Control
        switch (option.type()) {
            case BOOLEAN -> drawToggle(v, option, controlStart, controlRight, centerY, hv);
            case INTEGER, DOUBLE -> drawSlider(v, option, controlStart, controlRight, centerY, hv);
            case CHOICE -> drawChoicePill(v, option, controlRight, centerY, hv);
            case TEXT -> drawTextField(v, option, controlRight, centerY, hv);
            case KEYBIND -> drawKeybind(v, option, controlRight, centerY, hv);
            case COLOR -> drawColor(v, rm, option, controlRight, rowX, rowW, rowY, centerY, hv);
        }

        optionViews.add(v);
        optionViewMap.put(option, v);
    }

    // -----------------------------------------------------------------------
    // Controls
    // -----------------------------------------------------------------------

    private void drawToggle(OptionView v, SuneOption option, float controlStart, float controlRight, float centerY, float hv) {
        float u = this.u;
        boolean on = option.getBoolean();
        boolean pressed = pressedToggle == option;
        boolean dragging = pressed && toggleDragged;
        String animKey = config.modId() + "/" + option.id();
        ToggleAnim anim = toggleAnims.computeIfAbsent(animKey, k -> new ToggleAnim(on ? 1f : 0f));

        float knobTarget = dragging ? toggleDragT : (on ? 1f : 0f);
        float stiff = dragging ? 340f : 210f;
        float damp = dragging ? 34f : 17f;
        anim.pos.step(knobTarget, stiff, damp, dt);
        float pos01 = clamp(anim.pos.value, -0.06f, 1.06f);

        // Velocity stretch + press swell.
        float stretchTarget = clamp(Math.abs(anim.pos.velocity) * 0.055f, 0f, 0.36f);
        anim.stretch.step(stretchTarget, 150f, 9f, dt);
        float stretch = Math.max(0f, anim.stretch.value);
        anim.press = approach(anim.press, pressed ? 1f : 0f, pressed ? 28f : 14f);
        float movingLens = clamp(Math.abs(anim.pos.velocity) * 0.25f, 0f, 1f);
        float lens = Math.max(anim.press, movingLens * 0.7f);

        if (pos01 >= 0.92f) anim.trackOn = true;
        else if (pos01 <= 0.08f) anim.trackOn = false;
        anim.trackMix = approach(anim.trackMix, anim.trackOn ? 1f : 0f, 14f);

        float trackW = TOGGLE_W * u;
        float trackH = TOGGLE_H * u;
        float tx = controlRight - trackW;
        float ty = centerY - trackH * 0.5f;

        // Smooth gray <-> accent liquid-glass track.
        int trackRgb = lerpRgb(0x7E848E, accent, anim.trackMix);
        float trackAlpha = 0.28f + 0.05f * hv + 0.54f * anim.trackMix;
        GlassRenderer.add(tx, ty, trackW, trackH, trackH * 0.5f * optCorner, trackRgb, trackAlpha)
                .refraction(0.8f + 0.2f * anim.trackMix, 0.16f, 4.5f * u)
                .rim(0.55f + 0.38f * anim.trackMix)
                .shadow(0.16f + 0.10f * anim.trackMix, 3f * u, 1.2f * u)
                .sheen(0.42f + 0.20f * anim.trackMix)
                .edge(0x000000, 0.36f)
                .edgeWidth(0.8f * u)
                .accent(accent, 0.48f * anim.trackMix)
                .tone(0.75f);

        // Spring-animated glass knob with press swell & horizontal velocity stretch.
        float inset = TOGGLE_INSET * u;
        float restH = trackH - 2f * inset;
        float pressH = trackH + 3.2f * u;
        float knobH = restH + (pressH - restH) * anim.press;
        knobH *= (1f - 0.12f * clamp(stretch, 0f, 1f));
        float knobW = (restH * KNOB_RATIO) * (1f + 0.24f * anim.press + 0.45f * stretch);
        float travelMin = tx + inset + restH * KNOB_RATIO * 0.5f;
        float travelMax = tx + trackW - inset - restH * KNOB_RATIO * 0.5f;
        float kcx = travelMin + (travelMax - travelMin) * pos01;
        float kx = kcx - knobW * 0.5f;
        float ky = centerY - knobH * 0.5f;

        // Clearer refractive lens when pressed or flying across the track.
        float knobAlpha = 0.88f - 0.56f * lens;
        GlassRenderer.add(kx, ky, knobW, knobH, knobH * 0.5f * optCorner, 0xF5F8FF, knobAlpha)
                .refraction(1.1f + 0.9f * lens, 0.20f + 0.35f * lens, (4.5f + 2.5f * lens) * u)
                .rim(1.0f)
                .shadow(0.32f + 0.14f * anim.press, (3f + 2f * anim.press) * u, (1.4f + 0.8f * anim.press) * u)
                .sheen(0.92f)
                .edge(0x000000, 0.34f)
                .edgeWidth(0.8f * u)
                .accent(accent, (0.20f * anim.trackMix) + 0.18f * lens + 0.06f * hv)
                .tone(0.8f);

        v.toggleHit = new Rect(controlStart, centerY - 11f * u, controlRight - controlStart + ROW_PAD_X * u, 22f * u);
        v.toggleTrack = new Rect(tx - 2f * u, ty - 2f * u, trackW + 4f * u, trackH + 4f * u);
        v.toggleMin = travelMin;
        v.toggleMax = travelMax;
    }

    private void drawSlider(OptionView v, SuneOption option, float controlStart, float controlRight, float centerY, float hv) {
        float u = this.u;
        String valueStr = formatValue(option);
        float fieldTextSize = clamp(SLIDER_FIELD_H * u * FIELD_TEXT_RATIO, 10f * u, 10f * u);
        float fieldW = sliderFieldWidth(option, fieldTextSize, u);
        fieldW = Math.min(fieldW, Math.max(24f * u, (controlRight - controlStart) * 0.45f));
        float fieldH = SLIDER_FIELD_H * u;
        float fieldX = controlRight - fieldW;
        float fieldY = centerY - fieldH * 0.5f;

        // Track geometry
        float trackX0 = controlStart;
        float trackX1 = fieldX - 4f * u;
        float restKnobH = SLIDER_KNOB_H * u;
        float trackH = SLIDER_TRACK_H * u;
        float trackY = centerY - trackH * 0.5f;
        float travelInset = restKnobH * 0.5f * KNOB_RATIO;
        float travelMin = trackX0 + travelInset;
        float travelMax = Math.max(travelMin, trackX1 - travelInset);

        boolean dragging = draggingOption == option && draggingChannel == -1;
        String animKey = config.modId() + "/" + option.id() + ":main";
        SliderAnim anim = sliderAnims.computeIfAbsent(animKey, k -> new SliderAnim(option.fraction()));
        float targetFrac = option.fraction();
        anim.pos.step(targetFrac, dragging ? 320f : 200f, dragging ? 32f : 22f, dt);
        float frac = clamp(anim.pos.value, 0f, 1f);
        float stretchTarget = clamp(Math.abs(anim.pos.velocity) * 0.05f, 0f, 0.30f);
        anim.stretch.step(stretchTarget, 160f, 10f, dt);
        float stretch = Math.max(0f, anim.stretch.value);
        anim.press = approach(anim.press, dragging ? 1f : 0f, dragging ? 26f : 14f);

        float knobCenterX = travelMin + (travelMax - travelMin) * frac;
        float knobH = (restKnobH + 3.4f * u * anim.press) * (1f - 0.10f * stretch);
        float knobW = (restKnobH * KNOB_RATIO) * (1f + 0.22f * anim.press + 0.35f * stretch);

        if (trackX1 - trackX0 > 4f * u) {
            flat(trackX0, trackY, trackX1 - trackX0, trackH, trackH * 0.5f * optCorner, WHITE, 0.12f, WHITE, 0.10f, 0.22f);
            float fillW = Math.max(trackH, knobCenterX - trackX0);
            GlassRenderer.add(trackX0, trackY, Math.min(fillW, trackX1 - trackX0), trackH, trackH * 0.5f * optCorner, accent, 0.88f)
                    .refraction(0.6f, 0.12f, 3f * u)
                    .rim(0.55f)
                    .shadow(0f, 0f, 0f)
                    .sheen(0.45f)
                    .edge(WHITE, 0.14f)
                    .edgeWidth(0.6f * u)
                    .accent(accent, 0.45f)
                    .tone(0.6f);
        }

        // Liquid-glass knob (turns into a clearer refracting lens while scrubbing).
        float knobAlpha = 0.88f - 0.52f * anim.press;
        GlassRenderer.add(knobCenterX - knobW * 0.5f, centerY - knobH * 0.5f, knobW, knobH, knobH * 0.5f * optCorner, 0xF5F8FF, knobAlpha)
                .refraction(1.1f + 0.85f * anim.press, 0.20f + 0.30f * anim.press, (5f + 2.5f * anim.press) * u)
                .rim(1.0f)
                .shadow(0.34f + 0.14f * anim.press, (3f + 2f * anim.press) * u, (1.5f + 0.8f * anim.press) * u)
                .sheen(0.92f)
                .edge(0x000000, 0.35f)
                .edgeWidth(0.8f * u)
                .accent(accent, 0.14f + 0.32f * anim.press + 0.12f * hv)
                .tone(0.8f);

        // Value field (subtle liquid-glass pill)
        GlassRenderer.add(fieldX, fieldY, fieldW, fieldH, fieldH * 0.5f * optCorner, WHITE, 0.08f + 0.03f * hv)
                .refraction(0.75f, 0.14f, 4.5f * u)
                .rim(0.68f)
                .shadow(0.14f, 3f * u, 1.2f * u)
                .sheen(0.50f)
                .edge(0x000000, 0.36f)
                .edgeWidth(0.75f * u)
                .tone(0.70f);
        float popScale = valuePop("slider:" + config.modId() + "/" + option.id(), valueStr);
        float valSize = fieldTextSize * (1f + (popScale - 1f) * 0.6f);
        float tw = GlassText.width(valueStr, GlassText.MEDIUM, valSize);
        float shownMax = fieldW - 8f * u;
        String shown = tw > shownMax ? GlassText.fit(valueStr, GlassText.MEDIUM, valSize, shownMax) : valueStr;
        tw = GlassText.width(shown, GlassText.MEDIUM, valSize);
        text(shown, fieldX + (fieldW - tw) * 0.5f, GlassText.topForCapCenter(centerY, GlassText.MEDIUM, valSize),
                valSize, GlassText.MEDIUM, LABEL);

        v.sliderTrack = new Rect(trackX0 - 3f * u, centerY - 11f * u, Math.max(4f * u, (trackX1 - trackX0) + 6f * u), 22f * u);
        v.sliderMin = travelMin;
        v.sliderMax = travelMax;
    }

    private void drawChoicePill(OptionView v, SuneOption option, float controlRight, float centerY, float hv) {
        float u = this.u;
        float textSize = 11f * u;
        boolean open = choiceOpenOption == option;
        String pid = "choice:" + config.modId() + ":" + option.id();
        float chv = hover(pid, v.row.contains(mx, my) && my >= scrollTop && my <= scrollBottom && !mouseCoveredByPopover && mx >= controlRight - 140f * u);
        float pr = press(pid, pid.equals(pressedId));
        float widest = 0f;
        for (String choice : option.choices()) {
            widest = Math.max(widest, GlassText.width(choice, GlassText.MEDIUM, textSize));
        }
        widest = Math.max(widest, GlassText.width(option.getString(), GlassText.MEDIUM, textSize));
        float pillH = PILL_H * u;
        float pillW = Math.min(controlRight - (contentX + scrollW * 0.55f), Math.max(44f * u, widest + 30f * u));
        float pillX = controlRight - pillW;
        float pillY = centerY - pillH * 0.5f;

        float grow = pr * 0.055f;
        float gx = pillW * grow * 0.5f;
        float gy = pillH * grow * 0.5f;
        GlassRenderer.add(pillX - gx, pillY - gy, pillW + gx * 2f, pillH + gy * 2f, (pillH + gy * 2f) * 0.5f * optCorner,
                        WHITE, open ? 0.16f : 0.09f + 0.05f * Math.max(hv, chv))
                .refraction(0.95f + 0.25f * (open ? 1f : pr), 0.20f, 5.5f * u)
                .rim(0.88f)
                .shadow(0.20f + 0.08f * pr, 4f * u, 1.6f * u)
                .sheen(0.75f)
                .edge(0x000000, 0.40f)
                .edgeWidth(0.8f * u)
                .accent(accent, open ? 0.34f : 0.05f + 0.16f * Math.max(hv * 0.6f, chv) + 0.12f * pr)
                .tone(0.74f);

        float chevArea = 14f * u;
        float popScale = valuePop("choice:" + config.modId() + "/" + option.id(), option.getString());
        float valSize = textSize * popScale;
        String shown = GlassText.fit(option.getString(), GlassText.MEDIUM, valSize, Math.max(4f, pillW - 9f * u - chevArea - 4f * u));
        text(shown, pillX + 9f * u, GlassText.topForCapCenter(centerY, GlassText.MEDIUM, valSize),
                valSize, GlassText.MEDIUM, open ? opaque(accent) : LABEL);

        float cx = pillX + pillW - 9f * u - 3f * u;
        int chevColor = open ? opaque(accent) : lerpColor(0xA6FFFFFF, LABEL, chv);
        float tri = 2.9f * u;
        float triH = 2.2f * u;
        if (open) {
            GlassRenderer.addTriangle(cx - tri, centerY + triH * 0.55f, cx + tri, centerY + triH * 0.55f, cx, centerY - triH * 0.65f, chevColor);
        } else {
            GlassRenderer.addTriangle(cx - tri, centerY - triH * 0.55f, cx + tri, centerY - triH * 0.55f, cx, centerY + triH * 0.65f, chevColor);
        }
        v.choicePill = new Rect(pillX, pillY, pillW, pillH);
    }

    private void drawTextField(OptionView v, SuneOption option, float controlRight, float centerY, float hv) {
        float u = this.u;
        boolean editing = editingText == option;
        float fieldH = ROW_BASE_H * u * TEXT_FIELD_RATIO;
        float maxW = Math.max(60f * u, (controlRight - (contentX + scrollW * 0.55f)));
        float fieldW = Math.min(maxW, 170f * u);
        float fieldX = controlRight - fieldW;
        float fieldY = centerY - fieldH * 0.5f;
        flat(fieldX, fieldY, fieldW, fieldH, fieldH * 0.5f * optCorner, WHITE, editing ? 0.12f : 0.08f + 0.03f * hv,
                WHITE, editing ? 0.30f : 0.13f + 0.07f * hv, 0.50f)
                .accent(accent, editing ? 0.38f : 0.04f + 0.10f * hv);

        float textSize = 10f * u;
        float textX = fieldX + TEXT_INSET * u;
        float avail = Math.max(6f, fieldW - 2f * TEXT_INSET * u);
        String value = option.getString();
        if (editing) {
            int caret = Math.max(0, Math.min(textCaret, value.length()));
            int start = 0;
            while (start < caret && GlassText.width(value.substring(start, caret), GlassText.REGULAR, textSize) > avail - 2f * u) {
                start++;
            }
            String prefix = value.substring(start, caret);
            text(prefix, textX, GlassText.topForCapCenter(centerY, GlassText.REGULAR, textSize), textSize, GlassText.REGULAR, LABEL);
            if ((time * 1.6f) % 1f < 0.6f) {
                float caretX = textX + Math.min(avail - 1.5f * u, GlassText.width(prefix, GlassText.REGULAR, textSize));
                flat(caretX, centerY - 5.5f * u, Math.max(1f * u, 1.1f * u), 11f * u, 0.5f * u, WHITE, 0.9f, WHITE, 0f, 0.3f);
            }
            // Show remaining tail clipped (caret at end normally, but handle mid-string carets).
            if (caret < value.length()) {
                String suffix = value.substring(caret);
                GlassRenderer.addTextClipped(suffix, textX + GlassText.width(prefix, GlassText.REGULAR, textSize),
                        GlassText.topForCapCenter(centerY, GlassText.REGULAR, textSize), textSize, GlassText.REGULAR, LABEL,
                        textX, fieldY, textX + avail, fieldY + fieldH);
            }
        } else if (value.isEmpty()) {
            text("Empty", textX, GlassText.topForCapCenter(centerY, GlassText.REGULAR, textSize), textSize, GlassText.REGULAR, TERTIARY);
        } else {
            String shown = GlassText.fit(value, GlassText.REGULAR, textSize, avail);
            text(shown, textX, GlassText.topForCapCenter(centerY, GlassText.REGULAR, textSize), textSize, GlassText.REGULAR, LABEL);
        }
        v.textField = new Rect(fieldX, fieldY, fieldW, fieldH);
    }

    private void drawKeybind(OptionView v, SuneOption option, float controlRight, float centerY, float hv) {
        float u = this.u;
        boolean listening = option == listeningKey;
        float textSize = 11f * u;
        String label = listening ? "Press a key..." : KeyNames.name(option.getKeyCode());
        float wIdle = Math.max(GlassText.width(KeyNames.name(option.getKeyCode()), GlassText.MEDIUM, textSize),
                GlassText.width("Press a key...", GlassText.MEDIUM, textSize));
        float maxW = Math.max(40f * u, controlRight - (contentX + scrollW * 0.55f));
        float pillH = KEYBIND_H * u;
        float pillW = Math.min(maxW, Math.max(56f * u, wIdle + 16f * u));
        float pillX = controlRight - pillW;
        float pillY = centerY - pillH * 0.5f;
        String kid = "key:" + config.modId() + ":" + option.id();
        float pr = press(kid, kid.equals(pressedId));
        float grow = pr * 0.055f;
        float gx = pillW * grow * 0.5f;
        float gy = pillH * grow * 0.5f;
        GlassRenderer.add(pillX - gx, pillY - gy, pillW + gx * 2f, pillH + gy * 2f, (pillH + gy * 2f) * 0.5f * optCorner,
                        WHITE, listening ? 0.14f : 0.09f + 0.04f * hv)
                .refraction(0.95f + 0.25f * pr, 0.20f, 5.5f * u)
                .rim(0.88f)
                .shadow(0.20f + 0.08f * pr, 4f * u, 1.6f * u)
                .sheen(0.75f)
                .edge(0x000000, 0.40f)
                .edgeWidth(0.8f * u)
                .accent(accent, listening ? 0.44f : 0.04f + 0.14f * hv + 0.12f * pr)
                .tone(0.74f);
        float popScale = valuePop("key:" + config.modId() + "/" + option.id(), label);
        float valSize = textSize * popScale;
        String shown = GlassText.fit(label, GlassText.MEDIUM, valSize, Math.max(4f, pillW - 12f * u));
        float tw = GlassText.width(shown, GlassText.MEDIUM, valSize);
        text(shown, pillX + (pillW - tw) * 0.5f, GlassText.topForCapCenter(centerY, GlassText.MEDIUM, valSize),
                valSize, GlassText.MEDIUM, listening ? opaque(accent) : LABEL);
        v.keyPill = new Rect(pillX, pillY, pillW, pillH);
    }

    private static final int[] CHANNEL_LABEL_COLORS = {0xFFFF9AA8, 0xFF8CE99A, 0xFF8FB8FF};
    private static final int[] CHANNEL_FILL_COLORS = {0xFFFF6B7A, 0xFF4ADE80, 0xFF60A5FA};
    private static final int[] COLOR_PRESETS = {
            0xFFFFFF, 0xD4D4D4, 0x919191, 0x4A4A4A, 0x000000,
            0xFF4D4D, 0xFF9A3C, 0xFFE04D, 0x9BE564, 0x4CD964,
            0x4DE8C2, 0x4DE1FF, 0x4D8DFF, 0x6C5CE7, 0xB36BFF,
            0xFF4DE1, 0xFF6FAE, 0xFF7A7A, 0xA9714B, 0x2E8B8B
    };

    private void drawColor(OptionView v, RowMetrics rm, SuneOption option, float controlRight,
                           float rowX, float rowW, float rowY, float centerY, float hv) {
        float u = this.u;
        int rgb = option.getColor();
        float swatchH = SWATCH_H * u;
        float swatchW = swatchH * SWATCH_RATIO;
        boolean open = option == expandedColor;
        float pop = hv * 1.4f * u;
        float sW = swatchW + pop;
        float sH = swatchH + pop;
        float baseX = controlRight - swatchW;
        float sx = baseX + (swatchW - sW) * 0.5f;
        float sy = centerY - sH * 0.5f;
        float radius = sH * 0.30f * optCorner;

        // Hex label to the left of the swatch.
        String hex = String.format(Locale.ROOT, "#%06X", rgb);
        float hexSize = 10f * u;
        text(hex, baseX - 6f * u - GlassText.width(hex, GlassText.MEDIUM, hexSize),
                GlassText.topForCapCenter(centerY, GlassText.MEDIUM, hexSize), hexSize, GlassText.MEDIUM, SECONDARY);

        GlassRenderer.add(sx, sy, sW, sH, radius, rgb, 0.94f)
                .refraction(1.0f, 0.16f, 4.5f * u)
                .rim(0.95f)
                .shadow(0.32f, 3f * u, 1.5f * u)
                .sheen(0.88f)
                .edge(0x000000, 0.45f)
                .edgeWidth(0.9f * u)
                .accent(rgb, open ? 0.55f : 0.30f + 0.20f * hv)
                .tone(0.75f);

        v.swatch = new Rect(baseX, centerY - swatchH * 0.5f, swatchW, swatchH);

        if (rm.colorExpand > 0.01f) {
            float ex = rm.colorExpand;
            float bandTop = rowY + rm.padV * 0.5f + rm.rowBase;
            float bandHeight = colorBandHeight(option);
            float bandH = bandHeight * u * ex;
            GlassRenderer.pushClip(rowX, bandTop, rowX + rowW, bandTop + bandH);
            float availX = rowX + ROW_PAD_X * u;
            float availW = rowW - 2f * ROW_PAD_X * u;
            if (option.hasPalettePicker()) {
                float topY = bandTop + 4f * u;
                float topH = COLOR_TOP_H * u;
                float fieldH = 16f * u;
                float fieldW = Math.min(96f * u, Math.max(60f * u, availW * 0.24f));
                float fieldX = availX;
                float fieldY = topY + (topH - fieldH) * 0.5f;
                boolean hexActive = hexEditing == option;
                String displayHex = hexActive ? hexBuffer : hex;
                flat(fieldX, fieldY, fieldW, fieldH, fieldH * 0.5f * optCorner, WHITE,
                        (hexActive ? 0.14f : 0.08f + 0.03f * hv) * ex,
                        WHITE, (hexActive ? 0.34f : 0.13f + 0.07f * hv) * ex, 0.50f)
                        .accent(accent, (hexActive ? 0.40f : 0.05f + 0.08f * hv) * ex);
                float hexTextSize = 10f * u;
                float hexTextX = fieldX + TEXT_INSET * u;
                float hexAvail = Math.max(6f, fieldW - 2f * TEXT_INSET * u);
                float hexCenterY = fieldY + fieldH * 0.5f;
                String shownHex = GlassText.fit(displayHex.isEmpty() ? "#" : displayHex, GlassText.REGULAR, hexTextSize, hexAvail);
                text(shownHex, hexTextX, GlassText.topForCapCenter(hexCenterY, GlassText.REGULAR, hexTextSize),
                        hexTextSize, GlassText.REGULAR, withAlpha(hexActive ? LABEL : SECONDARY, ex));
                if (hexActive && (time * 1.6f) % 1f < 0.6f) {
                    int caret = Math.max(0, Math.min(displayHex.length(), hexCaret));
                    float caretOff = GlassText.width(displayHex.substring(0, caret), GlassText.REGULAR, hexTextSize);
                    float caretX = hexTextX + Math.min(hexAvail - 1.5f * u, caretOff);
                    flat(caretX, hexCenterY - 5.5f * u, Math.max(1f * u, 1.1f * u), 11f * u, 0.5f * u,
                            WHITE, 0.9f * ex, WHITE, 0f, 0.30f);
                }
                v.hexField = new Rect(fieldX, fieldY, fieldW, fieldH);

                float paletteX = fieldX + fieldW + 12f * u;
                float sw = COLOR_SWATCH_SIZE * u;
                float sgap = COLOR_SWATCH_GAP * u;
                boolean insideView = my >= scrollTop && my <= scrollBottom
                        && mx >= contentX && mx <= contentX + contentW && !mouseCoveredByPopover;
                String key = config.modId() + "/" + option.id();
                for (int i = 0; i < COLOR_PRESETS.length; i++) {
                    int col = i % COLOR_PALETTE_COLS;
                    int row = i / COLOR_PALETTE_COLS;
                    float psx = paletteX + col * (sw + sgap);
                    float psy = topY + row * (sw + sgap);
                    Rect presetRect = new Rect(psx, psy, sw, sw);
                    v.paletteRects[i] = presetRect;
                    boolean presetHover = insideView && presetRect.contains(mx, my);
                    float phv = hover("pal:" + key + ":" + i, presetHover);
                    int preset = COLOR_PRESETS[i];
                    boolean selected = preset == rgb;
                    float size = sw + 1.6f * u * phv;
                    float px = psx + (sw - size) * 0.5f;
                    float py = psy + (sw - size) * 0.5f;
                    GlassRenderer.add(px, py, size, size, size * 0.28f * optCorner, preset, 0.94f * ex)
                            .refraction(1.0f, 0.16f, 4f * u)
                            .rim(0.95f * ex)
                            .shadow((0.28f + 0.12f * phv) * ex, 2.4f * u, 1.2f * u)
                            .sheen(0.85f * ex)
                            .edge(selected ? WHITE : 0x000000, (selected ? 0.85f : 0.45f) * ex)
                            .edgeWidth(0.9f * u)
                            .accent(preset, (selected ? 0.60f : 0.20f + 0.25f * phv) * ex)
                            .tone(0.75f);
                }

                float bandCenterY = topY + topH + 2f * u + 12f * u;
                drawColorChannels(v, option, rgb, availX, availW, bandCenterY, ex);
            } else {
                float bandCenterY = bandTop + (bandHeight * 0.5f) * u;
                drawColorChannels(v, option, rgb, availX, availW, bandCenterY, ex);
            }
            GlassRenderer.popClip();
        }
    }

    private void drawColorChannels(OptionView v, SuneOption option, int rgb, float availX, float availW,
                                   float bandCenterY, float ex) {
        float u = this.u;
        float gap = 8f * u;
        float blockW = Math.max(30f * u, (availW - 2f * gap) / 3f);
        int[] values = {(rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF};
        String[] names = {"R", "G", "B"};
        float labelSize = 10f * u;
        float valueSize = 10f * u;
        float miniKnobH = 8f * u;
        float miniTrackH = 3.5f * u;
        float travelInset = miniKnobH * 0.5f * KNOB_RATIO;
        float blockStep = blockW + gap;
        for (int c = 0; c < 3; c++) {
            float bx = availX + c * blockStep;
            text(names[c], bx, GlassText.topForCapCenter(bandCenterY, GlassText.BOLD, labelSize), labelSize, GlassText.BOLD, withAlpha(CHANNEL_LABEL_COLORS[c], ex));
            String valStr = Integer.toString(values[c]);
            float vw = GlassText.width(valStr, GlassText.MEDIUM, valueSize);
            text(valStr, bx + blockW - vw, GlassText.topForCapCenter(bandCenterY, GlassText.MEDIUM, valueSize), valueSize, GlassText.MEDIUM, withAlpha(SECONDARY, ex * 0.55f));
            float tx0 = bx + 11f * u;
            float tx1 = bx + blockW - Math.max(vw, 20f * u) - 5f * u;
            if (tx1 - tx0 < 12f * u) {
                v.channelTrack[c] = new Rect(tx0, bandCenterY - 8f * u, Math.max(4f * u, tx1 - tx0), 16f * u);
                v.channelMin[c] = tx0 + travelInset;
                v.channelMax[c] = tx0 + travelInset;
                continue;
            }
            boolean cDrag = draggingChannel == c && draggingOption == option;
            String ck = config.modId() + "/" + option.id() + ":c" + c;
            float cTarget = values[c] / 255f;
            SliderAnim ca = sliderAnims.computeIfAbsent(ck, k -> new SliderAnim(cTarget));
            ca.pos.step(cTarget, cDrag ? 320f : 200f, cDrag ? 32f : 22f, dt);
            ca.press = approach(ca.press, cDrag ? 1f : 0f, cDrag ? 26f : 14f);
            float frac = clamp(ca.pos.value, 0f, 1f);
            float travelMin = tx0 + travelInset;
            float travelMax = Math.max(travelMin, tx1 - travelInset);
            float kc = travelMin + (travelMax - travelMin) * frac;
            float trackY = bandCenterY - miniTrackH * 0.5f;
            float mKnobH = miniKnobH + 2.4f * u * ca.press;
            float mKnobW = miniKnobH * KNOB_RATIO * (1f + 0.2f * ca.press);
            flat(tx0, trackY, tx1 - tx0, miniTrackH, miniTrackH * 0.5f * optCorner, WHITE, 0.10f * ex, WHITE, 0.10f * ex, 0.15f);
            float fillW = Math.max(miniTrackH, kc - tx0);
            flat(tx0, trackY, Math.min(fillW, tx1 - tx0), miniTrackH, miniTrackH * 0.5f * optCorner,
                    CHANNEL_FILL_COLORS[c], 0.88f * ex, WHITE, 0.16f * ex, 0.30f);
            GlassRenderer.add(kc - mKnobW * 0.5f, bandCenterY - mKnobH * 0.5f, mKnobW, mKnobH, mKnobH * 0.5f * optCorner,
                            0xF4F7FD, (0.88f - 0.42f * ca.press) * ex)
                    .refraction(1.0f + 0.6f * ca.press, 0.18f, 4f * u)
                    .rim(1.0f * ex)
                    .shadow(0.30f * ex, 2.5f * u, 1.2f * u)
                    .sheen(0.88f * ex)
                    .edge(0x000000, 0.35f * ex)
                    .edgeWidth(0.8f * u)
                    .accent(CHANNEL_FILL_COLORS[c], (cDrag ? 0.45f : 0.15f) * ex)
                    .tone(0.75f);
            v.channelTrack[c] = new Rect(tx0 - 3f * u, bandCenterY - 9f * u, (tx1 - tx0) + 6f * u, 18f * u);
            v.channelMin[c] = travelMin;
            v.channelMax[c] = travelMax;
        }
    }

    // =======================================================================
    // Choice dropdown popover (overlay layer)
    // =======================================================================

    private void drawChoicePopover(OptionView anchor) {
        float u = this.u;
        SuneOption option = anchor.option;
        List<String> choices = option.choices();
        if (choices.isEmpty()) {
            choiceOpenOption = null;
            return;
        }
        int n = choices.size();
        float textSize = 11f * u;
        float rowH = PILL_H * u * CHOICE_ROW_RATIO;
        float pad = 4f * u;
        int maxVisible = Math.min(n, 8);
        float viewH = maxVisible * rowH;
        float popH = viewH + 2f * pad;

        float maxChoiceW = 0f;
        for (String choice : choices) maxChoiceW = Math.max(maxChoiceW, GlassText.width(choice, GlassText.MEDIUM, textSize));
        Rect pill = anchor.choicePill;
        float popW = Math.min(contentW, Math.max(pill.w, maxChoiceW + 38f * u));
        float popX = clamp(pill.x + pill.w - popW, panelX + 8f * u, panelX + panelW - 8f * u - popW);
        float popY = pill.y + pill.h + 4f * u;
        if (popY + popH > panelY + panelH - 8f * u) {
            popY = pill.y - popH - 4f * u;
        }
        popY = clamp(popY, panelY + 8f * u, panelY + panelH - 8f * u - popH);

        popMaxScroll = Math.max(0f, n * rowH - viewH);
        popScrollTarget = clamp(popScrollTarget, 0f, popMaxScroll);
        popScroll = approach(popScroll, popScrollTarget, 18f);
        popScroll = clamp(popScroll, 0f, popMaxScroll);

        choiceOpenAnchor = pill;
        popoverOpenThisFrame = true;
        popOpenAnim = approach(popOpenAnim, 1f, Math.max(6f, 216f / Math.max(2, optFadeTicks + 2)));
        float ease = 1f - (1f - popOpenAnim) * (1f - popOpenAnim) * (1f - popOpenAnim);
        float animScale = 0.90f + 0.10f * ease;
        float apW = popW * animScale;
        float apH = popH * animScale;
        float apX = popX + (popW - apW) * 0.5f;
        float apY = popY + (popY > pill.y ? 0f : popH - apH) - (1f - ease) * 4f * u * (popY > pill.y ? 1f : -1f);

        GlassRenderer.beginOverlay();
        GlassRenderer.add(apX, apY, apW, apH, 10f * u * optCorner, 0x17191F, 0.68f * ease)
                .refraction(1.15f, 0.25f, 9f * u)
                .rim(0.92f * ease)
                .shadow(0.40f * ease, 12f * u, 5f * u)
                .sheen(0.60f * ease)
                .edge(0x000000, 0.78f * ease)
                .edgeWidth(0.9f * u)
                .tone(1.0f);

        float innerX1 = apX + 2f * u;
        float innerY1 = apY + 2f * u;
        float innerX2 = apX + apW - 2f * u;
        float innerY2 = apY + apH - 2f * u;
        GlassRenderer.pushClip(innerX1, innerY1, innerX2, innerY2);

        int selectedIndex = option.getChoiceIndex();
        float rowX = popX + 4f * u;
        float rowW = popW - 8f * u;
        List<PopRow> rows = new ArrayList<>();
        boolean mouseInside = mx > popX + pad - 1f && mx < popX + popW - pad + 1f && my > popY + pad - 1f && my < popY + popH - pad + 1f;
        for (int i = 0; i < n; i++) {
            float ry = popY + pad + i * rowH - popScroll;
            if (ry + rowH <= popY + pad - 0.5f || ry >= popY + popH - pad + 0.5f) continue;
            Rect rowRect = new Rect(rowX, ry, rowW, rowH);
            boolean rowHover = mouseInside && rowRect.contains(mx, my);
            float hv = hover("pop:" + config.modId() + ":" + option.id() + ":" + i, rowHover);
            boolean selected = i == selectedIndex;
            if (selected) {
                flat(rowX, ry + 1f * u, rowW, rowH - 2f * u, 5f * u * optCorner, optHighlight, 0.20f, WHITE, 0.10f, 0.30f);
            } else if (hv > 0.01f) {
                flat(rowX, ry + 1f * u, rowW, rowH - 2f * u, 5f * u * optCorner, WHITE, 0.08f * hv, WHITE, 0.03f * hv, 0.20f);
            }
            String shown = GlassText.fit(choices.get(i), GlassText.MEDIUM, textSize, Math.max(4f, rowW - 28f * u));
            text(shown, rowX + 8f * u, GlassText.topForCapCenter(ry + rowH * 0.5f, GlassText.MEDIUM, textSize),
                    textSize, GlassText.MEDIUM, selected ? opaque(optHighlight) : LABEL);
            if (selected) {
                float checkSize = 10f * u;
                String check = "\u2713";
                float cw = GlassText.width(check, GlassText.MEDIUM, checkSize);
                text(check, rowX + rowW - 8f * u - cw,
                        GlassText.topForCapCenter(ry + rowH * 0.5f, GlassText.MEDIUM, checkSize) - 0.4f * u,
                        checkSize, GlassText.MEDIUM, opaque(optHighlight));
            }
            rows.add(new PopRow(i, ry, rowH));
        }
        GlassRenderer.popClip();
        GlassRenderer.endOverlay();

        PopoverView pv = new PopoverView();
        pv.rect = new Rect(popX, popY, popW, popH);
        pv.option = option;
        pv.rows.addAll(rows);
        popoverView = pv;
    }

    // =======================================================================
    // Input
    // =======================================================================

    public boolean mouseClicked(double mx, double my, int button) {
        if (listeningKey != null) {
            listeningKey = null;
            return true;
        }
        // Popover captures clicks inside its rectangle.
        if (button == SuneKeys.MOUSE_LEFT && popoverView != null && popoverView.rect.contains(mx, my)) {
            int idx = popoverView.rowAt(mx, my);
            if (idx >= 0) {
                selectChoice(popoverView.option, idx);
            }
            return true;
        }
        if (choiceOpenOption != null) {
            boolean sameAnchor = button == SuneKeys.MOUSE_LEFT && choiceOpenAnchor != null && choiceOpenAnchor.contains(mx, my);
            choiceOpenOption = null;
            popoverView = null;
            popScroll = 0f;
            popScrollTarget = 0f;
            if (sameAnchor) return true;
            if (button != SuneKeys.MOUSE_LEFT) return true;
            // Otherwise close the popover and continue handling this click normally.
        }
        if (hexEditing != null) {
            OptionView hv = optionViewMap.get(hexEditing);
            boolean insideHex = hv != null && hv.hexField != null && hv.hexField.contains(mx, my);
            if (!insideHex) {
                finishHexEdit(true, false);
            }
        }
        if (button == SuneKeys.MOUSE_RIGHT) {
            OptionView v = findOption(mx, my);
            if (v != null) {
                resetOption(v.option);
                return true;
            }
            return false;
        }
        if (button != SuneKeys.MOUSE_LEFT) return false;

        if (searchEditing && searchRect != null && !searchRect.contains(mx, my)) {
            searchEditing = false;
        }
        if (searchClearRect != null && !searchQuery.isEmpty() && searchClearRect.contains(mx, my)) {
            searchQuery = "";
            searchLower = "";
            searching = false;
            contentScrollTarget = 0f;
            choiceOpenOption = null;
            searchEditing = true;
            return true;
        }
        if (searchRect != null && searchRect.contains(mx, my)) {
            searchEditing = true;
            editingText = null;
            listeningKey = null;
            return true;
        }
        if (resetRect != null && resetRect.contains(mx, my)) {
            pressedId = "reset";
            SunePage page = currentPage();
            if (page != null && !page.options().isEmpty()) {
                config.resetPage(page);
                config.markDirty();
                editingText = null;
                listeningKey = null;
                draggingOption = null;
                draggingChannel = -2;
                expandedColor = null;
                choiceOpenOption = null;
                resetSpin = 1f;
                setStatus("Page reset to defaults");
            }
            return true;
        }
        for (TabView tv : tabViews) {
            if (tv.rect.contains(mx, my)) {
                if (tv.pageIndex != pageIndex) {
                    SunePage prevPage = currentPage();
                    if (prevPage != null) pageScrollMemory.put(prevPage.id(), contentScrollTarget);
                    pageSlideDir = tv.pageIndex > pageIndex ? 1f : -1f;
                    pageTrans = 0f;
                    clearRowInteraction();
                    pageIndex = tv.pageIndex;
                    SunePage nextPage = currentPage();
                    float restored = nextPage != null && optRememberScroll
                            ? pageScrollMemory.getOrDefault(nextPage.id(), 0f) : 0f;
                    contentScroll = restored;
                    contentScrollTarget = restored;
                    contentMaxScroll = 0f;
                }
                return true;
            }
        }
        if (my >= sideListTop && my <= sideListBottom && mx >= sideListX && mx <= sideListX + sideListW) {
            for (SideView sv : sideViews) {
                if (sv.rect.contains(mx, my) && mx >= sideListX && mx <= sideListX + sideListW) {
                    switchConfig(sv.configIndex);
                    return true;
                }
            }
        }
        OptionView v = findOption(mx, my);
        if (v != null) {
            SuneOption option = v.option;
            if (v.resetRect != null && v.resetRect.contains(mx, my)) {
                resetOption(option);
                return true;
            }
            if (option.type() == OptionType.COLOR && v.colorExpanded) {
                if (option.hasPalettePicker()) {
                    if (v.hexField != null && v.hexField.contains(mx, my)) {
                        if (hexEditing != option) beginHexEdit(option);
                        return true;
                    }
                    for (int i = 0; i < COLOR_PRESETS.length; i++) {
                        if (v.paletteRects[i] != null && v.paletteRects[i].contains(mx, my)) {
                            clearTextAndKeyState();
                            searchEditing = false;
                            option.setValue(COLOR_PRESETS[i]);
                            config.markDirty();
                            return true;
                        }
                    }
                }
                for (int c = 0; c < 3; c++) {
                    if (v.channelTrack[c] != null && v.channelTrack[c].contains(mx, my)) {
                        clearTextAndKeyState();
                        searchEditing = false;
                        draggingOption = option;
                        draggingChannel = c;
                        applyChannel(option, v, c, mx);
                        return true;
                    }
                }
            }
            switch (option.type()) {
                case BOOLEAN -> {
                    if (v.toggleHit != null && v.toggleHit.contains(mx, my)) {
                        clearTextAndKeyState();
                        pressedToggle = option;
                        togglePressX = (float) mx;
                        toggleDragged = false;
                        toggleDragT = option.getBoolean() ? 1f : 0f;
                        return true;
                    }
                }
                case INTEGER, DOUBLE -> {
                    if (v.sliderTrack != null && v.sliderTrack.contains(mx, my)) {
                        clearTextAndKeyState();
                        draggingOption = option;
                        draggingChannel = -1;
                        applySlider(option, v, mx);
                        return true;
                    }
                }
                case CHOICE -> {
                    if (v.choicePill != null && v.choicePill.contains(mx, my)) {
                        clearTextAndKeyState();
                        searchEditing = false;
                        pressedId = "choice:" + config.modId() + ":" + option.id();
                        if (choiceOpenOption == option) {
                            choiceOpenOption = null;
                            popoverView = null;
                            popOpenAnim = 0f;
                        } else {
                            choiceOpenOption = option;
                            choiceOpenAnchor = v.choicePill;
                            popScroll = 0f;
                            popScrollTarget = 0f;
                            popOpenAnim = 0f;
                        }
                        return true;
                    }
                }
                case TEXT -> {
                    if (v.textField != null && v.textField.contains(mx, my)) {
                        editingText = option;
                        textCaret = option.getString().length();
                        listeningKey = null;
                        searchEditing = false;
                        choiceOpenOption = null;
                        return true;
                    }
                }
                case KEYBIND -> {
                    if (v.keyPill != null && v.keyPill.contains(mx, my)) {
                        pressedId = "key:" + config.modId() + ":" + option.id();
                        listeningKey = option;
                        editingText = null;
                        searchEditing = false;
                        choiceOpenOption = null;
                        return true;
                    }
                }
                case COLOR -> {
                    if (v.swatch != null && v.swatch.contains(mx, my)) {
                        clearTextAndKeyState();
                        searchEditing = false;
                        expandedColor = expandedColor == option ? null : option;
                        return true;
                    }
                }
            }
            boolean had = editingText != null || listeningKey != null;
            editingText = null;
            listeningKey = null;
            return had || true;
        }
        boolean had = editingText != null || listeningKey != null;
        editingText = null;
        listeningKey = null;
        return had;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        if (button != SuneKeys.MOUSE_LEFT) return false;
        if (pressedToggle != null) {
            OptionView tv = optionViewMap.get(pressedToggle);
            if (!toggleDragged && Math.abs((float) mx - togglePressX) > 2.5f * u) {
                toggleDragged = true;
            }
            if (toggleDragged && tv != null && tv.toggleMax > tv.toggleMin + 0.001f) {
                toggleDragT = clamp((float) ((mx - tv.toggleMin) / (tv.toggleMax - tv.toggleMin)), 0f, 1f);
            }
            return true;
        }
        if (draggingOption == null) return false;
        OptionView v = optionViewMap.get(draggingOption);
        if (v == null) return false;
        if (draggingChannel >= 0) applyChannel(draggingOption, v, draggingChannel, mx);
        else applySlider(draggingOption, v, mx);
        return true;
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (button == SuneKeys.MOUSE_LEFT) {
            pressedId = null;
            if (pressedToggle != null) {
                SuneOption option = pressedToggle;
                boolean wasDragged = toggleDragged;
                float dragVal = toggleDragT;
                pressedToggle = null;
                toggleDragged = false;
                if (wasDragged) {
                    boolean next = dragVal > 0.5f;
                    if (next != option.getBoolean()) {
                        option.setValue(next);
                        config.markDirty();
                    }
                } else {
                    option.setValue(!option.getBoolean());
                    config.markDirty();
                }
                return true;
            }
            if (draggingOption != null) {
                draggingOption = null;
                draggingChannel = -2;
                return true;
            }
        }
        return false;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        if (amount == 0.0) return false;
        if (choiceOpenOption != null && popoverView != null && popoverView.rect.contains(mx, my)) {
            if (popMaxScroll > 0.5f) {
                popScrollTarget = clamp(popScrollTarget - (float) amount * 16f * u, 0f, popMaxScroll);
            }
            return true;
        }
        if (mx >= contentX && mx <= contentX + contentW && my >= scrollTop && my <= scrollBottom) {
            if (contentMaxScroll > 0.5f) {
                contentScrollTarget = clamp(contentScrollTarget - (float) amount * SCROLL_STEP * u, 0f, contentMaxScroll);
            }
            return true;
        }
        if (mx >= sideX && mx <= sideX + sideW && my >= sideListTop && my <= sideListBottom) {
            if (sideMaxScroll > 0.5f) {
                sideScrollTarget = clamp(sideScrollTarget - (float) amount * 20f * u, 0f, sideMaxScroll);
                return true;
            }
        }
        return false;
    }

    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (choiceOpenOption != null) {
            if (key == SuneKeys.KEY_ESCAPE) {
                choiceOpenOption = null;
                popoverView = null;
                return true;
            }
        }
        if (listeningKey != null) {
            SuneOption option = listeningKey;
            listeningKey = null;
            if (key == SuneKeys.KEY_ESCAPE) return true;
            if (key == SuneKeys.KEY_DELETE || key == SuneKeys.KEY_BACKSPACE) {
                option.setValue(-1);
            } else if (key != SuneKeys.KEY_UNKNOWN) {
                option.setValue(key);
            }
            config.markDirty();
            return true;
        }
        if (hexEditing != null) {
            SuneOption option = hexEditing;
            if (key == SuneKeys.KEY_ESCAPE) {
                finishHexEdit(false, true);
                return true;
            }
            if (key == SuneKeys.KEY_ENTER || key == SuneKeys.KEY_KP_ENTER || key == SuneKeys.KEY_TAB) {
                finishHexEdit(true, false);
                return true;
            }
            if (key == SuneKeys.KEY_BACKSPACE || key == SuneKeys.KEY_DELETE) {
                if (hexSelectAll) {
                    hexBuffer = "#";
                    hexCaret = 1;
                    hexSelectAll = false;
                    applyHexLive(option);
                } else if (key == SuneKeys.KEY_BACKSPACE && hexCaret > 0) {
                    int caret = Math.max(0, Math.min(hexCaret, hexBuffer.length()));
                    hexBuffer = hexBuffer.substring(0, caret - 1) + hexBuffer.substring(caret);
                    hexCaret = caret - 1;
                    applyHexLive(option);
                } else if (key == SuneKeys.KEY_DELETE && hexCaret < hexBuffer.length()) {
                    int caret = Math.max(0, Math.min(hexCaret, hexBuffer.length()));
                    hexBuffer = hexBuffer.substring(0, caret) + hexBuffer.substring(caret + 1);
                    applyHexLive(option);
                }
                return true;
            }
            if (key == SuneKeys.KEY_LEFT) {
                hexSelectAll = false;
                hexCaret = Math.max(0, hexCaret - 1);
                return true;
            }
            if (key == SuneKeys.KEY_RIGHT) {
                hexSelectAll = false;
                hexCaret = Math.min(hexBuffer.length(), hexCaret + 1);
                return true;
            }
            if (key == SuneKeys.KEY_HOME) {
                hexSelectAll = false;
                hexCaret = 0;
                return true;
            }
            if (key == SuneKeys.KEY_END) {
                hexSelectAll = false;
                hexCaret = hexBuffer.length();
                return true;
            }
            if (key == SuneKeys.KEY_A && (modifiers & SuneKeys.MOD_CONTROL) != 0) {
                hexSelectAll = true;
                hexCaret = hexBuffer.length();
                return true;
            }
            return true;
        }
        if (showcase && !searchEditing && editingText == null && choiceOpenOption == null) {
            if (optQuickToggle > 0 && key == optQuickToggle) {
                SuneOption glassOpt = showcaseOption("general", "glass_enabled");
                if (glassOpt != null) {
                    glassOpt.setValue(!glassOpt.getBoolean());
                    config.markDirty();
                    setStatus(glassOpt.getBoolean() ? "Liquid glass on" : "Liquid glass off");
                    return true;
                }
            }
            if (optJumpFirst > 0 && key == optJumpFirst) {
                contentScrollTarget = 0f;
                return true;
            }
        }
        if (editingText != null) {
            SuneOption option = editingText;
            String value = option.getString();
            textCaret = Math.max(0, Math.min(textCaret, value.length()));
            if (key == SuneKeys.KEY_ESCAPE) {
                editingText = null;
                return true;
            }
            if (key == SuneKeys.KEY_ENTER || key == SuneKeys.KEY_KP_ENTER) {
                editingText = null;
                saveNow();
                return true;
            }
            if (key == SuneKeys.KEY_BACKSPACE) {
                if (textCaret > 0) {
                    String updated = value.substring(0, textCaret - 1) + value.substring(textCaret);
                    option.setValue(updated);
                    textCaret = Math.min(textCaret - 1, option.getString().length());
                    config.markDirty();
                }
                return true;
            }
            if (key == SuneKeys.KEY_DELETE) {
                if (textCaret < value.length()) {
                    String updated = value.substring(0, textCaret) + value.substring(textCaret + 1);
                    option.setValue(updated);
                    config.markDirty();
                }
                return true;
            }
            if (key == SuneKeys.KEY_LEFT) {
                textCaret = Math.max(0, textCaret - 1);
                return true;
            }
            if (key == SuneKeys.KEY_RIGHT) {
                textCaret = Math.min(value.length(), textCaret + 1);
                return true;
            }
            if (key == SuneKeys.KEY_HOME) {
                textCaret = 0;
                return true;
            }
            if (key == SuneKeys.KEY_END) {
                textCaret = value.length();
                return true;
            }
            if (key == SuneKeys.KEY_TAB) {
                editingText = null;
                return true;
            }
            return true;
        }
        if (searchEditing) {
            if (key == SuneKeys.KEY_ESCAPE) {
                if (!searchQuery.isEmpty()) {
                    searchQuery = "";
                    searchLower = "";
                    searching = false;
                    contentScrollTarget = 0f;
                    choiceOpenOption = null;
                } else {
                    searchEditing = false;
                }
                return true;
            }
            if (key == SuneKeys.KEY_ENTER || key == SuneKeys.KEY_KP_ENTER) {
                searchEditing = false;
                return true;
            }
            if (key == SuneKeys.KEY_TAB) {
                searchEditing = false;
                return true;
            }
            if (key == SuneKeys.KEY_BACKSPACE) {
                if (!searchQuery.isEmpty()) {
                    searchQuery = searchQuery.substring(0, searchQuery.offsetByCodePoints(searchQuery.length(), -1));
                    searchLower = searchQuery.trim().toLowerCase(Locale.ROOT);
                    searching = !searchLower.isEmpty();
                    contentScrollTarget = 0f;
                    choiceOpenOption = null;
                }
                return true;
            }
            if (key == SuneKeys.KEY_LEFT || key == SuneKeys.KEY_RIGHT || key == SuneKeys.KEY_HOME || key == SuneKeys.KEY_END) {
                return true;
            }
            if (modifiers != 0 && (key == SuneKeys.KEY_S || key == SuneKeys.KEY_V || key == SuneKeys.KEY_C || key == SuneKeys.KEY_X || key == SuneKeys.KEY_A)) {
                return true;
            }
            return true;
        }
        if (key == SuneKeys.KEY_ENTER || key == SuneKeys.KEY_KP_ENTER) {
            saveNow();
            return true;
        }
        if (key == SuneKeys.KEY_S && (modifiers & SuneKeys.MOD_CONTROL) != 0) {
            saveNow();
            return true;
        }
        return false;
    }

    public boolean charTyped(int codepoint) {
        if (hexEditing != null) {
            if (codepoint < 32 || codepoint == 127 || codepoint == 167) return true;
            char ch = (char) codepoint;
            boolean hexDigit = (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
            if (ch != '#' && !hexDigit) return true;
            SuneOption option = hexEditing;
            String insert = Character.toUpperCase(ch) == ch ? String.valueOf(ch) : String.valueOf(Character.toUpperCase(ch));
            if (hexSelectAll) {
                hexBuffer = ch == '#' ? "#" : "#" + insert;
                hexCaret = hexBuffer.length();
                hexSelectAll = false;
            } else {
                int caret = Math.max(0, Math.min(hexCaret, hexBuffer.length()));
                if (ch == '#' && caret != 0) return true;
                String updated = hexBuffer.substring(0, caret) + insert + hexBuffer.substring(caret);
                String stripped = updated.startsWith("#") ? updated.substring(1) : updated;
                if (stripped.length() > 6) return true;
                hexBuffer = updated;
                hexCaret = caret + 1;
            }
            applyHexLive(option);
            return true;
        }
        if (searchEditing) {
            if (codepoint < 32 || codepoint == 127 || codepoint == 167) return true;
            if (!Character.isValidCodePoint(codepoint)) return true;
            String insert = new String(Character.toChars(codepoint));
            if (searchQuery.length() + insert.length() > 64) return true;
            searchQuery = searchQuery + insert;
            searchLower = searchQuery.trim().toLowerCase(Locale.ROOT);
            searching = !searchLower.isEmpty();
            contentScrollTarget = 0f;
            choiceOpenOption = null;
            return true;
        }
        if (editingText == null) return false;
        if (codepoint < 32 || codepoint == 127 || codepoint == 167) return true;
        if (!Character.isValidCodePoint(codepoint)) return true;
        SuneOption option = editingText;
        String value = option.getString();
        String insert = new String(Character.toChars(codepoint));
        if (value.length() + insert.length() > option.maxLength()) return true;
        int caret = Math.max(0, Math.min(textCaret, value.length()));
        String updated = value.substring(0, caret) + insert + value.substring(caret);
        option.setValue(updated);
        textCaret = Math.min(option.getString().length(), caret + insert.length());
        config.markDirty();
        return true;
    }

    // =======================================================================
    // Actions
    // =======================================================================

    private void applySlider(SuneOption option, OptionView v, double mouseX) {
        float f;
        if (v.sliderMax <= v.sliderMin + 0.0001f) {
            f = 0f;
        } else {
            f = clamp((float) ((mouseX - v.sliderMin) / (v.sliderMax - v.sliderMin)), 0f, 1f);
        }
        option.setFraction(f);
        config.markDirty();
    }

    private void applyChannel(SuneOption option, OptionView v, int channel, double mouseX) {
        float min = v.channelMin[channel];
        float max = v.channelMax[channel];
        float f = max <= min + 0.0001f ? 0f : clamp((float) ((mouseX - min) / (max - min)), 0f, 1f);
        int value = Math.round(f * 255f);
        int shift = channel == 0 ? 16 : channel == 1 ? 8 : 0;
        int rgb = option.getColor();
        rgb = (rgb & ~(0xFF << shift)) | (value << shift);
        option.setValue(rgb & 0xFFFFFF);
        config.markDirty();
    }

    private void selectChoice(SuneOption option, int index) {
        List<String> choices = option.choices();
        if (index < 0 || index >= choices.size()) return;
        option.setValue(choices.get(index));
        config.markDirty();
        choiceOpenOption = null;
        popoverView = null;
        popScroll = 0f;
        popScrollTarget = 0f;
    }

    private void resetOption(SuneOption option) {
        if (hexEditing == option) finishHexEdit(false, false);
        option.reset();
        config.markDirty();
        if (editingText == option) textCaret = Math.min(textCaret, option.getString().length());
        setStatus("Reset to default");
    }

    private void beginHexEdit(SuneOption option) {
        editingText = null;
        listeningKey = null;
        searchEditing = false;
        choiceOpenOption = null;
        hexEditing = option;
        hexOriginalRgb = option.getColor();
        hexBuffer = String.format(Locale.ROOT, "#%06X", hexOriginalRgb);
        hexCaret = hexBuffer.length();
        hexSelectAll = true;
    }

    private void finishHexEdit(boolean commit, boolean restoreOnCancel) {
        if (hexEditing == null) return;
        SuneOption option = hexEditing;
        if (commit) {
            Integer parsed = parseHexColor(hexBuffer, true);
            if (parsed != null) {
                option.setValue(parsed);
                config.markDirty();
            }
        } else if (restoreOnCancel) {
            option.setValue(hexOriginalRgb);
            config.markDirty();
        }
        hexEditing = null;
        hexBuffer = "";
        hexCaret = 0;
        hexSelectAll = false;
    }

    private void applyHexLive(SuneOption option) {
        Integer parsed = parseHexColor(hexBuffer, false);
        if (parsed != null) {
            option.setValue(parsed);
            config.markDirty();
        }
    }

    private static Integer parseHexColor(String raw, boolean allowShort) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (allowShort && s.length() == 3) {
            StringBuilder expanded = new StringBuilder(6);
            for (int i = 0; i < 3; i++) {
                expanded.append(s.charAt(i)).append(s.charAt(i));
            }
            s = expanded.toString();
        }
        if (s.length() != 6) return null;
        try {
            return Integer.parseInt(s, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void switchConfig(int index) {
        if (index < 0 || index >= configs.size()) return;
        SuneConfig next = configs.get(index);
        if (next.modId().equals(config.modId())) return;
        finishHexEdit(true, false);
        editingText = null;
        listeningKey = null;
        draggingOption = null;
        draggingChannel = -2;
        expandedColor = null;
        choiceOpenOption = null;
        popoverView = null;
        popScroll = 0f;
        popScrollTarget = 0f;
        searchQuery = "";
        searchLower = "";
        searching = false;
        searchEditing = false;
        config.saveIfDirty();
        config = next;
        pageIndex = 0;
        pageSlideDir = 1f;
        pageTrans = 0f;
        tabSpringInit = false;
        contentScroll = 0f;
        contentScrollTarget = 0f;
        contentMaxScroll = 0f;
        sideScroll = 0f;
        sideScrollTarget = 0f;
        status = "";
        statusUntilMs = 0L;
        hoverAnim.clear();
    }

    private void clearRowInteraction() {
        finishHexEdit(true, false);
        editingText = null;
        listeningKey = null;
        draggingOption = null;
        draggingChannel = -2;
        expandedColor = null;
        choiceOpenOption = null;
        popoverView = null;
        popScroll = 0f;
        popScrollTarget = 0f;
    }

    private void clearTextAndKeyState() {
        finishHexEdit(true, false);
        editingText = null;
        listeningKey = null;
    }

    private void saveNow() {
        boolean ok = config.save();
        setStatus(ok ? "Saved " + config.modId() + ".json" : "Could not save config");
    }

    private void setStatus(String message) {
        status = message;
        statusUntilMs = System.currentTimeMillis() + 2400L;
    }

    private SunePage currentPage() {
        List<SunePage> pages = config.pages();
        if (pages.isEmpty()) return null;
        if (pageIndex < 0 || pageIndex >= pages.size()) pageIndex = 0;
        return pages.get(pageIndex);
    }

    private OptionView findOption(double mx, double my) {
        if (my < scrollTop || my > scrollBottom || mx < contentX || mx > contentX + contentW) return null;
        for (OptionView v : optionViews) {
            if (v.row.contains(mx, my)) return v;
        }
        return null;
    }

    private boolean matchesQuery(SuneOption option) {
        if (searchLower.isEmpty()) return true;
        if (option.label().toLowerCase(Locale.ROOT).contains(searchLower)) return true;
        return option.description().toLowerCase(Locale.ROOT).contains(searchLower);
    }

    // =======================================================================
    // Glass / drawing primitives
    // =======================================================================

    /** Gently drifts the accent hue while ambient aurora is enabled. */
    private static int auroraAccent(int rgb, float t) {
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float h = 0f, sat = 0f, v = max;
        float d = max - min;
        if (d > 1e-5f) {
            sat = d / max;
            if (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
            if (h < 0f) h += 1f;
        }
        h += 0.085f * (float) Math.sin(t * 0.55f) + 0.035f * (float) Math.sin(t * 0.23f + 1.3f);
        h = h - (float) Math.floor(h);
        float c = v * sat;
        float x = c * (1f - Math.abs((h * 6f) % 2f - 1f));
        float m = v - c;
        float rr, gg, bb;
        if (h < 1f / 6f) { rr = c; gg = x; bb = 0; }
        else if (h < 2f / 6f) { rr = x; gg = c; bb = 0; }
        else if (h < 3f / 6f) { rr = 0; gg = c; bb = x; }
        else if (h < 4f / 6f) { rr = 0; gg = x; bb = c; }
        else if (h < 5f / 6f) { rr = x; gg = 0; bb = c; }
        else { rr = c; gg = 0; bb = x; }
        int ri = Math.max(0, Math.min(255, Math.round((rr + m) * 255f)));
        int gi = Math.max(0, Math.min(255, Math.round((gg + m) * 255f)));
        int bi = Math.max(0, Math.min(255, Math.round((bb + m) * 255f)));
        return (ri << 16) | (gi << 8) | bi;
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    private static int lerpRgb(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int rr = Math.round(ar + (br - ar) * t);
        int rg = Math.round(ag + (bg - ag) * t);
        int rb = Math.round(ab + (bb - ab) * t);
        return (rr << 16) | (rg << 8) | rb;
    }

    private float press(String key, boolean pressed) {
        float current = pressAnim.getOrDefault(key, 0f);
        float target = pressed ? 1f : 0f;
        float speed = clamp(optAnimSpeed, 4f, 60f);
        float k = 1f - (float) Math.exp(-dt * (pressed ? speed * 2f : speed));
        current += (target - current) * k;
        if (Math.abs(target - current) < 0.002f) current = target;
        pressAnim.put(key, current);
        return current;
    }

    private static final class Spring1D {
        private static final float MAX_STEP = 1f / 240f;
        float value;
        float velocity;

        Spring1D(float initial) {
            this.value = initial;
        }

        void reset(float at) {
            this.value = at;
            this.velocity = 0f;
        }

        void step(float target, float stiffness, float damping, float dt) {
            if (dt <= 0f) return;
            float clampedDt = Math.min(dt, 0.05f);
            int steps = Math.max(1, (int) Math.ceil(clampedDt / MAX_STEP));
            float h = clampedDt / steps;
            for (int i = 0; i < steps; i++) {
                float accel = (target - value) * stiffness - velocity * damping;
                velocity += accel * h;
                value += velocity * h;
            }
        }
    }

    private static final class ToggleAnim {
        final Spring1D pos;
        final Spring1D stretch = new Spring1D(0f);
        boolean trackOn;
        float trackMix;
        float press;

        ToggleAnim(float initial) {
            this.pos = new Spring1D(initial);
            this.trackOn = initial >= 0.5f;
            this.trackMix = initial;
        }
    }

    private static final class SliderAnim {
        final Spring1D pos;
        final Spring1D stretch = new Spring1D(0f);
        float press;

        SliderAnim(float initial) {
            this.pos = new Spring1D(initial);
        }
    }

    private static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }

    private static int withAlpha(int argb, float alpha) {
        int a = (int) Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int ra = Math.round(aa + (ba - aa) * t);
        int rr = Math.round(ar + (br - ar) * t);
        int rg = Math.round(ag + (bg - ag) * t);
        int rb = Math.round(ab + (bb - ab) * t);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }

    private static com.sunelib.glass.GlassPanel flat(float x, float y, float w, float h, float radius,
                                                      int rgb, float tintAlpha, int edgeRgb, float edgeAlpha, float sheen) {
        return GlassRenderer.add(x, y, w, h, radius, rgb, tintAlpha)
                .flat(true)
                .rim(0f)
                .shadow(0f, 0f, 0f)
                .sheen(sheen)
                .tone(0f)
                .edge(edgeRgb, edgeAlpha)
                .edgeWidth(0.9f);
    }

    private static void text(String s, float x, float top, float size, int weight, int color) {
        if (s == null || s.isEmpty()) return;
        GlassRenderer.addText(s, x, top, size, weight, color);
    }

    /** Animated 0.9..1.1 bounce for value labels when a control changes. */
    private float valuePop(String key, String currentValue) {
        String previous = lastValues.put(key, currentValue);
        Spring1D spring = valuePops.computeIfAbsent(key, k -> new Spring1D(1f));
        if (previous == null) {
            spring.value = 1f;
            spring.velocity = 0f;
        } else if (!previous.equals(currentValue)) {
            spring.velocity = 6.5f;
        }
        spring.step(1f, 300f, 19f, dt);
        return clamp(spring.value, 0.90f, 1.12f);
    }

    /** Shared bevelled liquid-glass button surface with hover lift and press growth. */
    private void glassButton(float x, float y, float w, float h, int tintRgb, float tintAlpha,
                             float hover, float press, boolean active, int accentRgb, float accentBase, float shimmer) {
        float grow = press * 0.055f + hover * 0.012f;
        float gx = w * grow * 0.5f;
        float gy = h * grow * 0.5f;
        float bx = x - gx, by = y - gy, bw = w + gx * 2f, bh = h + gy * 2f;
        GlassRenderer.add(bx, by, bw, bh, bh * 0.5f * optCorner, tintRgb,
                        tintAlpha + 0.055f * hover + 0.035f * press + (active ? 0.02f : 0f))
                .refraction(0.95f + 0.30f * hover + 0.35f * press, 0.20f + 0.10f * press, (5.5f + 1.8f * press) * u)
                .rim(0.88f + 0.10f * hover + 0.06f * press)
                .shadow(0.20f + 0.05f * hover + 0.10f * press, (4f + 1.5f * press) * u, (1.6f + 0.8f * press) * u)
                .sheen(0.72f + 0.16f * hover + 0.08f * press)
                .edge(0x000000, 0.42f)
                .edgeWidth(0.8f * u)
                .accent(accentRgb, accentBase + 0.16f * hover + 0.18f * press + (active ? 0.18f : 0f))
                .tone(0.76f);
        // Top inner specular streak: gives the pill a crisp glass bevel.
        float streakA = (0.10f + 0.16f * hover + 0.10f * press) * (1f - 0.35f * press);
        float insetX = bh * 0.42f;
        float streakY = by + bh * 0.16f;
        flat(bx + insetX, streakY, Math.max(0f, bw - insetX * 2f), Math.max(0.6f, bh * 0.10f), bh * 0.05f,
                WHITE, 0f, WHITE, streakA, 0f);
    }

    private static void addStar(float cx, float cy, float outer, float inner, int argb) {
        GlassRenderer.addTriangle(cx, cy - outer, cx + inner, cy, cx - inner, cy, argb);
        GlassRenderer.addTriangle(cx, cy + outer, cx + inner, cy, cx - inner, cy, argb);
        GlassRenderer.addTriangle(cx - outer, cy, cx, cy - inner, cx, cy + inner, argb);
        GlassRenderer.addTriangle(cx + outer, cy, cx, cy - inner, cx, cy + inner, argb);
    }

    private static void addRefreshIcon(float cx, float cy, float size, float rotation, int argb) {
        float rOuter = size * 0.40f;
        float thickness = Math.max(1.15f, size * 0.115f);
        float rInner = Math.max(0.1f, rOuter - thickness);
        float a0 = rotation - 2.35f;
        float a1 = rotation + 2.05f;
        addArc(cx, cy, rOuter, rInner, a0, a1, argb, 26);
        // Arrowhead at the clockwise end of the arc.
        float cos = (float) Math.cos(a1), sin = (float) Math.sin(a1);
        float rMid = (rOuter + rInner) * 0.5f;
        float ex = cx + cos * rMid, ey = cy + sin * rMid;
        float tx = -sin, ty = cos;
        float head = Math.max(1.8f, size * 0.30f);
        float tipX = ex + tx * head * 0.95f + cos * thickness * 0.2f;
        float tipY = ey + ty * head * 0.95f + sin * thickness * 0.2f;
        float spread = Math.max(1.5f, thickness * 1.55f);
        float baseX = ex - tx * head * 0.30f;
        float baseY = ey - ty * head * 0.30f;
        GlassRenderer.addTriangle(tipX, tipY,
                baseX + cos * spread, baseY + sin * spread,
                baseX - cos * spread, baseY - sin * spread, argb);
    }

    private static void addArc(float cx, float cy, float rOuter, float rInner, float a0, float a1, int argb, int segments) {
        float step = (a1 - a0) / segments;
        for (int i = 0; i < segments; i++) {
            float p0 = a0 + step * i;
            float p1 = p0 + step;
            float c0 = (float) Math.cos(p0), s0 = (float) Math.sin(p0);
            float c1 = (float) Math.cos(p1), s1 = (float) Math.sin(p1);
            float x0o = cx + c0 * rOuter, y0o = cy + s0 * rOuter;
            float x1o = cx + c1 * rOuter, y1o = cy + s1 * rOuter;
            float x0i = cx + c0 * rInner, y0i = cy + s0 * rInner;
            float x1i = cx + c1 * rInner, y1i = cy + s1 * rInner;
            GlassRenderer.addTriangle(x0o, y0o, x1o, y1o, x0i, y0i, argb);
            GlassRenderer.addTriangle(x1o, y1o, x1i, y1i, x0i, y0i, argb);
        }
    }

    private static void addLine(float x0, float y0, float x1, float y1, float thickness, int argb) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.0001f) return;
        float nx = -dy / len * thickness * 0.5f;
        float ny = dx / len * thickness * 0.5f;
        GlassRenderer.addTriangle(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x0 - nx, y0 - ny, argb);
        GlassRenderer.addTriangle(x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, argb);
    }

    // =======================================================================
    // Text helpers
    // =======================================================================

    private static List<String> wrap(String text, int weight, float size, float maxWidth, int maxLines) {
        if (text == null || text.isEmpty() || maxWidth <= 1f || maxLines <= 0) return List.of();
        String cleaned = text.trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) return List.of();
        String[] words = cleaned.split(" ");
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            String candidate = cur.length() == 0 ? word : cur + " " + word;
            if (GlassText.width(candidate, weight, size) <= maxWidth || cur.length() == 0) {
                if (cur.length() == 0 && GlassText.width(word, weight, size) > maxWidth) {
                    cur.append(word);
                } else {
                    if (cur.length() > 0) cur.append(' ');
                    cur.append(word);
                }
            } else {
                lines.add(cur.toString());
                cur.setLength(0);
                cur.append(word);
            }
        }
        if (cur.length() > 0) lines.add(cur.toString());
        if (lines.size() > maxLines) {
            StringBuilder merged = new StringBuilder(lines.get(maxLines - 1));
            for (int i = maxLines; i < lines.size(); i++) {
                merged.append(' ').append(lines.get(i));
            }
            List<String> trimmed = new ArrayList<>(lines.subList(0, maxLines - 1));
            trimmed.add(GlassText.fit(merged.toString(), weight, size, maxWidth));
            lines = trimmed;
        }
        List<String> fitted = new ArrayList<>(lines.size());
        for (String line : lines) fitted.add(GlassText.fit(line, weight, size, maxWidth));
        return fitted;
    }

    private static String formatValue(SuneOption option) {
        return formatNumber(option, option.type() == OptionType.INTEGER ? option.getInt() : option.getDouble(),
                option.type() == OptionType.INTEGER);
    }

    private static String formatNumber(SuneOption option, double value, boolean integer) {
        String suffix = option.suffix();
        if (integer || option.type() == OptionType.INTEGER) {
            return ((int) Math.round(value)) + suffix;
        }
        double step = option.step();
        int decimals = step >= 1.0 - 1e-9 ? 0 : step >= 0.1 - 1e-9 ? 1 : step >= 0.01 - 1e-9 ? 2 : 3;
        String formatted = String.format(Locale.ROOT, "%." + decimals + "f", value);
        if (decimals > 0 && formatted.indexOf('.') >= 0) {
            while (formatted.endsWith("0")) formatted = formatted.substring(0, formatted.length() - 1);
            if (formatted.endsWith(".")) formatted = formatted.substring(0, formatted.length() - 1);
        }
        return formatted + suffix;
    }

    private static float sliderFieldWidth(SuneOption option, float textSize, float u) {
        boolean integer = option.type() == OptionType.INTEGER;
        String cur = formatValue(option);
        float w = GlassText.width(cur, GlassText.MEDIUM, textSize);
        if (option.max() > option.min()) {
            w = Math.max(w, GlassText.width(formatNumber(option, option.min(), integer), GlassText.MEDIUM, textSize));
            w = Math.max(w, GlassText.width(formatNumber(option, option.max(), integer), GlassText.MEDIUM, textSize));
        }
        Object def = option.defaultValueRaw();
        if (def instanceof Number n) {
            w = Math.max(w, GlassText.width(formatNumber(option, n.doubleValue(), integer), GlassText.MEDIUM, textSize));
        }
        return Math.round(Math.max(34f * u, w + 12f * u));
    }

    private float approach(float current, float target, float rate) {
        float k = 1f - (float) Math.exp(-dt * rate);
        float next = current + (target - current) * k;
        if (Math.abs(target - next) < 0.05f) next = target;
        return next;
    }

    private float hover(String key, boolean hovered) {
        float current = hoverAnim.getOrDefault(key, 0f);
        float target = hovered ? 1f : 0f;
        float k = 1f - (float) Math.exp(-dt * clamp(optAnimSpeed, 2f, 60f));
        current += (target - current) * k;
        if (Math.abs(target - current) < 0.002f) current = target;
        hoverAnim.put(key, current);
        return current;
    }

    // =======================================================================
    // Small data holders
    // =======================================================================

    private static final class Rect {
        final float x, y, w, h;

        Rect(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean contains(double px, double py) {
            return px >= x && px <= x + w && py >= y && py <= y + h;
        }
    }

    private static final class TabView {
        final int pageIndex;
        final Rect rect;

        TabView(int pageIndex, Rect rect) {
            this.pageIndex = pageIndex;
            this.rect = rect;
        }
    }

    private static final class SideView {
        final int configIndex;
        final Rect rect;

        SideView(int configIndex, Rect rect) {
            this.configIndex = configIndex;
            this.rect = rect;
        }
    }

    private static final class GroupPlan {
        final String title;
        final List<RowMetrics> rows;

        GroupPlan(String title, List<RowMetrics> rows) {
            this.title = title;
            this.rows = rows;
        }
    }

    private static final class RowMetrics {
        SuneOption option;
        List<String> descLines = List.of();
        float descH;
        boolean colorOpen;
        float colorExpand;
        float colorExtra;
        float rowH;
        float rowBase;
        float padV;
    }

    private static final class OptionView {
        SuneOption option;
        Rect row;
        Rect resetRect;
        Rect toggleHit;
        Rect toggleTrack;
        float toggleMin;
        float toggleMax;
        Rect sliderTrack;
        float sliderMin;
        float sliderMax;
        Rect choicePill;
        Rect textField;
        Rect keyPill;
        Rect swatch;
        boolean colorExpanded;
        Rect hexField;
        final Rect[] paletteRects = new Rect[COLOR_PRESETS.length];
        final Rect[] channelTrack = new Rect[3];
        final float[] channelMin = new float[3];
        final float[] channelMax = new float[3];
    }

    private static final class PopRow {
        final int index;
        final float y;
        final float h;

        PopRow(int index, float y, float h) {
            this.index = index;
            this.y = y;
            this.h = h;
        }
    }

    private static final class PopoverView {
        Rect rect;
        SuneOption option;
        final List<PopRow> rows = new ArrayList<>();

        int rowAt(double mx, double my) {
            if (rect == null || !rect.contains(mx, my)) return -1;
            for (PopRow row : rows) {
                if (my >= row.y && my <= row.y + row.h && mx >= rect.x && mx <= rect.x + rect.w) {
                    return row.index;
                }
            }
            return -1;
        }
    }
}
