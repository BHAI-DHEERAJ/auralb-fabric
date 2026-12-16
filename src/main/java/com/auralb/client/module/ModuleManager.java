package com.auralb.client.module;

import com.auralb.client.module.modules.AntiAFK;
import com.auralb.client.module.modules.AutoQuiz;
import com.auralb.client.module.modules.AutoMLG;
import com.auralb.client.module.modules.AutoEat;
import com.auralb.client.module.modules.AutoMine;
import com.auralb.client.module.modules.AutoTotem;
import com.auralb.client.module.modules.Baritone;
import com.auralb.client.module.modules.AutoOre;
import com.auralb.client.module.modules.AutoSneak;
import com.auralb.client.module.modules.AutoTool;
import com.auralb.client.module.modules.AutoTunnel;
import com.auralb.client.module.modules.AutoBuild;
import com.auralb.client.module.modules.BlockESP;
import com.auralb.client.module.modules.Chat;
import com.auralb.client.module.modules.CleanSpace;
import com.auralb.client.module.modules.CobblestoneMiner;
import com.auralb.client.module.modules.WalkMiner;
import com.auralb.client.module.modules.ClickGuiModule;
import com.auralb.client.module.modules.Critical;
import com.auralb.client.module.modules.ESP;
import com.auralb.client.module.modules.EndPortalESP;
import com.auralb.client.module.modules.BoatFly;
import com.auralb.client.module.modules.EntityControl;
import com.auralb.client.module.modules.EntityFly;
import com.auralb.client.module.modules.Jesus;
import com.auralb.client.module.modules.EntitySpeed;
import com.auralb.client.module.modules.TimeChanger;
import com.auralb.client.module.modules.GlowESP;
import com.auralb.client.module.modules.SpawnerNametags;
import com.auralb.client.module.modules.LegitAutoTool;
import com.auralb.client.module.modules.NameProtect;
import com.auralb.client.module.modules.NetheriteFinder;
import com.auralb.client.module.modules.TpMacro;
import com.auralb.client.module.modules.AmethystBypass;
import com.auralb.client.module.modules.BetterSusChunk;
import com.auralb.client.module.modules.ChunkScanner;
import com.auralb.client.module.modules.ChunkFinder;
import com.auralb.client.module.modules.MediaBaseFinder;
import com.auralb.client.module.modules.PlayerBypass;
import com.auralb.client.module.modules.SusChunkFinder;
import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.Fov;
import com.auralb.client.module.modules.Fullbright;
import com.auralb.client.module.modules.Sprint;
import com.auralb.client.module.modules.XRay;
import com.auralb.client.module.modules.Zoom;
import com.auralb.client.module.modules.ItemESP;
import com.auralb.client.module.modules.Hud;
import com.auralb.client.module.modules.LogGrinder;
import com.auralb.client.module.modules.Nametags;
import com.auralb.client.module.modules.NoCameraClip;
import com.auralb.client.module.modules.NoBobbing;
import com.auralb.client.module.modules.RtpPlayerFinder;
import com.auralb.client.module.modules.RightClickSpam;
import com.auralb.client.module.modules.StorageESP;
import com.auralb.client.module.modules.SugarcaneFarm;
import com.auralb.client.module.modules.Tracer;
import com.auralb.client.module.modules.KillAura;
import com.auralb.client.module.modules.AutoCrystal;
import com.auralb.client.module.modules.LandMaker;
import com.auralb.client.module.modules.TriggerBot;
import com.auralb.client.module.modules.SpearFly;
import com.auralb.client.module.modules.WalkTo;
import com.auralb.client.module.modules.Waypoint;
import com.auralb.client.module.modules.ViewLock;
import com.auralb.client.util.HudText;
import com.auralb.client.util.WorldRender;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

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
        register(new KillAura());
        register(new AutoCrystal());
        register(new LandMaker());
        register(new SpearFly());
        register(new Critical());
        register(new Sprint());
        register(new AntiAFK());
        register(new AutoQuiz());
        register(new Chat());
        register(new AutoEat());
        register(new AutoMLG());
        register(new AutoTotem());
        register(new Baritone());
        register(new WalkTo());
        register(new AutoOre());
        register(new AutoMine());
        register(new AutoSneak());
        register(new AutoTool());
        register(new AutoTunnel());
        register(new AutoBuild());
        register(new RightClickSpam());
        register(new CleanSpace());
        register(new CobblestoneMiner());
        register(new WalkMiner());
        register(new ESP());
        register(new ItemESP());
        register(new Fullbright());
        register(new XRay());
        register(new Fov());
        register(new Zoom());
        register(new Freecam());
        register(new NoCameraClip());
        register(new TimeChanger());
        register(new GlowESP());
        register(new SpawnerNametags());
        register(new LegitAutoTool());
        register(new NameProtect());
        register(new NetheriteFinder());
        register(new TpMacro());
        register(new AmethystBypass());
        register(new BetterSusChunk());
        register(new ChunkScanner());
        register(new ChunkFinder());
        register(new MediaBaseFinder());
        register(new PlayerBypass());
        register(new SusChunkFinder());
        register(new EntityFly());
        register(new BoatFly());
        register(new EntityControl());
        register(new EntitySpeed());
        register(new Jesus());
        register(new Nametags());
        register(new NoBobbing());
        register(new StorageESP());
        register(new BlockESP());
        register(new EndPortalESP());
        register(new Tracer());
        register(new Waypoint());
        register(new ViewLock());
        register(new LogGrinder());
        register(new RtpPlayerFinder());
        register(new SugarcaneFarm());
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
        Minecraft mc = Minecraft.getInstance();

        for (Module module : modules) {
            int key = module.getKeybind();
            if (key == Module.UNBOUND) {
                continue;
            }
            boolean down = InputConstants.isKeyDown(key);
            if (module.isHoldMode()) {
                // Hold modules follow the key directly; they never toggle. A screen releases them.
                module.setEnabled(down && mc.gui.screen() == null);
                continue;
            }
            if (down && !heldKeys.contains(key)) {
                if (mc.gui.screen() == null) {
                    module.toggle();
                }
            }
            if (down) {
                heldKeys.add(key);
            } else {
                heldKeys.remove(key);
            }
        }

        if (mc.player == null || mc.level == null) {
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

    public void onWorldRender(LevelRenderContext context) {
        WorldRender.Frame frame = WorldRender.begin(context);
        for (Module module : modules) {
            if (!module.isEnabled() && !module.rendersAlways()) {
                continue;
            }
            try {
                module.onWorldRender(frame);
            } catch (Throwable ignored) {
            }
        }
        frame.flush();
    }

    public void onHudRender(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        float tickDelta = delta.getGameTimeDeltaPartialTick(false);
        for (Module module : modules) {
            if (!module.isEnabled()) {
                continue;
            }
            try {
                module.onHudRender(graphics, tickDelta);
            } catch (Throwable ignored) {
            }
        }
        try {
            HudText.render(graphics);
        } catch (Throwable ignored) {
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
