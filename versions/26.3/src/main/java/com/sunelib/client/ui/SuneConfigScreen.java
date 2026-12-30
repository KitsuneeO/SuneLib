package com.sunelib.client.ui;

import com.sunelib.api.SuneConfig;
import com.sunelib.client.compat.ClientBridge;
import com.sunelib.client.compat.SdlKeyMap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Liquid-glass config screen for 26.3 (SDL input codes, 4-argument extract pipeline). */
public class SuneConfigScreen extends Screen {
    private final Screen parent;
    private final SuneMenu menu;

    public SuneConfigScreen(Screen parent, SuneConfig config) {
        super(Component.literal(config.displayName()));
        this.parent = parent;
        this.menu = new SuneMenu(config);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft != null && this.minecraft.level == null) {
            this.extractPanorama(graphics, partialTick);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        MenuCanvas canvas = new ExtractorCanvas(graphics, font);
        menu.queueGlass(width, height, mouseX, mouseY, canvas);
        graphics.blurBeforeThisStratum();
        // GuiRenderer.draw skips processBlurEffect() when no draws exist after the blur stratum.
        graphics.fill(0, 0, 1, 1, 0x01000000);
        menu.drawText(canvas);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (menu.mouseClicked(event.x(), event.y(), SdlKeyMap.mouseButton(event.button()))) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (menu.mouseReleased(event.x(), event.y(), SdlKeyMap.mouseButton(event.button()))) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (menu.mouseDragged(event.x(), event.y(), SdlKeyMap.mouseButton(event.button()))) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double delta = scrollY != 0.0 ? scrollY : scrollX;
        if (menu.mouseScrolled(mouseX, mouseY, delta)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (menu.keyPressed(SdlKeyMap.key(event.key()), 0, SdlKeyMap.modifiers(event.modifiers()))) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (menu.charTyped(event.codepoint())) return true;
        return super.charTyped(event);
    }

    @Override
    public void onClose() {
        menu.onClose();
        if (parent != null) {
            ClientBridge.setScreen(minecraft, parent);
        } else {
            super.onClose();
        }
    }

    @Override
    public void removed() {
        menu.onClose();
        super.removed();
    }

    private static final class ExtractorCanvas implements MenuCanvas {
        private final GuiGraphicsExtractor graphics;
        private final Font font;

        ExtractorCanvas(GuiGraphicsExtractor graphics, Font font) {
            this.graphics = graphics;
            this.font = font;
        }

        @Override
        public int textWidth(String text) {
            return font.width(text);
        }

        @Override
        public int lineHeight() {
            return font.lineHeight;
        }

        @Override
        public void text(String text, float x, float y, int argb, boolean shadow) {
            graphics.text(font, text, Math.round(x), Math.round(y), argb, shadow);
        }

        @Override
        public void pushScissor(int x1, int y1, int x2, int y2) {
            graphics.enableScissor(x1, y1, x2, y2);
        }

        @Override
        public void popScissor() {
            graphics.disableScissor();
        }
    }
}
