package com.sunelib.client.mixin;

import com.sunelib.client.compat.RenderBridge;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * On 1.21.6+ and 26.x screens only record their draw commands; Minecraft renders them later and
 * runs the vanilla blur post chain between the pre-blur and post-blur strata. SuneLib hooks the
 * return of that blur to composite its own glass pass onto the now-blurred main target, right
 * before the post-blur stratum (the menu text) is drawn on top.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "processBlurEffect", at = @At("RETURN"))
    private void sunelib$compositeLiquidGlass(CallbackInfo ci) {
        try {
            RenderBridge.flushDeferredGlass();
        } catch (Throwable t) {
            System.err.println("[SuneLib] Deferred liquid glass pass failed: " + t);
            t.printStackTrace();
        }
    }
}
