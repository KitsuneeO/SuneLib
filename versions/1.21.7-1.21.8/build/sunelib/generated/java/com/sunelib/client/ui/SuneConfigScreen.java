package com.sunelib.client.ui;

import com.sunelib.api.SuneConfig;
import com.sunelib.client.compat.ClientBridge;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Liquid-glass config screen for 1.21.6 - 1.21.8 (primitive input, deferred GuiGraphics). */
public class SuneConfigScreen extends Screen {
    private final Screen parent;
    private final SuneMenu menu;

    public SuneConfigScreen(Screen parent, SuneConfig config) {
        super(Component.literal(config.displayName()));
        this.parent = parent;
        this.menu = new SuneMenu(config);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft != null && this.minecraft.level == null) {
            this.renderPanorama(graphics, partialTick);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        MenuCanvas canvas = new GraphicsCanvas(graphics, font);
        menu.queueGlass(width, height, mouseX, mouseY, canvas);
        graphics.blurBeforeThisStratum();
        // GuiRenderer.draw skips processBlurEffect() when no draws exist after the blur stratum.
        graphics.fill(0, 0, 1, 1, 0x01000000);
        menu.drawText(canvas);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (menu.mouseClicked(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (menu.mouseReleased(mouseX, mouseY, button)) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (menu.mouseDragged(mouseX, mouseY, button)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double delta = scrollY != 0.0 ? scrollY : scrollX;
        if (menu.mouseScrolled(mouseX, mouseY, delta)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (menu.keyPressed(keyCode, scanCode, modifiers)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (menu.charTyped(codePoint)) return true;
        return super.charTyped(codePoint, modifiers);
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

    private static final class GraphicsCanvas implements MenuCanvas {
        private final GuiGraphics graphics;
        private final Font font;

        GraphicsCanvas(GuiGraphics graphics, Font font) {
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
            graphics.drawString(font, text, Math.round(x), Math.round(y), argb, shadow);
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
