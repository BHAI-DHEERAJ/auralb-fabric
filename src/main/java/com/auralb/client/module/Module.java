package com.auralb.client.module;

import com.auralb.client.AuraLB;
import com.auralb.client.setting.Setting;
import com.auralb.client.util.WorldRender;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {

    /** InputConstants treats -1 as "no key". */
    public static final int UNBOUND = -1;

    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();

    private boolean enabled;
    private int keybind = UNBOUND;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    protected Minecraft mc() {
        return Minecraft.getInstance();
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public List<Setting<?>> getSettings() {
        return settings;
    }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public int getKeybind() {
        return keybind;
    }

    public void setKeybind(int keybind) {
        this.keybind = keybind;
        AuraLB.markDirty();
    }

    public boolean isBound() {
        return keybind != UNBOUND;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean state) {
        if (this.enabled == state) {
            return;
        }
        this.enabled = state;
        try {
            if (state) {
                onEnable();
            } else {
                onDisable();
            }
        } finally {
            AuraLB.markDirty();
            if (AuraLB.get() != null) {
                AuraLB.get().getModuleManager().onToggle(this);
            }
        }
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public boolean isVisible() {
        return true;
    }

    /** Hold modules are on only while their key is held (e.g. Zoom). */
    public boolean isHoldMode() {
        return false;
    }

    public void onEnable() {
    }

    public void onDisable() {
    }

    public void onTick() {
    }

    /** 3D pass. Primitives are queued on the frame and submitted once it is flushed. */
    public void onWorldRender(WorldRender.Frame frame) {
    }

    /** True when the module draws even while it is switched off (e.g. Waypoint markers). */
    public boolean rendersAlways() {
        return false;
    }

    /** HUD pass, useful for modules that draw on the 2D layer. */
    public void onHudRender(GuiGraphicsExtractor graphics, float tickDelta) {
    }

    /** Extra state that does not fit the flat setting list (e.g. per-block tables). */
    public com.google.gson.JsonObject saveExtra() {
        return null;
    }

    public void loadExtra(com.google.gson.JsonObject object) {
    }

    protected static String keyName(int key) {
        try {
            return InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
        } catch (Throwable ignored) {
            return "KEY";
        }
    }
}
