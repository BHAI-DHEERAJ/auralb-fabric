package com.auralb.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Arrays;
import java.util.List;

public class ModeSetting extends Setting<String> {

    private final List<String> modes;

    public ModeSetting(String name, String defaultValue, String... modes) {
        super(name, defaultValue);
        this.modes = Arrays.asList(modes);
    }

    public List<String> getModes() {
        return modes;
    }

    public int getIndex() {
        int index = modes.indexOf(get());
        return index < 0 ? 0 : index;
    }

    public void setIndex(int index) {
        int wrapped = Math.floorMod(index, modes.size());
        set(modes.get(wrapped));
    }

    public void cycle(int direction) {
        setIndex(getIndex() + direction);
    }

    public boolean is(String mode) {
        return get().equalsIgnoreCase(mode);
    }

    @Override
    public void set(String value) {
        if (modes.contains(value)) {
            super.set(value);
        }
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive()) {
            String value = element.getAsString();
            if (modes.contains(value)) {
                set(value);
            }
        }
    }
}
