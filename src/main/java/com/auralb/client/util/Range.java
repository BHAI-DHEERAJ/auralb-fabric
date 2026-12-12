package com.auralb.client.util;

import net.minecraft.client.Minecraft;

/**
 * Distance gate shared by the render modules.
 *
 * <p>Every loaded chunk is already in memory, so an ESP that only looks 48 blocks out is
 * throwing visibility away for nothing. With "Render Distance" on, the gate becomes the whole
 * loaded view: the effective render distance in chunks, converted to blocks, plus a margin so
 * the outermost chunk's far corner still counts.
 */
public final class Range {

    private Range() {
    }

    public static double max(boolean renderDistance, double slider) {
        if (!renderDistance) {
            return slider;
        }
        Minecraft mc = Minecraft.getInstance();
        int chunks = mc.options == null ? 8 : mc.options.getEffectiveRenderDistance();
        return Math.max(slider, chunks * 16.0 + 32.0);
    }

    public static double squared(double distance) {
        return distance * distance;
    }
}
