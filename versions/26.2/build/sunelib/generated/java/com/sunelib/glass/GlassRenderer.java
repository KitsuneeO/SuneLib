package com.sunelib.glass;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Self-contained liquid-glass compositor for SuneLib's own screens.
 *
 * <p>SuneLib does not require ReGlass to be installed. This renderer is an original, compact
 * OpenGL 3.2 implementation inspired by layered liquid-glass surfaces (ReGlass, MIT): the
 * current frame is blurred, rounded glass panels are evaluated as signed-distance fields with
 * edge lensing, chromatic dispersion, tone compression, inner rim light, specular bevels, tint
 * and soft shadows, and TrueType text (bundled Inter, SIL OFL) is rasterised by STB into glyph
 * atlases and composited in the same pass.</p>
 *
 * <p>Two layers are supported: the base window and an optional overlay (dropdown popovers and
 * status toasts). The overlay is composited (glass + text) after the base layer, so it sits
 * above base text and controls cleanly.</p>
 *
 * <p>All GL state touched by the pass is saved and restored. 1.21.x screens run it immediately at
 * the start of their render call; 1.21.6+ and 26.x screens request it at a GUI stratum boundary
 * and {@code GameRenderer#processBlurEffect} flushes it.</p>
 */
public final class GlassRenderer {
    /** Maximum panels evaluated by the shader per layer. */
    public static final int MAX_PANELS = 160;
    private static final int MAX_STORED_PANELS = 224;
    private static final int TEXELS_PER_PANEL = 8;
    private static final int DATA_FLOATS = MAX_PANELS * TEXELS_PER_PANEL * 4;
    private static final int LAYERS = 2;

    private static final Layer[] LAYER_DATA = {new Layer(), new Layer()};
    private static int currentLayer = 0;

    private static int guiWidth = 1;
    private static int guiHeight = 1;

    private static boolean initialized;
    private static int mainProgram = -1;
    private static int blurProgram = -1;
    private static int textProgram = -1;
    private static int shapeProgram = -1;
    private static int vao = -1;
    private static int vbo = -1;
    private static int textVao = -1;
    private static int textVbo = -1;
    private static int shapeVao = -1;
    private static int shapeVbo = -1;
    private static int dataTex = -1;

    private static int fboA = -1;
    private static int texA = -1;
    private static int fboB = -1;
    private static int texB = -1;
    private static int externalFbo = -1;
    private static int externalTexture = -1;
    private static int externalW = -1;
    private static int externalH = -1;
    private static int targetW = -1;
    private static int targetH = -1;
    private static int copyTex = -1;
    private static int copyW = -1;
    private static int copyH = -1;

    // Per-frame look overrides driven by the showcase config (saturation, blur, rim, shadow, sheen, glass).
    private static float styleSaturation = 1f;
    private static int styleBlurPasses = 4;
    private static float styleRim = 1f;
    private static float styleShadow = 1f;
    private static float styleSheen = 1f;
    private static float styleGlass = 1f;

    private static final FloatBuffer DATA_BUFFER = BufferUtils.createFloatBuffer(DATA_FLOATS);
    private static FloatBuffer stageBuffer = BufferUtils.createFloatBuffer(1 << 16);
    private static float[] textScratch = new float[1 << 16];
    private static float[] shapeScratch = new float[1 << 12];
    private static final float[] CLIP_STACK = new float[32 * 4];
    private static int clipDepth = 0;

    private GlassRenderer() {}

    private static final class Layer {
        final List<GlassPanel> panels = new ArrayList<>();
        final List<TextOp> texts = new ArrayList<>();
        final List<Tri> tris = new ArrayList<>();

        void clear() {
            panels.clear();
            texts.clear();
            tris.clear();
        }

        boolean isEmpty() {
            return panels.isEmpty() && texts.isEmpty() && tris.isEmpty();
        }
    }

    // -----------------------------------------------------------------------
    // Queueing API (GUI units, top-left origin)
    // -----------------------------------------------------------------------

    /** Clears the queued panels/text and remembers the screen's GUI dimensions. */
    public static void begin(int width, int height) {
        for (Layer layer : LAYER_DATA) layer.clear();
        currentLayer = 0;
        clipDepth = 0;
        guiWidth = Math.max(1, width);
        guiHeight = Math.max(1, height);
    }

    /** Applies menu look settings for the frame being queued. */
    public static void setStyle(boolean glass, float saturation, int blurPasses, float rim, float shadow, float sheen) {
        styleGlass = glass ? 1f : 0f;
        styleSaturation = Math.max(0f, Math.min(3f, saturation));
        styleBlurPasses = Math.max(1, Math.min(7, blurPasses));
        styleRim = Math.max(0f, Math.min(2.5f, rim));
        styleShadow = Math.max(0f, Math.min(2.5f, shadow));
        styleSheen = Math.max(0f, Math.min(2.5f, sheen));
    }

    /** Starts queueing into the overlay layer (dropdown popovers, toasts). */
    public static void beginOverlay() {
        currentLayer = LAYERS - 1;
    }

    /** Returns to the base layer. */
    public static void endOverlay() {
        currentLayer = 0;
    }

    /** Restricts subsequently queued panels, text and triangles to a GUI-space rectangle. */
    public static void pushClip(float x1, float y1, float x2, float y2) {
        if (clipDepth >= 32) return;
        int o = clipDepth * 4;
        CLIP_STACK[o] = x1;
        CLIP_STACK[o + 1] = y1;
        CLIP_STACK[o + 2] = x2;
        CLIP_STACK[o + 3] = y2;
        clipDepth++;
    }

    public static void popClip() {
        if (clipDepth > 0) clipDepth--;
    }

    private static Layer layer() {
        return LAYER_DATA[currentLayer];
    }

    public static GlassPanel add(float x, float y, float w, float h, float radius, int tintRgb, float tintAlpha) {
        Layer layer = layer();
        GlassPanel panel = new GlassPanel(x, y, w, h, radius, tintRgb, tintAlpha);
        if (clipDepth > 0) {
            int o = (clipDepth - 1) * 4;
            panel.clipX1 = CLIP_STACK[o];
            panel.clipY1 = CLIP_STACK[o + 1];
            panel.clipX2 = CLIP_STACK[o + 2];
            panel.clipY2 = CLIP_STACK[o + 3];
        }
        if (layer.panels.size() < MAX_STORED_PANELS) layer.panels.add(panel);
        return panel;
    }

    /**
     * Queues a run of text. {@code (x, y)} is the top-left of the line box in GUI units (baseline =
     * y + ascent); {@code size} is the font pixel height in GUI units.
     */
    public static void addText(String text, float x, float y, float size, int weight, int color) {
        if (text == null || text.isEmpty()) return;
        Layer layer = layer();
        if (clipDepth > 0) {
            int o = (clipDepth - 1) * 4;
            layer.texts.add(new TextOp(text, x, y, size, weight, color,
                    CLIP_STACK[o], CLIP_STACK[o + 1], CLIP_STACK[o + 2], CLIP_STACK[o + 3]));
        } else {
            layer.texts.add(new TextOp(text, x, y, size, weight, color, 0f, 0f, 0f, 0f));
        }
    }

    /** Queues text clipped to a GUI-space rectangle (x1, y1, x2, y2). */
    public static void addTextClipped(String text, float x, float y, float size, int weight, int color,
                                      float clipX1, float clipY1, float clipX2, float clipY2) {
        if (text == null || text.isEmpty()) return;
        layer().texts.add(new TextOp(text, x, y, size, weight, color, clipX1, clipY1, clipX2, clipY2));
    }

    /** Queues a filled triangle (GUI units) drawn under the text layer; used for small icons. */
    public static void addTriangle(float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
        Layer layer = layer();
        if (clipDepth > 0) {
            int o = (clipDepth - 1) * 4;
            layer.tris.add(new Tri(x1, y1, x2, y2, x3, y3, argb,
                    CLIP_STACK[o], CLIP_STACK[o + 1], CLIP_STACK[o + 2], CLIP_STACK[o + 3]));
        } else {
            layer.tris.add(new Tri(x1, y1, x2, y2, x3, y3, argb, 0f, 0f, 0f, 0f));
        }
    }

    public static boolean hasPending() {
        for (Layer layer : LAYER_DATA) {
            if (!layer.isEmpty()) return true;
        }
        return false;
    }

    public static void discardPending() {
        for (Layer layer : LAYER_DATA) layer.clear();
        currentLayer = 0;
        clipDepth = 0;
    }

    /** Runs the deferred pass using the framebuffer bound at the GUI blur stratum. */
    public static void flushPending() {
        if (!hasPending()) return;
        flushInternal(-1, 0, 0);
        discardPending();
    }

    /** Runs the pass immediately, used by 1.21.x screens before their GUI elements are drawn. */
    public static void flushImmediate() {
        if (!hasPending()) return;
        flushInternal(-1, 0, 0);
        discardPending();
    }

    /**
     * Runs the deferred pass directly into the main render target's OpenGL color texture. On
     * 1.21.6+ and 26.x the GUI is recorded and drawn through deferred render passes, so no
     * Minecraft framebuffer is guaranteed to be bound at the blur stratum. Attaching the target
     * texture to our own framebuffer keeps the pass independent of the surrounding GL state.
     */
    public static boolean flushPendingTo(int colorTextureId, int targetWidth, int targetHeight) {
        if (!hasPending()) return true;
        boolean ok = flushInternal(colorTextureId, targetWidth, targetHeight);
        discardPending();
        return ok;
    }

    private static boolean flushInternal(int externalTex, int externalWidth, int externalHeight) {
        GLState state = new GLState();
        state.capture();
        try {
            boolean external = externalTex > 0 && externalWidth > 0 && externalHeight > 0;
            int viewportW;
            int viewportH;
            int readFbo;
            int drawFbo;
            if (external) {
                viewportW = externalWidth;
                viewportH = externalHeight;
                int fbo = ensureExternalFbo(externalTex, viewportW, viewportH);
                if (fbo < 0) return false;
                readFbo = fbo;
                drawFbo = fbo;
            } else {
                viewportW = state.viewport[2];
                viewportH = state.viewport[3];
                readFbo = state.readFbo;
                drawFbo = state.drawFbo;
                if (viewportW <= 0 || viewportH <= 0) return false;
            }

            ensureInitialized(viewportW, viewportH);
            if (mainProgram < 0 || blurProgram < 0 || dataTex < 0) return false;

            int halfW = Math.max(1, viewportW / 2);
            int halfH = Math.max(1, viewportH / 2);

            resetUnpackState();
            resetPackState();
            // Clear Minecraft's bound sampler objects on the units we use; otherwise a mipmap or
            // linear sampler bound to our non-mipmapped RGBA8 / R8 / RGBA32F textures makes them
            // incomplete and returns black/zero in GLSL.
            for (int tu = 0; tu < state.samplers.length; tu++) {
                GL33.glBindSampler(tu, 0);
            }
            for (int li = 0; li < LAYER_DATA.length; li++) {
                Layer layer = LAYER_DATA[li];
                if (layer.isEmpty()) continue;
                boolean hasPanels = !layer.panels.isEmpty();
                if (hasPanels) {
                    // ---- 1. Copy the current frame into the half-resolution FBO. ----
                    GL11.glDisable(GL11.GL_SCISSOR_TEST);
                    GL11.glDisable(GL11.GL_STENCIL_TEST);
                    GL11.glDisable(GL11.GL_DEPTH_TEST);
                    GL11.glDisable(GL11.GL_CULL_FACE);
                    GL11.glDisable(GL11.GL_BLEND);
                    GL11.glColorMask(true, true, true, true);
                    GL11.glDepthMask(false);
                    GL15.glBindBuffer(GL30.GL_PIXEL_UNPACK_BUFFER, 0);
                    GL11.glViewport(0, 0, halfW, halfH);
                    GL30.glBindVertexArray(vao);
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);

                    GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
                    if (readFbo == 0) {
                        GL11.glReadBuffer(GL11.GL_BACK);
                    } else if (external) {
                        GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
                    }
                    GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fboA);
                    GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
                    GL30.glBlitFramebuffer(0, 0, viewportW, viewportH, 0, 0, halfW, halfH,
                            GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

                    // Overlay layers keep an unblurred copy of the current frame so non-panel
                    // pixels pass through untouched (no extra scrim or vignette).
                    if (li > 0 && copyTex > 0) {
                        GL13.glActiveTexture(GL13.GL_TEXTURE0);
                        GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyTex);
                        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
                        if (readFbo == 0) GL11.glReadBuffer(GL11.GL_BACK);
                        else GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
                        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, copyW, copyH);
                    }

                    // ---- 2. Wide gaussian-style blur, ping-ponging A <-> B. Ends in texA. ----
                    GL20.glUseProgram(blurProgram);
                    int blurTexLoc = GL20.glGetUniformLocation(blurProgram, "uTex");
                    int blurStepLoc = GL20.glGetUniformLocation(blurProgram, "uStep");
                    GL20.glUniform1i(blurTexLoc, 0);
                    GL13.glActiveTexture(GL13.GL_TEXTURE0);
                    for (int pass = 0; pass < styleBlurPasses; pass++) {
                        float f = 0.55f * (pass + 1);
                        runBlurPass(fboB, texA, f / halfW, 0f, blurStepLoc);
                        runBlurPass(fboA, texB, 0f, f / halfH, blurStepLoc);
                    }

                    // ---- 3. Upload panel data as a small float texture and composite. ----
                    int count = Math.min(layer.panels.size(), MAX_PANELS);
                    uploadPanelData(layer.panels, count);

                    GL13.glActiveTexture(GL13.GL_TEXTURE1);
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, dataTex);

                    GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
                    if (drawFbo != 0) GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
                    else GL11.glDrawBuffer(GL11.GL_BACK);
                    GL11.glViewport(0, 0, viewportW, viewportH);
                    GL20.glUseProgram(mainProgram);

                    GL20.glUniform2f(GL20.glGetUniformLocation(mainProgram, "uResolution"), viewportW, viewportH);
                    GL20.glUniform1f(GL20.glGetUniformLocation(mainProgram, "uScale"), (float) viewportW / (float) guiWidth);
                    GL20.glUniform1i(GL20.glGetUniformLocation(mainProgram, "uCount"), count);
                    GL20.glUniform1i(GL20.glGetUniformLocation(mainProgram, "uData"), 1);
                    GL20.glUniform1i(GL20.glGetUniformLocation(mainProgram, "uOverlay"), li == 0 ? 0 : 1);
                    GL20.glUniform1f(GL20.glGetUniformLocation(mainProgram, "uSat"), styleSaturation);
                    GL20.glUniform1f(GL20.glGetUniformLocation(mainProgram, "uRim"), styleRim);
                    GL20.glUniform1f(GL20.glGetUniformLocation(mainProgram, "uShadow"), styleShadow);
                    GL20.glUniform1f(GL20.glGetUniformLocation(mainProgram, "uSheen"), styleSheen);
                    GL20.glUniform1f(GL20.glGetUniformLocation(mainProgram, "uGlass"), styleGlass);

                    GL13.glActiveTexture(GL13.GL_TEXTURE0);
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, texA);
                    GL20.glUniform1i(GL20.glGetUniformLocation(mainProgram, "uBlurTex"), 0);

                    if (copyTex > 0) {
                        GL13.glActiveTexture(GL13.GL_TEXTURE2);
                        GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyTex);
                        GL20.glUniform1i(GL20.glGetUniformLocation(mainProgram, "uBaseTex"), 2);
                    }

                    GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
                    GL20.glUseProgram(0);
                }

                // ---- 4. Text + icon pass on top of this layer. ----
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
                if (drawFbo != 0) GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
                else GL11.glDrawBuffer(GL11.GL_BACK);
                GL11.glViewport(0, 0, viewportW, viewportH);
                drawTextPass(viewportW, viewportH, layer.texts, layer.tris);
            }
            if (external) {
                int err = GL11.glGetError();
                if (err != 0) System.err.println("[SuneLib] Liquid glass GL error: 0x" + Integer.toHexString(err));
            }
            return true;
        } catch (Throwable t) {
            System.err.println("[SuneLib] Liquid glass pass failed: " + t);
            t.printStackTrace();
            return false;
        } finally {
            state.restore();
        }
    }

    /** Resets client pixel-store state that other renderers may leave non-default. */
    private static void resetUnpackState() {
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_UNPACK_SWAP_BYTES, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_LSB_FIRST, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL11.glPixelStorei(GL13.GL_UNPACK_SKIP_IMAGES, 0);
    }

    private static void resetPackState() {
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL12.GL_PACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL12.GL_PACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_PACK_SWAP_BYTES, 0);
        GL11.glPixelStorei(GL11.GL_PACK_LSB_FIRST, 0);
        GL11.glPixelStorei(GL12.GL_PACK_IMAGE_HEIGHT, 0);
        GL11.glPixelStorei(GL13.GL_PACK_SKIP_IMAGES, 0);
    }

    private static int ensureExternalFbo(int textureId, int width, int height) {
        if (externalFbo < 0) {
            externalFbo = GL30.glGenFramebuffers();
            externalTexture = -1;
            externalW = -1;
            externalH = -1;
        }
        if (externalTexture != textureId || externalW != width || externalH != height) {
            int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, externalFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, textureId, 0);
            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                System.err.println("[SuneLib] Liquid glass target incomplete: 0x" + Integer.toHexString(status));
                return -1;
            }
            externalTexture = textureId;
            externalW = width;
            externalH = height;
        }
        return externalFbo;
    }

    private static void runBlurPass(int targetFbo, int sourceTex, float stepX, float stepY, int stepLoc) {
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, targetFbo);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, sourceTex);
        GL20.glUniform2f(stepLoc, stepX, stepY);
        GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
    }

    private static void uploadPanelData(List<GlassPanel> panels, int count) {
        DATA_BUFFER.clear();
        for (int i = 0; i < count; i++) {
            GlassPanel p = panels.get(i);
            // t0: rect
            DATA_BUFFER.put(p.x).put(p.y).put(p.w).put(p.h);
            // t1: radius, tintAlpha, tintR, tintG
            DATA_BUFFER.put(p.radius).put(p.tintAlpha).put(p.tintR).put(p.tintG);
            // t2: tintB, accentAlpha, accentR, accentG
            DATA_BUFFER.put(p.tintB).put(p.accentAlpha).put(p.accentR).put(p.accentG);
            // t3: accentB, rim, shadow, sheen
            DATA_BUFFER.put(p.accentB).put(p.rim).put(p.shadow).put(p.sheen);
            // t4: clip rect
            DATA_BUFFER.put(p.clipX1).put(p.clipY1).put(p.clipX2).put(p.clipY2);
            // t5: refraction, dispersion, thickness, flat
            DATA_BUFFER.put(p.refraction).put(p.dispersion).put(p.thickness).put(p.flat ? 1f : 0f);
            // t6: edgeAlpha, edgeR, edgeG, edgeB
            DATA_BUFFER.put(p.edgeAlpha).put(p.edgeR).put(p.edgeG).put(p.edgeB);
            // t7: shadowExpand, shadowOffsetY, tone, edgeWidth
            DATA_BUFFER.put(p.shadowExpand).put(p.shadowOffsetY).put(p.tone).put(p.edgeWidth);
        }
        int remaining = (MAX_PANELS - count) * TEXELS_PER_PANEL * 4;
        for (int i = 0; i < remaining; i++) DATA_BUFFER.put(0f);
        DATA_BUFFER.flip();

        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, dataTex);
        resetUnpackState();
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, TEXELS_PER_PANEL, MAX_PANELS,
                GL11.GL_RGBA, GL11.GL_FLOAT, DATA_BUFFER);
    }

    private static void ensureInitialized(int viewportW, int viewportH) {
        if (!initialized) {
            initialized = true;
            createPrograms();
            createQuad();
            createTextQuad();
            createDataTexture();
        }
        int halfW = Math.max(1, viewportW / 2);
        int halfH = Math.max(1, viewportH / 2);
        if (fboA < 0 || targetW != halfW || targetH != halfH) {
            createTargets(halfW, halfH);
        }
        if (copyTex < 0 || copyW != viewportW || copyH != viewportH) {
            if (copyTex < 0) copyTex = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyTex);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, viewportW, viewportH, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE,
                    (java.nio.ByteBuffer) null);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            copyW = viewportW;
            copyH = viewportH;
        }
    }

    private static void createDataTexture() {
        // Client pixel-store state left by other renderers (row length, skips, alignment) would make
        // glTexImage2D read past the client buffer; reset it and allocate the storage with no source.
        resetUnpackState();
        dataTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, dataTex);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, TEXELS_PER_PANEL, MAX_PANELS, 0,
                GL11.GL_RGBA, GL11.GL_FLOAT, (FloatBuffer) null);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
    }

    private static void createPrograms() {
        String vertex = """
                #version 150
                in vec2 aPos;
                out vec2 vUv;
                void main() {
                    vUv = aPos * 0.5 + 0.5;
                    gl_Position = vec4(aPos, 0.0, 1.0);
                }
                """;
        String blur = """
                #version 150
                uniform sampler2D uTex;
                uniform vec2 uStep;
                in vec2 vUv;
                out vec4 fragColor;
                void main() {
                    vec3 c = texture(uTex, vUv).rgb * 0.2270270270;
                    c += texture(uTex, vUv + uStep * 1.3846153846).rgb * 0.3162162162;
                    c += texture(uTex, vUv - uStep * 1.3846153846).rgb * 0.3162162162;
                    c += texture(uTex, vUv + uStep * 3.2307692308).rgb * 0.0702702703;
                    c += texture(uTex, vUv - uStep * 3.2307692308).rgb * 0.0702702703;
                    fragColor = vec4(c, 1.0);
                }
                """;
        String main = """
                #version 150
                uniform sampler2D uBlurTex;
                uniform sampler2D uData;
                uniform sampler2D uBaseTex;
                uniform vec2 uResolution;
                uniform float uScale;
                uniform int uCount;
                uniform int uOverlay;
                uniform float uSat;
                uniform float uRim;
                uniform float uShadow;
                uniform float uSheen;
                uniform float uGlass;
                out vec4 fragColor;

                const int MAX_PANELS = 160;

                float hash21(vec2 p) {
                    p = fract(p * vec2(123.34, 456.21));
                    p += dot(p, p + 45.32);
                    return fract(p.x * p.y);
                }

                float sdRoundBox(vec2 p, vec2 b, float r) {
                    r = min(r, min(b.x, b.y));
                    vec2 q = abs(p) - b + r;
                    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
                }

                vec2 roundBoxNormal(vec2 p, vec2 b, float r) {
                    float e = 0.75;
                    float dx = sdRoundBox(p + vec2(e, 0.0), b, r) - sdRoundBox(p - vec2(e, 0.0), b, r);
                    float dy = sdRoundBox(p + vec2(0.0, e), b, r) - sdRoundBox(p - vec2(0.0, e), b, r);
                    vec2 g = vec2(dx, dy);
                    float len = length(g);
                    if (len < 1e-5) return vec2(0.0, 1.0);
                    return g / len;
                }

                // uv is top-left anchored.
                vec3 sceneAt(vec2 uv) {
                    vec3 c = texture(uBlurTex, vec2(clamp(uv.x, 0.0, 1.0), 1.0 - clamp(uv.y, 0.0, 1.0))).rgb;
                    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
                    return mix(vec3(l), c, uSat);
                }

                void main() {
                    vec2 frag = gl_FragCoord.xy;
                    vec2 pt = vec2(frag.x, uResolution.y - frag.y);
                    vec2 uv = pt / uResolution;
                    float S = max(uScale, 0.25);

                    // ---- Backdrop: blurred game frame + neutral dark scrim (overlay passes copy through) ----
                    vec3 scene = sceneAt(uv);
                    vec3 col;
                    if (uOverlay == 1) {
                        col = texture(uBaseTex, vec2(clamp(uv.x, 0.0, 1.0), 1.0 - clamp(uv.y, 0.0, 1.0))).rgb;
                    } else {
                        col = scene * 0.56 + vec3(0.010, 0.011, 0.014);
                    }

                    for (int i = 0; i < MAX_PANELS; i++) {
                        if (i >= uCount) break;
                        vec4 t0 = texelFetch(uData, ivec2(0, i), 0);
                        vec2 hs = t0.zw * S * 0.5;
                        vec2 ctr = (t0.xy + t0.zw * 0.5) * S;
                        vec2 q = pt - ctr;
                        vec4 t3 = texelFetch(uData, ivec2(3, i), 0);
                        vec4 t7 = texelFetch(uData, ivec2(7, i), 0);
                        float shadowA = t3.z * uShadow;
                        float shReach = shadowA > 0.001 ? (t7.x * 2.2 + abs(t7.y)) : 0.0;
                        if (abs(q.x) > hs.x + (shReach + 2.0) * S || abs(q.y) > hs.y + (shReach + 2.0) * S) continue;

                        // Optional clip rectangle (scrolling lists).
                        vec4 clipR = texelFetch(uData, ivec2(4, i), 0);
                        float clipMask = 1.0;
                        if (clipR.z > clipR.x && clipR.w > clipR.y) {
                            vec2 cmin = clipR.xy * S;
                            vec2 cmax = clipR.zw * S;
                            float cmx = smoothstep(cmin.x - 0.7, cmin.x + 0.7, pt.x) * (1.0 - smoothstep(cmax.x - 0.7, cmax.x + 0.7, pt.x));
                            float cmy = smoothstep(cmin.y - 0.7, cmin.y + 0.7, pt.y) * (1.0 - smoothstep(cmax.y - 0.7, cmax.y + 0.7, pt.y));
                            clipMask = cmx * cmy;
                            if (clipMask <= 0.001) continue;
                        }

                        vec4 t1 = texelFetch(uData, ivec2(1, i), 0);
                        float rad = min(t1.x * S, min(hs.x, hs.y));

                        // Soft outer shadow (expand + vertical offset).
                        if (shadowA > 0.001) {
                            float ex = max(t7.x * S, 1.0);
                            float off = t7.y * S;
                            float sdSh = sdRoundBox(q - vec2(0.0, off), hs + ex, rad + ex);
                            float reach = ex * 2.4 + S;
                            if (sdSh < reach) {
                                float fall = 1.0 - clamp(sdSh / reach, 0.0, 1.0);
                                fall = fall * fall * (3.0 - 2.0 * fall);
                                col *= 1.0 - shadowA * fall;
                            }
                        }

                        float d = sdRoundBox(q, hs, rad);
                        if (d > 1.2) continue;
                        float cover = clamp(0.5 - d, 0.0, 1.0) * clipMask;
                        if (cover <= 0.001) continue;

                        float inside = max(-d, 0.0);
                        vec2 n2 = roundBoxNormal(q, hs, rad);
                        float topness = clamp(-n2.y * 0.5 + 0.5, 0.0, 1.0);
                        float topFrac = clamp((q.y + hs.y) / max(2.0 * hs.y, 1.0), 0.0, 1.0);

                        vec4 t2 = texelFetch(uData, ivec2(2, i), 0);
                        vec4 t5 = texelFetch(uData, ivec2(5, i), 0);
                        vec4 t6 = texelFetch(uData, ivec2(6, i), 0);
                        vec3 tint = vec3(t1.z, t1.w, t2.x);
                        float tintAlpha = clamp(t1.y, 0.0, 1.0);
                        float accentA = clamp(t2.y, 0.0, 1.0);
                        vec3 accent = vec3(t2.z, t2.w, t3.x);
                        float rimA = t3.y * uRim;
                        float sheenA = t3.w * uSheen;
                        vec3 edge = vec3(t6.y, t6.z, t6.w);
                        float edgeA = t6.x;

                        if (t5.w > 0.5) {
                            // ---- Flat glass-tinted surface (cards, rows, chips) ----
                            vec3 surface = mix(col, tint, tintAlpha);
                            surface += vec3(1.0) * sheenA * 0.035 * (1.0 - topFrac) * (1.0 - topFrac);
                            if (accentA > 0.001) {
                                float aw = max(t7.w * S * 3.5, 1.0);
                                surface += accent * accentA * exp(-inside / aw) * 0.45;
                            }
                            float ew = max(t7.w * S, 0.8);
                            float stroke = 1.0 - smoothstep(ew * 0.35, ew + 0.6, inside);
                            surface = mix(surface, edge, stroke * edgeA);
                            col = mix(col, surface, cover);
                        } else {
                            // ---- Liquid glass surface ----
                            float strength = t5.x;
                            float disp = t5.y;
                            float th = t5.z * S;
                            float bend = 0.0;
                            vec2 uvRefr = uv;
                            if (strength > 0.001 && th > 0.5) {
                                bend = exp(-inside / max(th * 0.55, 1.0));
                                uvRefr = uv + n2 * (bend * th * 0.34 * strength) / uResolution;
                            }
                            vec3 frost;
                            if (uGlass < 0.5) {
                                frost = vec3(0.040, 0.045, 0.058);
                            } else {
                                vec3 sG = sceneAt(uvRefr);
                                frost = sG;
                                if (disp > 0.001 && bend > 0.002) {
                                    vec2 dshift = n2 * (bend * th * 0.10 * strength * disp) / uResolution;
                                    frost = vec3(sceneAt(uvRefr + dshift).r, sG.g, sceneAt(uvRefr - dshift).b);
                                }
                            }

                            // Tone compression keeps the refracted backdrop inside a calm range.
                            float toneK = clamp(t7.z, 0.0, 1.0);
                            if (toneK > 0.001) {
                                float luma = dot(frost, vec3(0.2126, 0.7152, 0.0722));
                                float lo = 0.02;
                                float hi = 0.34;
                                float soft = lo + (hi - lo) * (luma / (luma + (hi - lo) * 0.55));
                                vec3 toned = vec3(soft) + (frost - vec3(luma)) * 1.30;
                                frost = mix(frost, max(toned, 0.0), toneK);
                            }

                            vec3 body = mix(frost, tint, tintAlpha);

                            // Inner rim light, top-biased, plus crisp Apple-style bevel & lower bounce glow.
                            float ring = exp(-inside / max(1.0 * S, 0.75));
                            float glow = exp(-inside / max(7.0 * S, 1.0));
                            float bottomness = clamp(n2.y * 0.5 + 0.5, 0.0, 1.0);
                            body += vec3(1.0) * rimA * (ring * (0.045 + 0.28 * topness + 0.08 * bottomness) + glow * (0.012 + 0.075 * topness));
                            float hiLine = smoothstep(0.45, 1.0, topness) * ring;
                            body += vec3(1.0) * hiLine * 0.22 * rimA;

                            // Inner shading + top specular sheen.
                            body *= 1.0 - (1.0 - topness) * glow * 0.09 * sheenA;
                            body += vec3(1.0) * (1.0 - smoothstep(0.0, 0.48, topFrac)) * 0.05 * sheenA;
                            body += vec3(1.0) * smoothstep(0.70, 1.0, topFrac) * ring * 0.09 * sheenA;

                            // Accent glow on active controls.
                            body += accent * accentA * (ring * 0.55 + glow * 0.20);

                            // Crisp outline (darker at the bottom, lighter on top).
                            float ew = max(t7.w * S, 0.8);
                            float line = 1.0 - smoothstep(ew * 0.4, ew + 0.6, inside);
                            float lineA = edgeA * mix(1.0, 0.72, topness) * line;
                            body = mix(body, edge, lineA);

                            col = mix(col, body, cover);
                        }
                    }

                    // Subtle vignette + dithering to avoid banding in dark gradients.
                    if (uOverlay == 0) {
                        vec2 v = (uv - 0.5) * vec2(1.04, 1.0);
                        col *= 1.0 - smoothstep(0.35, 0.98, length(v)) * 0.18;
                        col += (hash21(frag) - 0.5) / 255.0;
                    }
                    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
                }
                """;
        String textVert = """
                #version 150
                in vec2 aPos;
                in vec2 aUv;
                in vec4 aColor;
                out vec2 vUv;
                out vec4 vColor;
                void main() {
                    vUv = aUv;
                    vColor = aColor;
                    gl_Position = vec4(aPos, 0.0, 1.0);
                }
                """;
        String textFrag = """
                #version 150
                uniform sampler2D uTex;
                in vec2 vUv;
                in vec4 vColor;
                out vec4 fragColor;
                void main() {
                    float a = texture(uTex, vUv).r;
                    fragColor = vec4(vColor.rgb, vColor.a * a);
                }
                """;
        String shapeVert = """
                #version 150
                in vec2 aPos;
                in vec4 aColor;
                out vec4 vColor;
                void main() {
                    vColor = aColor;
                    gl_Position = vec4(aPos, 0.0, 1.0);
                }
                """;
        String shapeFrag = """
                #version 150
                in vec4 vColor;
                out vec4 fragColor;
                void main() {
                    fragColor = vColor;
                }
                """;

        mainProgram = linkProgram(vertex, main, "liquid glass", new String[]{"aPos"});
        blurProgram = linkProgram(vertex, blur, "liquid glass blur", new String[]{"aPos"});
        textProgram = linkProgram(textVert, textFrag, "glass text", new String[]{"aPos", "aUv", "aColor"});
        shapeProgram = linkProgram(shapeVert, shapeFrag, "glass shape", new String[]{"aPos", "aColor"});
    }

    private static int linkProgram(String vertexSource, String fragmentSource, String label, String[] attributes) {
        int vs = compileShader(GL20.GL_VERTEX_SHADER, vertexSource, label + " vertex");
        int fs = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentSource, label + " fragment");
        if (vs < 0 || fs < 0) return -1;
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        for (int i = 0; i < attributes.length; i++) {
            GL20.glBindAttribLocation(program, i, attributes[i]);
        }
        GL30.glBindFragDataLocation(program, 0, "fragColor");
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
            System.err.println("[SuneLib] Failed to link " + label + " program: " + GL20.glGetProgramInfoLog(program));
            GL20.glDeleteProgram(program);
            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            return -1;
        }
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        return program;
    }

    private static int compileShader(int type, String source, String label) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            System.err.println("[SuneLib] Failed to compile " + label + " shader: " + GL20.glGetShaderInfoLog(shader));
            GL20.glDeleteShader(shader);
            return -1;
        }
        return shader;
    }

    private static void createQuad() {
        vao = GL30.glGenVertexArrays();
        vbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        FloatBuffer buffer = BufferUtils.createFloatBuffer(8);
        buffer.put(-1f).put(-1f).put(1f).put(-1f).put(-1f).put(1f).put(1f).put(1f);
        buffer.flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buffer, GL15.GL_STATIC_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    private static void createTextQuad() {
        // Text: position(2) + uv(2) + rgba(4) = 8 floats, stride 32 bytes.
        textVao = GL30.glGenVertexArrays();
        textVbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(textVao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, textVbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, 32L, GL15.GL_STREAM_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 32, 0L);
        GL20.glEnableVertexAttribArray(1);
        GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 32, 8L);
        GL20.glEnableVertexAttribArray(2);
        GL20.glVertexAttribPointer(2, 4, GL11.GL_FLOAT, false, 32, 16L);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);

        // Shapes: position(2) + rgba(4) = 6 floats, stride 24 bytes.
        shapeVao = GL30.glGenVertexArrays();
        shapeVbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(shapeVao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, shapeVbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, 24L, GL15.GL_STREAM_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 24, 0L);
        GL20.glEnableVertexAttribArray(1);
        GL20.glVertexAttribPointer(1, 4, GL11.GL_FLOAT, false, 24, 8L);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    // -----------------------------------------------------------------------
    // Text + icon pass
    // -----------------------------------------------------------------------

    private static void drawTextPass(int viewportW, int viewportH, List<TextOp> ops, List<Tri> tris) {
        if (ops.isEmpty() && tris.isEmpty()) return;
        if (textProgram < 0 && shapeProgram < 0) return;
        float S = (float) viewportW / (float) Math.max(1, guiWidth);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glColorMask(true, true, true, true);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL20.glBlendEquation(GL20.GL_FUNC_ADD);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(0, 0, viewportW, viewportH);

        if (!tris.isEmpty() && shapeProgram >= 0) {
            GL20.glUseProgram(shapeProgram);
            GL30.glBindVertexArray(shapeVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, shapeVbo);
            int count = 0;
            boolean curClipped = false;
            float cx1 = 0, cy1 = 0, cx2 = 0, cy2 = 0;
            for (Tri t : tris) {
                boolean clipped = t.clipX2 > t.clipX1;
                boolean changed = clipped != curClipped || (clipped && (t.clipX1 != cx1 || t.clipY1 != cy1 || t.clipX2 != cx2 || t.clipY2 != cy2));
                if (changed && count > 0) {
                    flushShapeBatch(shapeScratch, count);
                    count = 0;
                }
                if (changed) {
                    curClipped = clipped;
                    if (clipped) {
                        cx1 = t.clipX1; cy1 = t.clipY1; cx2 = t.clipX2; cy2 = t.clipY2;
                        applyScissor(cx1, cy1, cx2, cy2, S, viewportW, viewportH);
                    } else {
                        GL11.glScissor(0, 0, viewportW, viewportH);
                    }
                }
                if (shapeScratch.length < count + 18) shapeScratch = grow(shapeScratch, count + 18);
                count = putShapeVertex(shapeScratch, count, t.x1, t.y1, t.argb, viewportW, viewportH, S);
                count = putShapeVertex(shapeScratch, count, t.x2, t.y2, t.argb, viewportW, viewportH, S);
                count = putShapeVertex(shapeScratch, count, t.x3, t.y3, t.argb, viewportW, viewportH, S);
            }
            if (count > 0) flushShapeBatch(shapeScratch, count);
            GL11.glScissor(0, 0, viewportW, viewportH);
        }

        if (!ops.isEmpty() && textProgram >= 0) {
            GL20.glUseProgram(textProgram);
            GL20.glUniform1i(GL20.glGetUniformLocation(textProgram, "uTex"), 0);
            GL30.glBindVertexArray(textVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, textVbo);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);

            GlassText.Atlas curAtlas = null;
            float curCx1 = 0, curCy1 = 0, curCx2 = 0, curCy2 = 0;
            int count = 0; // floats in textScratch

            for (TextOp op : ops) {
                boolean clipped = op.clipX2 > op.clipX1;
                boolean scissorChanged = false;
                if (clipped) {
                    if (op.clipX1 != curCx1 || op.clipY1 != curCy1 || op.clipX2 != curCx2 || op.clipY2 != curCy2) {
                        scissorChanged = true;
                        curCx1 = op.clipX1; curCy1 = op.clipY1; curCx2 = op.clipX2; curCy2 = op.clipY2;
                    }
                } else if (curCx1 != 0f || curCy1 != 0f || curCx2 != 0f || curCy2 != 0f) {
                    scissorChanged = true;
                    curCx1 = curCy1 = curCx2 = curCy2 = 0f;
                }
                int px = clampI(Math.round(op.size * S), 7, 220);
                GlassText.Atlas atlas = GlassText.atlas(op.weight, px);
                boolean atlasChanged = atlas != curAtlas;
                if ((atlasChanged || scissorChanged) && count > 0) {
                    flushTextBatch(curAtlas, textScratch, count);
                    count = 0;
                }
                if (scissorChanged) {
                    if (clipped) applyScissor(curCx1, curCy1, curCx2, curCy2, S, viewportW, viewportH);
                    else GL11.glScissor(0, 0, viewportW, viewportH);
                }
                curAtlas = atlas;

                GlassText.FontData fd = GlassText.fontData(op.weight);
                if (fd == null) continue;
                float scale = GlassText.scalePhysical(op.weight, px);
                float ascent = GlassText.ascentPhysical(op.weight, px);
                float baseline = op.y * S + ascent;
                float penX = op.x * S;
                float cr = ((op.color >> 16) & 0xFF) / 255f;
                float cg = ((op.color >> 8) & 0xFF) / 255f;
                float cb = (op.color & 0xFF) / 255f;
                float ca = ((op.color >>> 24) & 0xFF) / 255f;
                if (ca <= 0.001f) continue;
                int prev = 0;
                int ci = 0;
                int cn = op.text.length();
                while (ci < cn) {
                    int cp = op.text.codePointAt(ci);
                    ci += Character.charCount(cp);
                    if (prev != 0) penX += GlassText.kernPhysical(fd, prev, cp, scale);
                    if (cp == '\n' || cp == '\r') {
                        prev = 0;
                        continue;
                    }
                    GlassText.Glyph g = atlas.glyph(cp);
                    if (g.hasBitmap) {
                        int gx = Math.round(penX + g.xoff);
                        int gy = Math.round(baseline + g.yoff);
                        if (textScratch.length < count + 48) textScratch = grow(textScratch, count + 48);
                        count = putTextQuad(textScratch, count, gx, gy, g.w, g.h,
                                atlas.u0(g), atlas.v0(g), atlas.u1(g), atlas.v1(g),
                                cr, cg, cb, ca, viewportW, viewportH);
                    }
                    penX += g.advance;
                    prev = cp;
                }
            }
            if (count > 0) flushTextBatch(curAtlas, textScratch, count);
            GL11.glScissor(0, 0, viewportW, viewportH);
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    private static void applyScissor(float x1, float y1, float x2, float y2, float S, int viewportW, int viewportH) {
        int sx0 = clampI(Math.round(x1 * S), 0, viewportW);
        int sx1 = clampI(Math.round(x2 * S), 0, viewportW);
        int syTop = clampI(Math.round(y1 * S), 0, viewportH);
        int syBottom = clampI(Math.round(y2 * S), 0, viewportH);
        int sw = Math.max(0, sx1 - sx0);
        int sh = Math.max(0, syBottom - syTop);
        GL11.glScissor(sx0, viewportH - syBottom, sw, sh);
    }

    private static void flushShapeBatch(float[] data, int floats) {
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, toBuffer(data, floats), GL15.GL_STREAM_DRAW);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, floats / 6);
    }

    private static void flushTextBatch(GlassText.Atlas atlas, float[] data, int count) {
        if (atlas == null || count <= 0) return;
        atlas.uploadIfDirty();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, atlas.texture);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, toBuffer(data, count), GL15.GL_STREAM_DRAW);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, count / 8);
    }

    private static int putTextQuad(float[] out, int i, int x, int y, int w, int h,
                                   float u0, float v0, float u1, float v1,
                                   float r, float g, float b, float a, int vw, int vh) {
        float x0 = (x / (float) vw) * 2f - 1f;
        float x1 = ((x + w) / (float) vw) * 2f - 1f;
        float y0 = 1f - (y / (float) vh) * 2f;
        float y1 = 1f - ((y + h) / (float) vh) * 2f;
        i = putVertex(out, i, x0, y0, u0, v0, r, g, b, a);
        i = putVertex(out, i, x1, y0, u1, v0, r, g, b, a);
        i = putVertex(out, i, x0, y1, u0, v1, r, g, b, a);
        i = putVertex(out, i, x1, y0, u1, v0, r, g, b, a);
        i = putVertex(out, i, x1, y1, u1, v1, r, g, b, a);
        i = putVertex(out, i, x0, y1, u0, v1, r, g, b, a);
        return i;
    }

    private static int putVertex(float[] out, int i, float x, float y, float u, float v, float r, float g, float b, float a) {
        out[i++] = x; out[i++] = y;
        out[i++] = u; out[i++] = v;
        out[i++] = r; out[i++] = g; out[i++] = b; out[i++] = a;
        return i;
    }

    private static int putShapeVertex(float[] out, int i, float gx, float gy, int argb, int vw, int vh, float s) {
        out[i++] = (gx * s / (float) vw) * 2f - 1f;
        out[i++] = 1f - (gy * s / (float) vh) * 2f;
        out[i++] = ((argb >> 16) & 0xFF) / 255f;
        out[i++] = ((argb >> 8) & 0xFF) / 255f;
        out[i++] = (argb & 0xFF) / 255f;
        out[i++] = ((argb >>> 24) & 0xFF) / 255f;
        return i;
    }

    private static FloatBuffer toBuffer(float[] data, int count) {
        FloatBuffer buf = stageBuffer;
        if (buf.capacity() < count) {
            buf = BufferUtils.createFloatBuffer(Math.max(count, buf.capacity() * 2));
            stageBuffer = buf;
        }
        buf.clear();
        buf.put(data, 0, count);
        buf.flip();
        return buf;
    }

    private static int clampI(int v, int lo, int hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    private static float[] grow(float[] arr, int needed) {
        float[] next = new float[Math.max(needed, arr.length * 2)];
        System.arraycopy(arr, 0, next, 0, arr.length);
        return next;
    }

    private static void createTargets(int width, int height) {
        deleteTargets();
        targetW = width;
        targetH = height;
        int[] a = createTarget(width, height);
        fboA = a[0];
        texA = a[1];
        int[] b = createTarget(width, height);
        fboB = b[0];
        texB = b[1];
    }

    private static int[] createTarget(int width, int height) {
        int tex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE,
                (java.nio.ByteBuffer) null);

        int fbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            System.err.println("[SuneLib] Liquid glass framebuffer incomplete: 0x" + Integer.toHexString(status));
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        return new int[]{fbo, tex};
    }

    private static void deleteTargets() {
        if (fboA >= 0) GL30.glDeleteFramebuffers(fboA);
        if (fboB >= 0) GL30.glDeleteFramebuffers(fboB);
        if (texA >= 0) GL11.glDeleteTextures(texA);
        if (texB >= 0) GL11.glDeleteTextures(texB);
        fboA = fboB = texA = texB = -1;
    }

    private record TextOp(String text, float x, float y, float size, int weight, int color,
                          float clipX1, float clipY1, float clipX2, float clipY2) {}

    private record Tri(float x1, float y1, float x2, float y2, float x3, float y3, int argb,
                       float clipX1, float clipY1, float clipX2, float clipY2) {}

    /** Snapshot of every GL state value touched by the compositor. */
    private static final class GLState {
        int drawFbo, readFbo, program, vao, arrayBuffer, activeTexture, readBuffer, drawBuffer;
        int unpackBuffer;
        int unpackRowLength, unpackSkipRows, unpackSkipPixels, unpackAlignment, unpackImageHeight, unpackSkipImages, unpackSwapBytes, unpackLsbFirst;
        int packRowLength, packSkipRows, packSkipPixels, packAlignment, packImageHeight, packSkipImages;
        int[] viewport = new int[4];
        int[] scissor = new int[4];
        int blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha, blendEqRgb, blendEqAlpha, depthFunc;
        boolean blend, depthTest, stencilTest, cullFace, scissorTest, depthMask;
        boolean[] colorMask = new boolean[4];
        int[] texture2d = new int[4];
        int[] samplers = new int[4];

        void capture() {
            drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            readFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
            readBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
            drawBuffer = GL11.glGetInteger(GL11.GL_DRAW_BUFFER);
            unpackBuffer = GL11.glGetInteger(GL30.GL_PIXEL_UNPACK_BUFFER_BINDING);
            unpackRowLength = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
            unpackSkipRows = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_ROWS);
            unpackSkipPixels = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_PIXELS);
            unpackAlignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
            unpackImageHeight = GL11.glGetInteger(GL12.GL_UNPACK_IMAGE_HEIGHT);
            unpackSkipImages = GL11.glGetInteger(GL13.GL_UNPACK_SKIP_IMAGES);
            unpackSwapBytes = GL11.glGetInteger(GL11.GL_UNPACK_SWAP_BYTES);
            unpackLsbFirst = GL11.glGetInteger(GL11.GL_UNPACK_LSB_FIRST);
            packRowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
            packSkipRows = GL11.glGetInteger(GL12.GL_PACK_SKIP_ROWS);
            packSkipPixels = GL11.glGetInteger(GL12.GL_PACK_SKIP_PIXELS);
            packAlignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
            packImageHeight = GL11.glGetInteger(GL12.GL_PACK_IMAGE_HEIGHT);
            packSkipImages = GL11.glGetInteger(GL13.GL_PACK_SKIP_IMAGES);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissor);
            blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
            blendEqRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
            blendEqAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
            depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
            blend = GL11.glIsEnabled(GL11.GL_BLEND);
            depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            stencilTest = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
            cullFace = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            scissorTest = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
            depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            int[] colorMaskInt = new int[4];
            GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMaskInt);
            for (int i = 0; i < 4; i++) colorMask[i] = colorMaskInt[i] != 0;
            for (int i = 0; i < texture2d.length; i++) {
                GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
                texture2d[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                samplers[i] = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
            }
            GL13.glActiveTexture(activeTexture);
        }

        void restore() {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
            GL11.glReadBuffer(readBuffer);
            GL11.glDrawBuffer(drawBuffer);
            GL15.glBindBuffer(GL30.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, unpackRowLength);
            GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, unpackSkipRows);
            GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, unpackSkipPixels);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, unpackAlignment);
            GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, unpackImageHeight);
            GL11.glPixelStorei(GL13.GL_UNPACK_SKIP_IMAGES, unpackSkipImages);
            GL11.glPixelStorei(GL11.GL_UNPACK_SWAP_BYTES, unpackSwapBytes);
            GL11.glPixelStorei(GL11.GL_UNPACK_LSB_FIRST, unpackLsbFirst);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, packRowLength);
            GL11.glPixelStorei(GL12.GL_PACK_SKIP_ROWS, packSkipRows);
            GL11.glPixelStorei(GL12.GL_PACK_SKIP_PIXELS, packSkipPixels);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, packAlignment);
            GL11.glPixelStorei(GL12.GL_PACK_IMAGE_HEIGHT, packImageHeight);
            GL11.glPixelStorei(GL13.GL_PACK_SKIP_IMAGES, packSkipImages);
            GL20.glUseProgram(program);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
            for (int i = 0; i < texture2d.length; i++) {
                GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture2d[i]);
                GL33.glBindSampler(i, samplers[i]);
            }
            GL13.glActiveTexture(activeTexture);
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GL11.glScissor(scissor[0], scissor[1], scissor[2], scissor[3]);
            GL14.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            GL20.glBlendEquationSeparate(blendEqRgb, blendEqAlpha);
            GL11.glDepthFunc(depthFunc);
            GL11.glColorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3]);
            GL11.glDepthMask(depthMask);
            setEnabled(GL11.GL_BLEND, blend);
            setEnabled(GL11.GL_DEPTH_TEST, depthTest);
            setEnabled(GL11.GL_STENCIL_TEST, stencilTest);
            setEnabled(GL11.GL_CULL_FACE, cullFace);
            setEnabled(GL11.GL_SCISSOR_TEST, scissorTest);
        }

        private static void setEnabled(int cap, boolean enabled) {
            if (enabled) GL11.glEnable(cap); else GL11.glDisable(cap);
        }
    }
}
