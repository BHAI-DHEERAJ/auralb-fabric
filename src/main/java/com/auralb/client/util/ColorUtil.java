package com.auralb.client.util;

public final class ColorUtil {

    private ColorUtil() {
    }

    public static int argb(int alpha, int red, int green, int blue) {
        return (clamp(alpha) << 24) | (clamp(red) << 16) | (clamp(green) << 8) | clamp(blue);
    }

    public static int red(int color) {
        return (color >> 16) & 0xFF;
    }

    public static int green(int color) {
        return (color >> 8) & 0xFF;
    }

    public static int blue(int color) {
        return color & 0xFF;
    }

    public static int alpha(int color) {
        return (color >> 24) & 0xFF;
    }

    public static int withAlpha(int color, int alpha) {
        return (clamp(alpha) << 24) | (color & 0x00FFFFFF);
    }

    public static int withAlpha(int color, float alpha) {
        return withAlpha(color, (int) (clamp((int) (alpha * 255f))));
    }

    public static int multiplyAlpha(int color, float factor) {
        return withAlpha(color, (int) (alpha(color) * factor));
    }

    public static int lerp(int from, int to, float delta) {
        float t = Math.max(0f, Math.min(1f, delta));
        return argb(
                lerpChannel(alpha(from), alpha(to), t),
                lerpChannel(red(from), red(to), t),
                lerpChannel(green(from), green(to), t),
                lerpChannel(blue(from), blue(to), t)
        );
    }

    private static int lerpChannel(int from, int to, float t) {
        return Math.round(from + (to - from) * t);
    }

    public static int darken(int color, float factor) {
        return argb(alpha(color),
                (int) (red(color) * factor),
                (int) (green(color) * factor),
                (int) (blue(color) * factor));
    }

    public static int brighten(int color, float factor) {
        return argb(alpha(color),
                Math.min(255, (int) (red(color) * factor)),
                Math.min(255, (int) (green(color) * factor)),
                Math.min(255, (int) (blue(color) * factor)));
    }

    /** Smooth rainbow used for the GUI accent sweep. */
    public static int rainbow(long speed, float saturation, float brightness, int alpha) {
        float hue = (System.currentTimeMillis() % (long) speed) / (float) speed;
        return withAlpha(hsv(hue, saturation, brightness), alpha);
    }

    public static int hsv(float hue, float saturation, float brightness) {
        int i = (int) (hue * 6f) % 6;
        float f = hue * 6f - (int) (hue * 6f);
        float p = brightness * (1f - saturation);
        float q = brightness * (1f - f * saturation);
        float t = brightness * (1f - (1f - f) * saturation);
        float r;
        float g;
        float b;
        switch (i) {
            case 0 -> { r = brightness; g = t; b = p; }
            case 1 -> { r = q; g = brightness; b = p; }
            case 2 -> { r = p; g = brightness; b = t; }
            case 3 -> { r = p; g = q; b = brightness; }
            case 4 -> { r = t; g = p; b = brightness; }
            default -> { r = brightness; g = p; b = q; }
        }
        return argb(255, (int) (r * 255), (int) (g * 255), (int) (b * 255));
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
