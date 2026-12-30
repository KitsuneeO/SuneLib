package com.sunelib.client.compat;

import com.sunelib.glass.GlassRenderer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;

/**
 * Flushes queued glass panels onto the main render target's OpenGL colour texture. Called from
 * the {@code GameRenderer.processBlurEffect} mixin once the vanilla blur has finished, when no
 * render pass is open. 26.4 made GlTexture package-private, so the public glId() method is
 * invoked reflectively (26.4 is unobfuscated, so the method name is stable).
 */
public final class RenderBridge {
    private RenderBridge() {}

    public static void flushDeferredGlass() {
        if (!GlassRenderer.hasPending()) return;
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget target = minecraft == null || minecraft.gameRenderer == null
                ? null
                : minecraft.gameRenderer.mainRenderTarget();
        if (target == null) {
            GlassRenderer.discardPending();
            return;
        }
        int textureId = glTextureId(target.getColorTexture());
        if (textureId <= 0) {
            System.err.println("[SuneLib] Main render target is not an OpenGL texture; skipping liquid glass.");
            GlassRenderer.discardPending();
            return;
        }
        GlassRenderer.flushPendingTo(textureId, target.width, target.height);
    }

    private static int glTextureId(GpuTexture texture) {
        if (texture == null) return -1;
        try {
            Method method = texture.getClass().getMethod("glId");
            method.setAccessible(true);
            Object value = method.invoke(texture);
            return value instanceof Integer id ? id : -1;
        } catch (Throwable t) {
            return -1;
        }
    }
}
