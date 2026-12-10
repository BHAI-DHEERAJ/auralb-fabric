package com.auralb.client.ui;

import com.auralb.client.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

/** Small immediate-mode 2D toolkit: rounded rects, gradients, outlines, scissor. */
public final class Render2D {

    private Render2D() {
    }

    public static void rect(DrawContext context, float x, float y, float w, float h, int color) {
        context.fill((int) x, (int) y, (int) (x + w), (int) (y + h), color);
    }

    public static void roundedRect(DrawContext context, float x, float y, float w, float h,
                                   float radius, int color) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(w);
        int ih = Math.round(h);
        int r = (int) Math.max(0, Math.min(radius, Math.min(iw, ih) / 2f));
        if (r <= 0) {
            context.fill(ix, iy, ix + iw, iy + ih, color);
            return;
        }

        // Centre block.
        context.fill(ix, iy + r, ix + iw, iy + ih - r, color);
        // Top and bottom straight strips between the corner arcs.
        context.fill(ix + r, iy, ix + iw - r, iy + r, color);
        context.fill(ix + r, iy + ih - r, ix + iw - r, iy + ih, color);

        // Corner arcs, one row at a time.
        for (int row = 0; row < r; row++) {
            int inset = inset(row, r);
            int left = ix + inset;
            int right = ix + iw - inset;
            context.fill(left, iy + row, right, iy + row + 1, color);
            context.fill(left, iy + ih - row - 1, right, iy + ih - row, color);
        }
    }

    public static void roundedGradient(DrawContext context, float x, float y, float w, float h,
                                       float radius, int topColor, int bottomColor) {
        int steps = Math.max(1, Math.round(h));
        for (int i = 0; i < steps; i++) {
            float t = steps == 1 ? 0f : i / (float) (steps - 1);
            int color = ColorUtil.lerp(topColor, bottomColor, t);
            float rowRadius = radius;
            if (i < radius) {
                int inset = inset(i, (int) radius);
                rowRadius = 0;
                context.fill((int) x + inset, (int) y + i,
                        (int) (x + w) - inset, (int) y + i + 1, color);
            } else if (i >= steps - radius) {
                int mirror = steps - 1 - i;
                int inset = inset(mirror, (int) radius);
                context.fill((int) x + inset, (int) y + i,
                        (int) (x + w) - inset, (int) y + i + 1, color);
            } else {
                context.fill((int) x, (int) y + i, (int) (x + w), (int) y + i + 1, color);
            }
            if (rowRadius > 0) {
                roundedRect(context, x, y + i, w, 1, 0, color);
            }
        }
    }

    public static void horizontalGradient(DrawContext context, float x, float y, float w, float h,
                                          int left, int right) {
        context.fillGradient((int) x, (int) y, (int) (x + w), (int) (y + h), left, right);
    }

    /** Soft drop shadow drawn as a handful of expanding translucent rings. */
    public static void shadow(DrawContext context, float x, float y, float w, float h,
                              float radius, int color, int spread) {
        for (int i = spread; i > 0; i--) {
            int alpha = ColorUtil.alpha(color) / (spread + 1);
            roundedRect(context, x - i, y - i, w + i * 2f, h + i * 2f, radius + i,
                    ColorUtil.withAlpha(color, alpha));
        }
    }

    public static void outline(DrawContext context, float x, float y, float w, float h,
                               float radius, float thickness, int color) {
        int t = Math.max(1, Math.round(thickness));
        // Top / bottom
        roundedRect(context, x, y, w, t, 0, color);
        roundedRect(context, x, y + h - t, w, t, 0, color);
        // Left / right
        roundedRect(context, x, y, t, h, 0, color);
        roundedRect(context, x + w - t, y, t, h, 0, color);
    }

    public static void gradientLine(DrawContext context, float x, float y, float w, int left, int right) {
        context.fillGradient((int) x, (int) y, (int) (x + w), (int) y + 1, left, right);
    }

    public static void enableScissor(DrawContext context, float x, float y, float w, float h) {
        context.enableScissor((int) x, (int) y, (int) (x + w), (int) (y + h));
    }

    public static void disableScissor(DrawContext context) {
        context.disableScissor();
    }

    private static int inset(int row, int radius) {
        float dy = radius - row - 0.5f;
        float dx = (float) Math.sqrt(Math.max(0f, radius * (float) radius - dy * dy));
        return Math.round(radius - dx);
    }
}
