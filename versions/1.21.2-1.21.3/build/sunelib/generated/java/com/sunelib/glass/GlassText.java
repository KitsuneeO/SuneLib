package com.sunelib.glass;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TrueType text metrics and on-demand glyph atlas baking for the SuneLib menu.
 *
 * <p>Uses LWJGL's STB TrueType bindings (already shipped with Minecraft) and the bundled Inter
 * family (SIL Open Font License) as the UI typeface. Metrics can be queried before a GL context
 * exists; atlases are baked lazily on the render thread while the glass pass runs.</p>
 */
public final class GlassText {
    public static final int REGULAR = 0;
    public static final int MEDIUM = 1;
    public static final int BOLD = 2;

    private static final String[] FILES = {
            "/assets/sunelib/fonts/Inter-Regular.ttf",
            "/assets/sunelib/fonts/Inter-Medium.ttf",
            "/assets/sunelib/fonts/Inter-Bold.ttf"
    };

    private static final int ATLAS_SIZE = 1024;
    private static final int MAX_ATLASES = 48;

    private static final FontData[] FONTS = new FontData[3];
    private static boolean fontsTried;
    private static final LinkedHashMap<Long, Atlas> ATLASES = new LinkedHashMap<>(16, 0.75f, true);
    private static ByteBuffer scratch = BufferUtils.createByteBuffer(256);

    private GlassText() {}

    // -----------------------------------------------------------------------
    // Font loading + metrics
    // -----------------------------------------------------------------------

