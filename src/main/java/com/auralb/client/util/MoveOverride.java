package com.auralb.client.util;

/** Movement the client should pretend the player is holding, applied after vanilla reads the keys. */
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
