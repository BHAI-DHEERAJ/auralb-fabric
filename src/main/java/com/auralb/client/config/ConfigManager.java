package com.auralb.client.config;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Module;
import com.auralb.client.module.modules.ClickGuiModule;
import com.auralb.client.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigManager {

    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Path path = FabricLoader.getInstance().getConfigDir().resolve("auralb.json");

    private boolean dirty;
    private int saveTicks;

    public void markDirty() {
        dirty = true;
        saveTicks = 40;
    }

    /** Called once per client tick; writes at most every two seconds while dirty. */
    public void tick() {
        if (!dirty) {
            return;
        }
        if (saveTicks-- > 0) {
            return;
        }
        save();
    }

    public void save() {
        JsonObject root = new JsonObject();
        root.addProperty("version", AuraLB.VERSION);
        JsonObject modules = new JsonObject();

        for (Module module : AuraLB.get().getModuleManager().getModules()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("enabled", module.isEnabled());
            entry.addProperty("key", module.getKeybind());

            JsonObject settings = new JsonObject();
            for (Setting<?> setting : module.getSettings()) {
                try {
                    settings.add(setting.getName(), setting.toJson());
                } catch (Throwable ignored) {
                }
            }
            entry.add("settings", settings);
            JsonObject extra = module.saveExtra();
            if (extra != null) {
                entry.add("extra", extra);
            }
            modules.add(module.getName(), entry);
        }
        root.add("modules", modules);

        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, gson.toJson(root), StandardCharsets.UTF_8);
            dirty = false;
        } catch (IOException e) {
            AuraLB.LOGGER.error("Could not write config", e);
        }
    }

    public void load() {
        if (!Files.exists(path)) {
            return;
        }
        try {
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
            if (!root.has("modules")) {
                return;
            }
            JsonObject modules = root.getAsJsonObject("modules");

            for (Module module : AuraLB.get().getModuleManager().getModules()) {
                if (!modules.has(module.getName())) {
                    continue;
                }
                JsonObject entry = modules.getAsJsonObject(module.getName());

                if (entry.has("key")) {
                    module.setKeybind(entry.get("key").getAsInt());
                }

                if (entry.has("settings")) {
                    JsonObject settings = entry.getAsJsonObject("settings");
                    for (Setting<?> setting : module.getSettings()) {
                        JsonElement value = settings.get(setting.getName());
                        if (value != null) {
                            try {
                                setting.fromJson(value);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }

                if (entry.has("extra") && entry.get("extra").isJsonObject()) {
                    try {
                        module.loadExtra(entry.getAsJsonObject("extra"));
                    } catch (Throwable ignored) {
                    }
                }

                boolean enabled = entry.has("enabled") && entry.get("enabled").getAsBoolean();
                // GUI and camera detach are session state, not saved state.
                if (enabled && !(module instanceof ClickGuiModule)
                        && !(module instanceof com.auralb.client.module.modules.Freecam)) {
                    module.setEnabled(true);
                }
            }
            dirty = false;
        } catch (Throwable e) {
            AuraLB.LOGGER.error("Could not read config", e);
        }
    }

    public Path getPath() {
        return path;
    }

    public void resetKeybinds() {
        for (Module module : AuraLB.get().getModuleManager().getModules()) {
            module.setKeybind(module instanceof ClickGuiModule
                    ? InputConstants.KEY_RSHIFT : Module.UNBOUND);
        }
        markDirty();
    }
}