    private static synchronized void ensureFonts() {
        if (fontsTried) return;
        fontsTried = true;
        for (int w = 0; w < 3; w++) {
            try {
                byte[] bytes = readResource(FILES[w]);
                if (bytes == null) {
                    System.err.println("[SuneLib] Missing bundled font " + FILES[w]);
                    continue;
                }
                ByteBuffer data = MemoryUtil.memAlloc(bytes.length);
                data.put(bytes);
                data.flip();
                STBTTFontinfo info = STBTTFontinfo.create();
                if (!STBTruetype.stbtt_InitFont(info, data)) {
                    System.err.println("[SuneLib] Could not parse font " + FILES[w]);
                    MemoryUtil.memFree(data);
                    info.free();
                    continue;
                }
                FontData fd = new FontData();
                fd.data = data;
                fd.info = info;
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    IntBuffer a = stack.mallocInt(1);
                    IntBuffer d = stack.mallocInt(1);
                    IntBuffer g = stack.mallocInt(1);
                    STBTruetype.stbtt_GetFontVMetrics(info, a, d, g);
                    fd.ascent = a.get(0);
                    fd.descent = d.get(0);
                    fd.lineGap = g.get(0);
                    int[] x0 = new int[1], y0 = new int[1], x1 = new int[1], y1 = new int[1];
                    float s100 = STBTruetype.stbtt_ScaleForPixelHeight(info, 100f);
                    STBTruetype.stbtt_GetCodepointBitmapBox(info, 'H', s100, s100, x0, y0, x1, y1);
                    fd.capRatio = (-y0[0]) / 100f;
                }
                FONTS[w] = fd;
            } catch (Throwable t) {
                System.err.println("[SuneLib] Failed to load font " + FILES[w] + ": " + t);
            }
        }
    }

    private static byte[] readResource(String path) throws Exception {
        try (InputStream in = GlassText.class.getResourceAsStream(path)) {
            if (in == null) return null;
            return in.readAllBytes();
        }
    }

    private static FontData font(int weight) {
        ensureFonts();
        FontData fd = FONTS[Math.max(0, Math.min(2, weight))];
        return fd != null ? fd : FONTS[REGULAR];
    }

    private static float lineSpan(FontData fd) {
        int span = fd.ascent - fd.descent;
        return span <= 0 ? 1000f : (float) span;
    }

    public static float scale(int weight, float px) {
        FontData fd = font(weight);
        if (fd == null) return px / 1000f;
        return px / lineSpan(fd);
    }

    /** Distance from the top of the em line box to the baseline. */
    public static float ascent(int weight, float px) {
        FontData fd = font(weight);
        if (fd == null) return px * 0.8f;
        return fd.ascent * (px / lineSpan(fd));
    }

    /** Distance from the baseline down to the bottom of the line box (positive). */
    public static float descent(int weight, float px) {
        FontData fd = font(weight);
        if (fd == null) return px * 0.2f;
        return -fd.descent * (px / lineSpan(fd));
    }

    public static float lineHeight(int weight, float px) {
        return px;
    }

    public static float capHeight(int weight, float px) {
        FontData fd = font(weight);
        if (fd == null) return px * 0.6f;
        return fd.capRatio * px;
    }

    /** Top (y) coordinate that vertically centers capital letters on {@code centerY}. */
    public static float topForCapCenter(float centerY, int weight, float px) {
        return centerY + capHeight(weight, px) * 0.5f - ascent(weight, px);
    }

    /** Top (y) coordinate for a glyph run whose baseline is {@code baselineY}. */
    public static float topForBaseline(float baselineY, int weight, float px) {
        return baselineY - ascent(weight, px);
    }

    public static float width(String text, int weight, float px) {
        if (text == null || text.isEmpty()) return 0f;
        FontData fd = font(weight);
        if (fd == null) return text.length() * px * 0.55f;
        float scale = px / lineSpan(fd);
        float total = 0f;
        int prev = 0;
        int i = 0;
        int n = text.length();
        while (i < n) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            total += advanceUnits(fd, cp) * scale;
            if (prev != 0) total += kernUnits(fd, prev, cp) * scale;
            prev = cp;
        }
        return total;
    }

    /** Shortens {@code text} with an ellipsis so it fits into {@code maxWidth}. */
    public static String fit(String text, int weight, float px, float maxWidth) {
        if (text == null || text.isEmpty()) return "";
        if (maxWidth <= 0f) return "";
        if (width(text, weight, px) <= maxWidth) return text;
        String ellipsis = "\u2026";
        float ew = width(ellipsis, weight, px);
        if (ew > maxWidth) return "";
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (width(text.substring(0, mid), weight, px) + ew <= maxWidth) lo = mid;
            else hi = mid - 1;
        }
        if (lo > 0 && Character.isHighSurrogate(text.charAt(lo - 1))) lo--;
        return text.substring(0, lo).trim() + ellipsis;
    }

    private static int advanceUnits(FontData fd, int cp) {
        if (cp == ' ' || cp == 0x00A0) {
            if (!fd.spaceInit) {
                fd.spaceAdvance = rawAdvanceUnits(fd, ' ');
                fd.spaceInit = true;
            }
            return fd.spaceAdvance;
        }
        if (cp == '\t') {
            if (!fd.spaceInit) {
                fd.spaceAdvance = rawAdvanceUnits(fd, ' ');
                fd.spaceInit = true;
            }
            return fd.spaceAdvance * 4;
        }
        Integer cached = fd.advCache.get(cp);
        if (cached != null) return cached;
        int adv = rawAdvanceUnits(fd, cp);
        if (fd.advCache.size() < 4096) fd.advCache.put(cp, adv);
        return adv;
    }

    private static int kernUnits(FontData fd, int cp1, int cp2) {
        long key = ((long) cp1 << 32) | (cp2 & 0xFFFFFFFFL);
        Integer cached = fd.kernCache.get(key);
        if (cached != null) return cached;
        int k = STBTruetype.stbtt_GetCodepointKernAdvance(fd.info, cp1, cp2);
        if (fd.kernCache.size() < 8192) fd.kernCache.put(key, k);
        return k;
    }

    private static int rawAdvanceUnits(FontData fd, int cp) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer adv = stack.mallocInt(1);
            IntBuffer lsb = stack.mallocInt(1);
            STBTruetype.stbtt_GetCodepointHMetrics(fd.info, cp, adv, lsb);
            return adv.get(0);
        }
    }

    // -----------------------------------------------------------------------
    // Glyph atlases (render thread only, called from the glass flush)
    // -----------------------------------------------------------------------

    static float ascentPhysical(int weight, int px) {
        FontData fd = font(weight);
        if (fd == null) return px * 0.8f;
        return fd.ascent * (px / lineSpan(fd));
    }

    static float scalePhysical(int weight, int px) {
        FontData fd = font(weight);
        if (fd == null) return px / 1000f;
        return px / lineSpan(fd);
    }

    static int advancePhysical(FontData fd, int cp, float scale) {
        return Math.round(advanceUnits(fd, cp) * scale);
    }

    static float kernPhysical(FontData fd, int cp1, int cp2, float scale) {
        if (cp1 == 0) return 0f;
        return kernUnits(fd, cp1, cp2) * scale;
    }

    static FontData fontData(int weight) {
        return font(weight);
    }

    static Atlas atlas(int weight, int px) {
        long key = ((long) weight << 40) | (px & 0xFFFFFFFFFFL);
        Atlas atlas = ATLASES.get(key);
        if (atlas != null) return atlas;
        while (ATLASES.size() >= MAX_ATLASES) {
            Iterator<Map.Entry<Long, Atlas>> it = ATLASES.entrySet().iterator();
            if (!it.hasNext()) break;
            Atlas old = it.next().getValue();
            old.deleteTexture();
            it.remove();
        }
        atlas = new Atlas(weight, px);
        ATLASES.put(key, atlas);
        return atlas;
    }

    static ByteBuffer tempBuffer(int size) {
        if (scratch.capacity() < size) {
            scratch = BufferUtils.createByteBuffer(Math.max(size, scratch.capacity() * 2));
        }
        scratch.clear();
        scratch.limit(size);
        return scratch;
    }

    static final class FontData {
        ByteBuffer data;
        STBTTFontinfo info;
        int ascent;
        int descent;
        int lineGap;
        int spaceAdvance;
        float capRatio = 0.59f;
        boolean spaceInit;
        final HashMap<Integer, Integer> advCache = new HashMap<>();
        final HashMap<Long, Integer> kernCache = new HashMap<>();
    }

    static final class Glyph {
        float advance;
        int xoff, yoff;
        int x, y, w, h;
        boolean hasBitmap;
    }

    static final class Atlas {
        final int weight;
        final int px;
        final ByteBuffer bytes = BufferUtils.createByteBuffer(ATLAS_SIZE * ATLAS_SIZE);
        final HashMap<Integer, Glyph> glyphs = new HashMap<>();
        int texture;
        boolean dirty = true;
        boolean allocated;
        int shelfX, shelfY, shelfH;

        Atlas(int weight, int px) {
            this.weight = weight;
            this.px = px;
        }

        Glyph glyph(int cp) {
            Glyph g = glyphs.get(cp);
            if (g != null) return g;
            g = bake(cp);
            glyphs.put(cp, g);
            return g;
        }

        private Glyph bake(int cp) {
            FontData fd = GlassText.fontData(weight);
            Glyph g = new Glyph();
            if (fd == null) {
                g.advance = px * 0.55f;
                return g;
            }
            float scale = px / lineSpan(fd);
            g.advance = advanceUnits(fd, cp) * scale;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer x0 = stack.mallocInt(1);
                IntBuffer y0 = stack.mallocInt(1);
                IntBuffer x1 = stack.mallocInt(1);
                IntBuffer y1 = stack.mallocInt(1);
                STBTruetype.stbtt_GetCodepointBitmapBox(fd.info, cp, scale, scale, x0, y0, x1, y1);
                int w = x1.get(0) - x0.get(0);
                int h = y1.get(0) - y0.get(0);
                if (w <= 0 || h <= 0) return g;
                if (w > ATLAS_SIZE || h > ATLAS_SIZE) return g;
                if (shelfX + w + 1 > ATLAS_SIZE) {
                    shelfX = 0;
                    shelfY += shelfH + 1;
                    shelfH = 0;
                }
                if (shelfY + h > ATLAS_SIZE) {
                    return g; // atlas full: keep advance so layout stays intact
                }
                ByteBuffer tmp = tempBuffer(w * h);
                STBTruetype.stbtt_MakeCodepointBitmap(fd.info, tmp, w, h, w, scale, scale, cp);
                bytes.clear();
                for (int row = 0; row < h; row++) {
                    int dst = (shelfY + row) * ATLAS_SIZE + shelfX;
                    int src = row * w;
                    for (int col = 0; col < w; col++) {
                        bytes.put(dst + col, tmp.get(src + col));
                    }
                }
                g.hasBitmap = true;
                g.xoff = x0.get(0);
                g.yoff = y0.get(0);
                g.x = shelfX;
                g.y = shelfY;
                g.w = w;
                g.h = h;
                shelfX += w + 1;
                if (h > shelfH) shelfH = h;
                dirty = true;
            } catch (Throwable t) {
                System.err.println("[SuneLib] Glyph bake failed for U+" + Integer.toHexString(cp) + ": " + t);
            }
            return g;
        }

        void uploadIfDirty() {
            if (!allocated) {
                texture = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
                GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, 0);
                GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
                bytes.clear();
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, ATLAS_SIZE, ATLAS_SIZE, 0,
                        GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, bytes);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
                allocated = true;
                dirty = false;
                return;
            }
            if (dirty) {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
                GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, 0);
                GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
                bytes.clear();
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, ATLAS_SIZE, ATLAS_SIZE,
                        GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, bytes);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
                dirty = false;
            }
        }

        float u0(Glyph g) { return (float) g.x / ATLAS_SIZE; }
        float v0(Glyph g) { return (float) g.y / ATLAS_SIZE; }
        float u1(Glyph g) { return (float) (g.x + g.w) / ATLAS_SIZE; }
        float v1(Glyph g) { return (float) (g.y + g.h) / ATLAS_SIZE; }

        void deleteTexture() {
            if (allocated && texture != 0) {
                GL11.glDeleteTextures(texture);
                texture = 0;
                allocated = false;
            }
        }
    }
}
