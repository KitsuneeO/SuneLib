package com.sunelib.client.compat;

import com.sunelib.glass.GlassRenderer;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.Minecraft;

/**
 * Flushes queued glass panels onto the main render target's OpenGL colour texture. Called from
 * the {@code GameRenderer.processBlurEffect} mixin once the vanilla blur has finished, when no
 * render pass is open.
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
        // Direct call (not reflection): Fabric remaps GlTexture#glId in production jars.
        if (texture instanceof GlTexture glTexture) {
            return glTexture.glId();
        }
        return -1;
    }
}
