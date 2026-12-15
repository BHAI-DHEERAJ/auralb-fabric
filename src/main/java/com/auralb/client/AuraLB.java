package com.auralb.client;

import com.auralb.client.config.ConfigManager;
import com.auralb.client.module.ModuleManager;
import com.auralb.client.util.WorldRender;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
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
    @SuppressWarnings("unchecked")
    public void onInitializeClient() {
        config.load();
        WorldRender.init();
        com.auralb.client.command.CommandManager.init();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            moduleManager.onTick();
            config.tick();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> config.save());

        ClientReceiveMessageEvents.GAME.register((message, overlay) ->
                com.auralb.client.module.modules.AutoQuiz.handle(message));
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
                com.auralb.client.module.modules.AutoQuiz.handle(message));

        // Outgoing chat: the Chat module tags the line and masks blocked words before the packet.
        ClientSendMessageEvents.MODIFY_CHAT.register(
                com.auralb.client.module.modules.Chat::transform);

        // 26.x: geometry must be submitted before the level render pass opens. Submitting while the
        // pass is open makes the command encoder refuse vertex uploads and crashes the client.
        ((Event<LevelRenderEvents.CollectSubmits>) LevelRenderEvents.COLLECT_SUBMITS)
                .register(moduleManager::onWorldRender);

        // 26.x: HUD drawing is registered as a named HUD element.
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("auralb", "hud"),
                moduleManager::onHudRender);

        LOGGER.info("{} {} loaded with {} modules", NAME, VERSION, moduleManager.getModules().size());
    }

    public static Minecraft mc() {
        return Minecraft.getInstance();
    }
}
