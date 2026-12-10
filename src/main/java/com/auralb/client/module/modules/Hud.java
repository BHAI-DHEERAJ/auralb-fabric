package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.ui.Render2D;
import com.auralb.client.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Hud extends Module {

    private final BoolSetting watermark = add(new BoolSetting("Watermark", true));
    private final BoolSetting arrayList = add(new BoolSetting("ArrayList", true));
    private final BoolSetting info = add(new BoolSetting("FPS / Ping", true));
    private final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.6, 2.0, 0.05));
    private final NumberSetting opacity = add(new NumberSetting("Glass Opacity", 0.62, 0.0, 1.0, 0.01));
    private final ColorSetting accent = add(new ColorSetting("Accent", 0xFF7AA2FF));

    public Hud() {
        super("HUD", "Watermark and the live module list.", Category.CLIENT);
    }

    private int accentColor() {
        return accent.getArgb();
    }

    @Override
    public void onHudRender(DrawContext context, float tickDelta) {
        if (mc().player == null || mc().options.hudHidden) {
            return;
        }
        float s = scale.getFloat();
        int accent = accentColor();
        int glass = ColorUtil.withAlpha(0xFF11151E,
                (float) (ColorUtil.alpha(0xFF11151E) / 255f * opacity.get()));

        context.getMatrices().push();
        context.getMatrices().scale(s, s, 1f);

        int screenW = (int) (context.getScaledWindowWidth() / s);

        if (watermark.get()) {
            String name = "AuraLB";
            String version = "1.0.0";
            int nameW = mc().textRenderer.getWidth(name);
            int versionW = mc().textRenderer.getWidth(version);
            float x = 8;
            float y = 8;
            float w = nameW + versionW + 24;
            float h = 20;

            Render2D.roundedRect(context, x, y, w, h, 6, glass);
            Render2D.outline(context, x, y, w, h, 6, 1, 0x22FFFFFF);
            Render2D.rect(context, x + 8, y + 5, 2, h - 10, accent);
            context.drawText(mc().textRenderer, name, (int) x + 14, (int) y + 6, accent, true);
            context.drawText(mc().textRenderer, version, (int) x + 16 + nameW, (int) y + 6,
                    0xFF66708A, false);
        }

        if (arrayList.get()) {
            List<Module> enabled = new ArrayList<>();
            for (Module module : com.auralb.client.AuraLB.get().getModuleManager().getModules()) {
                if (module.isEnabled() && !module.getName().equals("HUD") && !module.getName().equals("ClickGUI")) {
                    enabled.add(module);
                }
            }
            enabled.sort(Comparator.comparingInt((Module m) -> mc().textRenderer.getWidth(m.getName()))
                    .reversed());

            float y = watermark.get() ? 34 : 8;
            for (Module module : enabled) {
                String label = module.getName();
                int textW = mc().textRenderer.getWidth(label);
                float w = textW + 16;
                float x = screenW - w - 6;
                float h = 14;

                Render2D.rect(context, x + w - 2, y + 2, 1, h - 4, accent);
                Render2D.roundedGradient(context, x, y, w, h, 3,
                        ColorUtil.withAlpha(0xFF1A2030, opacity.get().floatValue()),
                        ColorUtil.withAlpha(0xFF11151E, (float) (opacity.get() * 0.9)));
                context.drawText(mc().textRenderer, label, (int) (x + 12), (int) (y + 3),
                        0xFFF2F5FA, true);
                y += h + 2;
            }
        }

        if (info.get()) {
            String fps = mc().getCurrentFps() + " fps";
            String ping = ping() + " ms";
            String label = fps + "  " + ping;
            int w = mc().textRenderer.getWidth(label) + 14;
            float x = 8;
            float y = context.getScaledWindowHeight() / s - 22;
            Render2D.roundedRect(context, x, y, w, 15, 5, glass);
            context.drawText(mc().textRenderer, label, (int) x + 7, (int) y + 3, 0xFF9AA5BA, false);
        }

        context.getMatrices().pop();
    }

    private int ping() {
        if (mc().getNetworkHandler() == null || mc().player == null) {
            return 0;
        }
        PlayerListEntry entry = mc().getNetworkHandler().getPlayerListEntry(mc().player.getUuid());
        return entry == null ? 0 : entry.getLatency();
    }
}
