package com.auralb.client.util;

/** Frame-rate independent exponential smoothing for GUI animations. */
public final class Anim {

    private float value;
    private float target;
    private final float stiffness;
    private long lastUpdate = System.nanoTime();

    public Anim(float initial, float stiffness) {
        this.value = initial;
        this.target = initial;
        this.stiffness = stiffness;
    }

    public Anim(float initial) {
        this(initial, 14f);
    }

    public void set(float target) {
        this.target = target;
    }

    public void snap(float value) {
        this.value = value;
        this.target = value;
    }

    public float get() {
        return value;
    }

    public float getTarget() {
        return target;
    }

    public float update() {
        long now = System.nanoTime();
        float delta = Math.min(0.1f, (now - lastUpdate) / 1_000_000_000f);
        lastUpdate = now;
        float factor = 1f - (float) Math.exp(-stiffness * delta);
        value += (target - value) * factor;
        if (Math.abs(target - value) < 0.001f) {
            value = target;
        }
        return value;
    }

    public static float lerp(float from, float to, float delta) {
        return from + (to - from) * delta;
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
