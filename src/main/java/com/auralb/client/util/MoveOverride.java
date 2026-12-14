package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * Movement the client should pretend the player is holding, applied after vanilla reads the keys.
 *
 * <p>Two routes are used on purpose. The key mappings are held down, which vanilla reads by
 * itself, and the values are stored here for the keyboard hook. If the hook does not apply, the
 * key hold still moves the player.
 */
public final class MoveOverride {

    private static boolean active;
    private static float forward;
    private static float sideways;
    private static boolean jump;
    private static boolean sneak;
    private static boolean sprint;

    private MoveOverride() {
    }

    public static void set(float forward, float sideways, boolean jump, boolean sneak, boolean sprint) {
        MoveOverride.active = true;
        MoveOverride.forward = Math.max(-1f, Math.min(1f, forward));
        MoveOverride.sideways = Math.max(-1f, Math.min(1f, sideways));
        MoveOverride.jump = jump;
        MoveOverride.sneak = sneak;
        MoveOverride.sprint = sprint;
        holdKeys();
    }

    public static void forward(boolean jump, boolean sprint) {
        set(1f, 0f, jump, false, sprint);
    }

    public static void clear() {
        active = false;
        forward = 0f;
        sideways = 0f;
        jump = false;
        sneak = false;
        sprint = false;
        releaseKeys();
    }

    /** Holds the same keys vanilla would see, so walking does not depend on the mixin. */
    private static void holdKeys() {
        Options options = Minecraft.getInstance().options;
        if (options == null) {
            return;
        }
        options.keyUp.setDown(forward > 0.1f);
        options.keyDown.setDown(forward < -0.1f);
        options.keyLeft.setDown(sideways < -0.1f);
        options.keyRight.setDown(sideways > 0.1f);
        options.keyJump.setDown(jump);
        options.keyShift.setDown(sneak);
        options.keySprint.setDown(sprint && forward > 0.1f);
    }

    private static void releaseKeys() {
        Options options = Minecraft.getInstance().options;
        if (options == null) {
            return;
        }
        options.keyUp.setDown(false);
        options.keyDown.setDown(false);
        options.keyLeft.setDown(false);
        options.keyRight.setDown(false);
        options.keyJump.setDown(false);
        options.keyShift.setDown(false);
        options.keySprint.setDown(false);
    }

    public static boolean isActive() {
        return active;
    }

    public static float forward() {
        return forward;
    }

    public static float sideways() {
        return sideways;
    }

    public static boolean jump() {
        return jump;
    }

    public static boolean sneak() {
        return sneak;
    }

    public static boolean sprint() {
        return sprint;
    }
}
