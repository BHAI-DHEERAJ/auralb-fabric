package com.auralb.client.util;

import net.minecraft.client.Minecraft;

/**
 * Distance gate shared by the render modules.
 *
 * <p>"Infinite" does not invent data: entities and block entities only exist client-side once
 * the server has sent their chunk, so infinite means "no distance clamp at all" over everything
 * the client already knows. Chunk scanners still need a numeric radius, so they use the loaded
 * chunk window instead of the distance slider.
 */
public final class Range {

    private Range() {
    }

    /** Distance gate for entity walks. Infinite returns MAX_VALUE, so {@code dist > max} never fires. */
    public static double max(boolean infinite, double slider) {
        return infinite ? Double.MAX_VALUE : slider;
    }

    /** Chunk radius for scanners: the whole loaded window when infinite, slider blocks otherwise. */
    public static int chunkRadius(boolean infinite, double slider) {
        if (!infinite) {
            return Math.max(1, (int) Math.ceil(slider / 16.0) + 1);
        }
        Minecraft mc = Minecraft.getInstance();
        int chunks = mc.options == null ? 8 : mc.options.getEffectiveRenderDistance();
        return Math.max(1, chunks + 2);
    }
}
