package com.sunelib.client.ui;

/**
 * Drawing surface handed to {@link SuneMenu}. Version adapters implement it on top of
 * {@code GuiGraphics} (1.21.x) or {@code GuiGraphicsExtractor} (26.x).
 */
public interface MenuCanvas {
    int textWidth(String text);

    int lineHeight();

    void text(String text, float x, float y, int argb, boolean shadow);

    void pushScissor(int x1, int y1, int x2, int y2);

    void popScissor();
}
