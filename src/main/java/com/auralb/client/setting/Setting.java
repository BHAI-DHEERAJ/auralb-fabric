package com.auralb.client.setting;

import com.google.gson.JsonElement;

import java.util.function.Supplier;

/**
 * Base setting. Serialisation is delegated to the concrete type so config stays
 * a flat JSON object keyed by module name -> setting name.
 */
public abstract class Setting<T> {

    private final String name;
    private final String description;
    private T value;
    private Supplier<Boolean> visible = () -> true;
    private boolean expanded;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description == null ? "" : description;
        this.value = defaultValue;
        this.expanded = false;
    }

    protected Setting(String name, T defaultValue) {
        this(name, "", defaultValue);
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public T get() {
        return value;
    }

    public void set(T value) {
        this.value = value;
        onChanged();
        com.auralb.client.AuraLB.markDirty();
    }

    protected void onChanged() {
    }

    public Setting<T> visibleWhen(Supplier<Boolean> condition) {
        this.visible = condition;
        return this;
    }

    public boolean isVisible() {
        return visible.get();
    }

    public boolean isExpanded() {
        return expanded;
    }

    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }

    public abstract JsonElement toJson();

    public abstract void fromJson(JsonElement element);

    /** Convenience for GUI sliders: normalised 0..1 position of the value. */
    public double getProgress() {
        return 0.0;
    }
}
