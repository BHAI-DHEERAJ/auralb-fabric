package com.auralb.client.ui;

import com.auralb.client.util.ColorUtil;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small immediate-mode 2D toolkit: rounded rects, gradients, outlines, scissor. */
public final class Render2D {

    private Render2D() {
    }

    public static void rect(GuiGraphicsExtractor graphics, float x, float y, float w, float h, int color) {
        graphics.fill((int) x, (int) y, (int) (x + w), (int) (y + h), color);
    }

    public static void roundedRect(GuiGraphicsExtractor graphics, float x, float y, float w, float h,
                                   float radius, int color) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(w);
        int ih = Math.round(h);
        int r = (int) Math.max(0, Math.min(radius, Math.min(iw, ih) / 2f));
        if (r <= 0) {
            graphics.fill(ix, iy, ix + iw, iy + ih, color);
            return;
        }

        // Centre block.
        graphics.fill(ix, iy + r, ix + iw, iy + ih - r, color);
        // Top and bottom straight strips between the corner arcs.
        graphics.fill(ix + r, iy, ix + iw - r, iy + r, color);
        graphics.fill(ix + r, iy + ih - r, ix + iw - r, iy + ih, color);

        // Corner arcs, one row at a time.
        for (int row = 0; row < r; row++) {
            int inset = inset(row, r);
            int left = ix + inset;
            int right = ix + iw - inset;
            graphics.fill(left, iy + row, right, iy + row + 1, color);
            graphics.fill(left, iy + ih - row - 1, right, iy + ih - row, color);
        }
    }

    public static void roundedGradient(GuiGraphicsExtractor graphics, float x, float y, float w, float h,
                                       float radius, int topColor, int bottomColor) {
        int steps = Math.max(1, Math.round(h));
        int r = (int) Math.max(0, Math.min(radius, Math.min(w, h) / 2f));
        for (int i = 0; i < steps; i++) {
            float t = steps == 1 ? 0f : i / (float) (steps - 1);
            int color = ColorUtil.lerp(topColor, bottomColor, t);
            int inset = 0;
            if (i < r) {
                inset = inset(i, r);
            } else if (i >= steps - r) {
                inset = inset(steps - 1 - i, r);
            }
            graphics.fill((int) x + inset, (int) y + i, (int) (x + w) - inset, (int) y + i + 1, color);
        }
    }

    public static void horizontalGradient(GuiGraphicsExtractor graphics, float x, float y, float w, float h,
                                          int left, int right) {
        graphics.fillGradient((int) x, (int) y, (int) (x + w), (int) (y + h), left, right);
    }

    /** Soft drop shadow drawn as a handful of expanding translucent rings. */
    public static void shadow(GuiGraphicsExtractor graphics, float x, float y, float w, float h,
                              float radius, int color, int spread) {
        for (int i = spread; i > 0; i--) {
            int alpha = ColorUtil.alpha(color) / (spread + 1);
            roundedRect(graphics, x - i, y - i, w + i * 2f, h + i * 2f, radius + i,
                    ColorUtil.withAlpha(color, alpha));
        }
    }

    public static void outline(GuiGraphicsExtractor graphics, float x, float y, float w, float h,
                               float radius, float thickness, int color) {
        int t = Math.max(1, Math.round(thickness));
        // Top / bottom
        roundedRect(graphics, x, y, w, t, 0, color);
        roundedRect(graphics, x, y + h - t, w, t, 0, color);
        // Left / right
        roundedRect(graphics, x, y, t, h, 0, color);
        roundedRect(graphics, x + w - t, y, t, h, 0, color);
    }

    public static void gradientLine(GuiGraphicsExtractor graphics, float x, float y, float w, int left, int right) {
        graphics.fillGradient((int) x, (int) y, (int) (x + w), (int) y + 1, left, right);
    }

    public static void enableScissor(GuiGraphicsExtractor graphics, float x, float y, float w, float h) {
        graphics.enableScissor((int) x, (int) y, (int) (x + w), (int) (y + h));
    }

    public static void disableScissor(GuiGraphicsExtractor graphics) {
        graphics.disableScissor();
    }

    private static int inset(int row, int radius) {
        float dy = radius - row - 0.5f;
        float dx = (float) Math.sqrt(Math.max(0f, radius * (float) radius - dy * dy));
        return Math.round(radius - dx);
    }
}
