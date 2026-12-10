package com.auralb.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class NumberSetting extends Setting<Double> {

    private final double min;
    private final double max;
    private final double step;
    private final int decimals;
    private final String suffix;

    public NumberSetting(String name, double defaultValue, double min, double max, double step, String suffix) {
        super(name, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step <= 0 ? 0.01 : step;
        this.suffix = suffix == null ? "" : suffix;
        this.decimals = decimalsFor(this.step);
    }

    public NumberSetting(String name, double defaultValue, double min, double max, double step) {
        this(name, defaultValue, min, max, step, "");
    }

    private static int decimalsFor(double step) {
        String text = String.valueOf(step);
        int dot = text.indexOf('.');
        return dot < 0 ? 0 : Math.min(6, text.length() - dot - 1);
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    public double getStep() {
        return step;
    }

    public String getSuffix() {
        return suffix;
    }

    public int getDecimals() {
        return decimals;
    }

    public int getInt() {
        return (int) Math.round(get());
    }

    public float getFloat() {
        return get().floatValue();
    }

    public long getLong() {
        return Math.round(get());
    }

    @Override
    public void set(Double value) {
        if (value == null) {
            return;
        }
        double stepped = Math.round(value / step) * step;
        stepped = Math.max(min, Math.min(max, stepped));
        super.set(stepped);
    }

    public void setFraction(double fraction) {
        set(min + (max - min) * Math.max(0.0, Math.min(1.0, fraction)));
    }

    @Override
    public double getProgress() {
        return (get() - min) / (max - min);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive()) {
            set(element.getAsDouble());
        }
    }
}
