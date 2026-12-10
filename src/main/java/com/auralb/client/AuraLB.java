package com.auralb.client;

import com.auralb.client.config.ConfigManager;
import com.auralb.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AuraLB implements ClientModInitializer {

    public static final String NAME = "AuraLB";
    public static final String VERSION = "1.0.0";
    public static final Logger LOGGER = LoggerFactory.getLogger("AuraLB");

    private static AuraLB instance;

    private final ModuleManager moduleManager;
    private final ConfigManager config;

    public AuraLB() {
        instance = this;
        this.config = new ConfigManager();
        this.moduleManager = new ModuleManager();
    }

    public static AuraLB get() {
        return instance;
    }

    public static void markDirty() {
        if (instance != null && instance.config != null) {
            instance.config.markDirty();
        }
    }

    public ModuleManager getModuleManager() {
        return moduleManager;
    }

    public ConfigManager getConfig() {
        return config;
    }

    @Override
    public void onInitializeClient() {
        config.load();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            moduleManager.onTick();
            config.tick();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> config.save());

        WorldRenderEvents.LAST.register(moduleManager::onWorldRender);
        HudRenderCallback.EVENT.register((context, tickCounter) ->
                moduleManager.onHudRender(context, tickCounter.getTickDelta(false)));

        LOGGER.info("{} {} loaded with {} modules", NAME, VERSION, moduleManager.getModules().size());
    }

    public static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }
}
