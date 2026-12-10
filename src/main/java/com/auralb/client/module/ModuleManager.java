package com.auralb.client.module;

import com.auralb.client.module.modules.AutoMine;
import com.auralb.client.module.modules.ClickGuiModule;
import com.auralb.client.module.modules.ESP;
import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.Fullbright;
import com.auralb.client.module.modules.Hud;
import com.auralb.client.module.modules.Nametags;
import com.auralb.client.module.modules.StorageESP;
import com.auralb.client.module.modules.Tracer;
import com.auralb.client.module.modules.TriggerBot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModuleManager {

    private final List<Module> modules = new ArrayList<>();
    private final Map<Category, List<Module>> byCategory = new EnumMap<>(Category.class);
    private final Set<Integer> heldKeys = new HashSet<>();

    public ModuleManager() {
        for (Category category : Category.values()) {
            byCategory.put(category, new ArrayList<>());
        }

        register(new TriggerBot());
        register(new AutoMine());
        register(new ESP());
        register(new Fullbright());
        register(new Freecam());
        register(new Nametags());
        register(new StorageESP());
        register(new Tracer());
        register(new Hud());
        register(new ClickGuiModule());
    }

    public void register(Module module) {
        modules.add(module);
        byCategory.get(module.getCategory()).add(module);
    }

    public List<Module> getModules() {
        return modules;
    }

    public List<Module> getModules(Category category) {
        return byCategory.get(category);
    }

    public Module get(String name) {
        for (Module module : modules) {
            if (module.getName().equalsIgnoreCase(name)) {
                return module;
            }
        }
        return null;
    }

    public <T extends Module> T get(Class<T> type) {
        for (Module module : modules) {
            if (type.isInstance(module)) {
                return type.cast(module);
            }
        }
        return null;
    }

    public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.getWindow() != null) {
            long handle = mc.getWindow().getHandle();
            for (Module module : modules) {
                int key = module.getKeybind();
                if (key == GLFW.GLFW_KEY_UNKNOWN) {
                    continue;
                }
                boolean down = InputUtil.isKeyPressed(handle, key);
                if (down && !heldKeys.contains(key)) {
                    if (mc.currentScreen == null) {
                        module.toggle();
                    }
                }
                if (down) {
                    heldKeys.add(key);
                } else {
                    heldKeys.remove(key);
                }
            }
        }

        if (mc.player == null || mc.world == null) {
            return;
        }
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onTick();
                } catch (Throwable ignored) {
                    // A single module must not take the tick loop down with it.
                }
            }
        }
    }

    public void onWorldRender(WorldRenderContext context) {
        for (Module module : modules) {
            if (!module.isEnabled()) {
                continue;
            }
            try {
                module.onWorldRender(context);
            } catch (Throwable ignored) {
            }
        }
    }

    public void onHudRender(DrawContext context, float tickDelta) {
        for (Module module : modules) {
            if (!module.isEnabled()) {
                continue;
            }
            try {
                module.onHudRender(context, tickDelta);
            } catch (Throwable ignored) {
            }
        }
    }

    public void onToggle(Module module) {
        if (module instanceof ClickGuiModule gui && gui.isEnabled()) {
            gui.open();
        }
    }

    public void resetHeldKeys() {
        heldKeys.clear();
    }
}
