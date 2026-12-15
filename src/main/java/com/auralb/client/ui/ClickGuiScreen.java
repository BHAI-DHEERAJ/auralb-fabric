package com.auralb.client.ui;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.module.modules.Hud;
import com.auralb.client.module.ModuleManager;
import com.auralb.client.module.modules.BlockESP;
import com.auralb.client.module.modules.ClickGuiModule;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.setting.Setting;
import com.auralb.client.util.Anim;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.KeyNames;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public class ClickGuiScreen extends Screen {

    private static final float HEADER_H = 32f;
    private static final float ROW_H = 24f;
    private static final float PAD = 6f;

    private final ClickGuiModule config;
    private final ModuleManager moduleManager;
    private final List<Panel> panels = new ArrayList<>();
    private final Set<Module> expanded = new HashSet<>();
    private final List<Zone> zones = new ArrayList<>();

    private float scale = 1f;
    private float vw;
    private float vh;

    private Panel draggingPanel;
    private float dragOffsetX;
    private float dragOffsetY;

    private NumberSetting activeSlider;
    private float sliderX;
    private float sliderW;

    private Module bindingModule;
    private String search = "";
    private boolean searchFocused;
    private boolean previewHud;
    private boolean lastSearchFocused;

    private Module hoveredModule;
    private float pointerX;

    public ClickGuiScreen(ClickGuiModule config) {
        super(Component.literal("AuraLB"));
        this.config = config;
        this.moduleManager = AuraLB.get().getModuleManager();
        for (Category category : Category.values()) {
            Panel panel = new Panel(category);
            panel.anim.snap(1f);
            panels.add(panel);
        }
        resetLayout();
    }

    public boolean isFor(ClickGuiModule module) {
        return module == config;
    }

    @Override
    protected void init() {
        super.init();
        scale = config.getScaleValue();
        vw = width / scale;
        vh = height / scale;
        resetLayout();
        for (Panel panel : panels) {
            panel.anim.snap(config.isAnimated() ? 0f : 1f);
            // The animation must know where it is heading, otherwise it stays closed forever.
            panel.anim.set(1f);
            panel.y = Math.min(panel.y, vh - 160);
            panel.x = Math.min(panel.x, vw - config.getPanelWidth().getFloat() - 4);
        }
    }

    private void resetLayout() {
        float pw = config.getPanelWidth().getFloat();
        float gap = config.getSpacing();
        int count = Category.values().length;
        float total = count * pw + (count - 1) * gap;
        float startX = Math.max(10f, (vw - total) / 2f);
        for (int i = 0; i < panels.size(); i++) {
            Panel panel = panels.get(i);
            if (!panel.moved) {
                panel.x = startX + i * (pw + gap);
                panel.y = 92f;
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (config.getDim() > 0.005) {
            graphics.fill(0, 0, width, height,
                    ColorUtil.withAlpha(0xFF000000, (float) config.getDim()));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        scale = config.getScaleValue();
        vw = width / scale;
        vh = height / scale;
        float mx = mouseX / scale;
        float my = mouseY / scale;
        pointerX = mx;

        if (searchFocused != lastSearchFocused) {
            Minecraft.getInstance().onTextInputFocusChange(this, searchFocused);
            lastSearchFocused = searchFocused;
        }

        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);

        zones.clear();
        hoveredModule = null;
        pointerX = mx;

        drawTopBar(graphics, mx, my);

        for (Panel panel : panels) {
            if (config.isAnimated()) {
                panel.anim.update();
            } else {
                panel.anim.snap(1f);
            }
            drawPanel(graphics, panel, mx, my);
        }

        drawFooter(graphics);

        if (config.showDescriptions() && hoveredModule != null) {
            drawTooltip(graphics, hoveredModule, mx, my);
        }

        graphics.pose().popMatrix();

        if (previewHud) {
            drawHudPreview(graphics, delta);
        }
    }

    /**
     * Live HUD preview. The HUD module draws with real screen coordinates, so this runs after
     * the GUI's scale matrix is popped; the result is exactly what the HUD looks like in game.
     */
    private void drawHudPreview(GuiGraphicsExtractor graphics, float delta) {
        Hud hud = moduleManager.get(Hud.class);
        if (hud == null) {
            return;
        }
        hud.onHudRender(graphics, delta);

        int accent = config.getAccent();
        Render2D.roundedRect(graphics, 8, height - 40, 96, 16, 5, glass(0xFF161B26));
        Render2D.outline(graphics, 8, height - 40, 96, 16, 5, 1, Theme.BORDER);
        drawText(graphics, "HUD PREVIEW", 14, height - 36, accent, false);
    }

    // ------------------------------------------------------------------ top bar

    private void drawTopBar(GuiGraphicsExtractor graphics, float mx, float my) {
        int accent = config.getAccent();
        int accent2 = config.getAccentSecondary();

        float barW = 360f;
        float barH = 30f;
        float x = (vw - barW) / 2f;
        float y = 18f;

        Render2D.shadow(graphics, x, y, barW, barH, 12, Theme.SHADOW, 6);
        Render2D.roundedRect(graphics, x, y, barW, barH, 12, glass(0xFF161B26));
        Render2D.outline(graphics, x, y, barW, barH, 12, 1, Theme.BORDER);

        drawText(graphics, "AuraLB", x + 14, y + 10, accent, true);
        float titleW = font.width("AuraLB");

        int enabled = 0;
        for (Module module : moduleManager.getModules()) {
            if (module.isEnabled()) {
                enabled++;
            }
        }
        String counter = enabled + " / " + moduleManager.getModules().size();
        drawText(graphics, counter, x + 20 + titleW, y + 11, Theme.TEXT_MUTED, false);

        // search field
        float sx = x + barW - 154;
        float sy = y + 6;
        float sw = 142;
        float sh = 18;
        Render2D.roundedRect(graphics, sx, sy, sw, sh, 9,
                searchFocused ? glass(0xFF232C3D) : Theme.SURFACE);
        boolean hover = inside(mx, my, sx, sy, sw, sh);
        if (hover || searchFocused) {
            Render2D.outline(graphics, sx, sy, sw, sh, 9, 1, ColorUtil.multiplyAlpha(accent, 0.7f));
        }
        String shown = search.isEmpty() ? "Search..." : search;
        int textColor = search.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT;
        drawText(graphics, trim(shown, sw - 10), sx + 8, sy + 5, textColor, false);
        if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
            float caret = sx + 8 + font.width(trim(shown, sw - 10));
            Render2D.rect(graphics, caret + 1, sy + 4, 1, 10, accent);
        }

        zones.add(new Zone(sx, sy, sw, sh, button -> searchFocused = true));

        // HUD preview toggle: pill left of the search field.
        float hx = sx - 47;
        float hy = sy;
        float hw = 41;
        float hh = sh;
        boolean hudHover = inside(mx, my, hx, hy, hw, hh);
        Render2D.roundedRect(graphics, hx, hy, hw, hh, 9,
                previewHud ? ColorUtil.multiplyAlpha(accent, 0.30f)
                        : (hudHover ? glass(0xFF232C3D) : Theme.SURFACE));
        if (previewHud || hudHover) {
            Render2D.outline(graphics, hx, hy, hw, hh, 9, 1,
                    ColorUtil.multiplyAlpha(accent, previewHud ? 0.95f : 0.7f));
        }
        drawText(graphics, "HUD", hx + 10, hy + 5, previewHud ? accent : Theme.TEXT_MUTED, previewHud);
        zones.add(new Zone(hx, hy, hw, hh, button -> previewHud = !previewHud));

        Render2D.gradientLine(graphics, x + 12, y + barH - 1, barW - 24, accent, accent2);
    }

    private void drawFooter(GuiGraphicsExtractor graphics) {
        String hint = "drag headers  ·  scroll lists  ·  right-click a row to bind  ·  RSHIFT close";
        drawCentered(graphics, hint, vw / 2f, vh - 22, Theme.TEXT_MUTED, false);
    }

    private void drawTooltip(GuiGraphicsExtractor graphics, Module module, float mx, float my) {
        String text = module.getDescription();
        if (text == null || text.isEmpty()) {
            return;
        }
        float w = font.width(text) + 16;
        float h = 18;
        float x = Math.min(mx + 12, vw - w - 4);
        float y = Math.min(my + 12, vh - h - 4);
        Render2D.shadow(graphics, x, y, w, h, 6, Theme.SHADOW, 4);
        Render2D.roundedRect(graphics, x, y, w, h, 6, glass(0xFF11151D));
        Render2D.outline(graphics, x, y, w, h, 6, 1, Theme.BORDER);
        drawText(graphics, text, x + 8, y + 5, Theme.TEXT, false);
    }

    // ------------------------------------------------------------------- panels

    private void drawPanel(GuiGraphicsExtractor graphics, Panel panel, float mx, float my) {
        if (panel.anim.get() <= 0.01f) {
            return;
        }

        float pw = config.getPanelWidth().getFloat();
        float radius = config.getRadius();
        List<Module> list = visibleModules(panel.category);
        float contentHeight = measure(list, panel);
        float open = panel.anim.get();
        float fullHeight = HEADER_H + (panel.collapsed ? 0 : Math.max(0, contentHeight)) * open;
        // A panel never grows past the bottom of the screen; the rest is reached by scrolling.
        float available = Math.max(HEADER_H + 48f, vh - panel.y - 10f);
        float panelHeight = Math.min(fullHeight, available);
        panel.height = panelHeight;
        int accent = config.getAccent();
        int accent2 = config.getAccentSecondary();

        Render2D.shadow(graphics, panel.x, panel.y, pw, panelHeight, radius, Theme.SHADOW, 7);
        Render2D.roundedGradient(graphics, panel.x, panel.y, pw, panelHeight, radius,
                glass(Theme.GLASS_TOP), glass(Theme.GLASS_BOTTOM));
        Render2D.outline(graphics, panel.x, panel.y, pw, panelHeight, radius, 1, Theme.BORDER);
        Render2D.gradientLine(graphics, panel.x + 10, panel.y + HEADER_H - 1, pw - 20,
                ColorUtil.withAlpha(accent, 0.55f), ColorUtil.withAlpha(accent2, 0.25f));

        // header
        drawText(graphics, panel.category.getLabel(), panel.x + 12, panel.y + 11,
                panel.collapsed ? Theme.TEXT_DIM : Theme.TEXT, true);
        drawText(graphics, String.valueOf(list.size()), panel.x + 12 + font.width(panel.category.getLabel()) + 6,
                panel.y + 12, Theme.TEXT_MUTED, false);

        // collapse chevron
        float chevX = panel.x + pw - 20;
        float chevY = panel.y + 13;
        drawChevron(graphics, chevX, chevY, !panel.collapsed, Theme.TEXT_DIM);

        zones.add(new Zone(panel.x, panel.y, pw, HEADER_H, button -> {
            if (button == 0) {
                draggingPanel = panel;
                dragOffsetX = mx - panel.x;
                dragOffsetY = my - panel.y;
                panel.moved = true;
            } else if (button == 1) {
                panel.collapsed = !panel.collapsed;
            }
        }));
        zones.add(new Zone(chevX - 6, chevY - 6, 20, 20, button -> panel.collapsed = !panel.collapsed));

        if (panel.collapsed || panelHeight <= HEADER_H) {
            return;
        }

        float viewTop = panel.y + HEADER_H;
        float viewHeight = panelHeight - HEADER_H;
        float maxScroll = Math.max(0f, contentHeight - viewHeight);
        panel.scroll = Math.max(0f, Math.min(panel.scroll, maxScroll));

        Render2D.enableScissor(graphics, panel.x, viewTop, pw, viewHeight);
        float y = viewTop - panel.scroll + PAD;
        float viewBottom = viewTop + viewHeight;
        for (Module module : list) {
            if (!module.isVisible()) {
                continue;
            }
            y = drawModuleRow(graphics, panel, module, y, pw, mx, my, accent, viewTop, viewBottom);
        }
        Render2D.disableScissor(graphics);

        if (maxScroll > 0.5f) {
            float trackH = viewHeight - 8;
            float thumbH = Math.max(14f, trackH * (viewHeight / contentHeight));
            float progress = panel.scroll / maxScroll;
            float barX = panel.x + pw - 4;
            Render2D.roundedRect(graphics, barX, viewTop + 4, 2, trackH, 1, 0x22FFFFFF);
            Render2D.roundedRect(graphics, barX, viewTop + 4 + (trackH - thumbH) * progress,
                    2, thumbH, 1, ColorUtil.withAlpha(accent, 0.8f));
        }
    }

    private float drawModuleRow(GuiGraphicsExtractor graphics, Panel panel, Module module, float y, float pw,
                                float mx, float my, int accent, float viewTop, float viewBottom) {
        if (y + ROW_H < viewTop - 4 || y > viewBottom + 4) {
            float skipped = ROW_H;
            if (expanded.contains(module)) {
                for (Setting<?> setting : module.getSettings()) {
                    skipped += setting.isVisible() ? settingHeight(setting) : 0;
                }
            }
            return y + skipped;
        }
        float x = panel.x + PAD;
        float w = pw - PAD * 2;
        boolean hovered = inside(mx, my, x, y + 2, w, ROW_H - 4);
        if (hovered) {
            hoveredModule = module;
        }
        boolean on = module.isEnabled();
        boolean open = expanded.contains(module);

        int bg = on ? ColorUtil.withAlpha(accent, hovered ? 0.30f : 0.20f)
                : (hovered ? Theme.SURFACE_HOVER : Theme.SURFACE);
        Render2D.roundedRect(graphics, x, y + 2, w, ROW_H - 4, 7, bg);
        if (on) {
            Render2D.roundedRect(graphics, x, y + 6, 2.5f, ROW_H - 12, 1.5f, accent);
        }

        // toggle dot
        Render2D.roundedRect(graphics, x + 9, y + 9, 6, 6, 3, on ? accent : Theme.OFF);
        if (on) {
            Render2D.roundedRect(graphics, x + 7, y + 7, 10, 10, 5,
                    ColorUtil.withAlpha(accent, 0.22f));
        }

        drawText(graphics, module.getName(), x + 21, y + 8, on ? Theme.TEXT : Theme.TEXT_DIM, false);

        float right = x + w - 8;
        // expand arrow
        if (!module.getSettings().isEmpty()) {
            float ax = right - 9;
            float ay = y + ROW_H / 2f - 1;
            drawChevronState(graphics, ax, ay - 2, Theme.TEXT_MUTED, open);
            zones.add(new Zone(ax - 8, ay - 8, 18, 18, button -> toggleExpanded(module)));
        }

        int key = module.getKeybind();
        if (key != Module.UNBOUND) {
            String label = keyName(key);
            float kw = font.width(label);
            float kx = right - 22 - kw;
            Render2D.roundedRect(graphics, kx - 5, y + 6, kw + 10, 12, 4, 0x33FFFFFF);
            drawText(graphics, label, kx, y + 8, Theme.TEXT_DIM, false);
        }

        zones.add(new Zone(x, y + 2, w - 24, ROW_H - 4, button -> {
            if (button == 0) {
                module.toggle();
            } else if (button == 1) {
                bindingModule = module;
            }
        }));

        float next = y + ROW_H;
        if (open) {
            next = module instanceof BlockESP blockEsp
                    ? drawBlockEsp(graphics, blockEsp, next, x + 4, w - 8, mx, my, accent)
                    : drawSettings(graphics, module, next, x + 10, w - 16, mx, accent);
        }
        return next;
    }

    private float drawSettings(GuiGraphicsExtractor graphics, Module module, float y, float x, float w,
                               float mx, int accent) {
        List<Setting<?>> settings = module.getSettings();
        for (Setting<?> setting : settings) {
            if (!setting.isVisible()) {
                continue;
            }
            y += drawSetting(graphics, setting, y, x, w, mx, accent);
        }
        return y;
    }

    private float drawSetting(GuiGraphicsExtractor graphics, Setting<?> setting, float y, float x, float w,
                              float mx, int accent) {
        if (setting instanceof BoolSetting bool) {
            drawText(graphics, bool.getName(), x, y + 5, Theme.TEXT_DIM, false);
            float sw = 24;
            float sh = 12;
            float sx = x + w - sw;
            float sy = y + 4;
            boolean on = bool.get();
            Render2D.roundedRect(graphics, sx, sy, sw, sh, sh / 2f,
                    on ? ColorUtil.withAlpha(accent, 0.9f) : Theme.OFF);
            Render2D.roundedRect(graphics, on ? sx + sw - sh + 1 : sx + 1, sy + 1, sh - 2, sh - 2, (sh - 2) / 2f,
                    on ? 0xFF0E1117 : 0xFFD5DCE8);
            zones.add(new Zone(x, y, w, 20, button -> bool.toggle()));
            return 21f;
        }

        if (setting instanceof NumberSetting number) {
            String label = String.format(Locale.ROOT, "%s  %s%s", number.getName(),
                    formatNumber(number), number.getSuffix());
            drawText(graphics, label, x, y + 3, Theme.TEXT_DIM, false);
            float barY = y + 18;
            float barH = 4;
            Render2D.roundedRect(graphics, x, barY, w, barH, barH / 2f, 0x33FFFFFF);
            float fill = (float) Math.max(0, Math.min(1, number.getProgress()));
            Render2D.roundedRect(graphics, x, barY, Math.max(barH, w * fill), barH, barH / 2f, accent);
            Render2D.roundedRect(graphics, x + w * fill - 3, barY - 2, 6, barH + 4, 3, 0xFFF2F5FA);
            zones.add(new Zone(x - 2, y, w + 4, 26, button -> {
                if (button == 0) {
                    activeSlider = number;
                    sliderX = x;
                    sliderW = w;
                    updateSlider(mx);
                }
            }));
            return 30f;
        }

        if (setting instanceof ModeSetting mode) {
            drawText(graphics, mode.getName(), x, y + 5, Theme.TEXT_DIM, false);
            String value = mode.get();
            float vw2 = font.width(value) + 14;
            float bx = x + w - vw2;
            Render2D.roundedRect(graphics, bx, y + 3, vw2, 14, 7, ColorUtil.withAlpha(accent, 0.22f));
            drawText(graphics, value, bx + 7, y + 6, Theme.TEXT, false);
            zones.add(new Zone(x, y, w, 20, button -> {
                if (button == 0) {
                    mode.cycle(1);
                } else if (button == 1) {
                    mode.cycle(-1);
                }
            }));
            return 22f;
        }

        if (setting instanceof ColorSetting color) {
            drawText(graphics, color.getName(), x, y + 3, Theme.TEXT_DIM, false);
            float barY = y + 18;
            float barH = 6;
            int left = ColorUtil.withAlpha(color.getArgb(), 0.95f);
            Render2D.roundedRect(graphics, x, barY, w, barH, barH / 2f, 0x33FFFFFF);
            int segments = 20;
            float segmentW = w / segments;
            for (int i = 0; i < segments; i++) {
                int c = ColorUtil.withAlpha(ColorUtil.hsv(i / (float) segments, 0.72f, 1f), 0.92f);
                Render2D.rect(graphics, x + i * segmentW, barY, segmentW + 1, barH, c);
            }
            Render2D.roundedRect(graphics, x, barY, 3, barH, 1.5f, left);
            zones.add(new Zone(x - 2, y, w + 4, 28, button -> {
                float fraction = (mx - x) / w;
                color.setHue(Math.max(0f, Math.min(1f, fraction)));
            }));
            return 30f;
        }

        return 20f;
    }

    private void updateSlider(float mouseX) {
        if (activeSlider == null || sliderW <= 0) {
            return;
        }
        activeSlider.setFraction((mouseX - sliderX) / sliderW);
    }

    private float measure(List<Module> modules, Panel panel) {
        float h = PAD;
        for (Module module : modules) {
            if (!module.isVisible()) {
                continue;
            }
            h += ROW_H;
            if (expanded.contains(module)) {
                if (module instanceof BlockESP blockEsp) {
                    h += blockEspHeight(blockEsp);
                    continue;
                }
                for (Setting<?> setting : module.getSettings()) {
                    if (setting.isVisible()) {
                        h += settingHeight(setting);
                    }
                }
            }
        }
        return h + PAD;
    }

    private static float settingHeight(Setting<?> setting) {
        if (setting instanceof BoolSetting) {
            return 21f;
        }
        if (setting instanceof NumberSetting) {
            return 30f;
        }
        if (setting instanceof ModeSetting) {
            return 22f;
        }
        if (setting instanceof ColorSetting) {
            return 30f;
        }
        return 20f;
    }

    // ------------------------------------------------------------ block esp editor

    private static final float BLOCK_HEADER_H = 20f;
    private static final float BLOCK_TOGGLE_H = 17f;
    private static final float BLOCK_HUE_H = 22f;
    private static final float BLOCK_SLIDER_H = 24f;

    private float blockEspHeight(BlockESP module) {
        float height = 24f;
        for (BlockESP.Entry entry : module.getEntries()) {
            height += BLOCK_HEADER_H;
            if (entry.expanded) {
                height += BLOCK_TOGGLE_H * 4f + BLOCK_HUE_H * 2f + BLOCK_SLIDER_H * 3f + 4f;
            }
        }
        return height;
    }

    private float drawBlockEsp(GuiGraphicsExtractor graphics, BlockESP module, float y, float x, float w,
                               float mx, float my, int accent) {
        String[] labels = {"Enable All", "Disable All", "Reset"};
        float buttonW = (w - 8f) / 3f;
        for (int i = 0; i < labels.length; i++) {
            float bx = x + i * (buttonW + 4f);
            boolean hovered = inside(mx, my, bx, y, buttonW, 18f);
            Render2D.roundedRect(graphics, bx, y, buttonW, 18f, 5,
                    hovered ? Theme.SURFACE_HOVER : Theme.SURFACE);
            drawCentered(graphics, labels[i], bx + buttonW / 2f, y + 5, Theme.TEXT_DIM, false);
            int index = i;
            zones.add(new Zone(bx, y, buttonW, 18f, button -> {
                if (button != 0) {
                    return;
                }
                if (index == 0) {
                    module.enableAll(true);
                } else if (index == 1) {
                    module.enableAll(false);
                } else {
                    module.resetAll();
                }
            }));
        }
        y += 24f;

        for (BlockESP.Entry entry : module.getEntries()) {
            boolean hovered = inside(mx, my, x, y, w, BLOCK_HEADER_H - 2f);
            Render2D.roundedRect(graphics, x, y, w, BLOCK_HEADER_H - 2f, 6,
                    hovered ? Theme.SURFACE_HOVER : Theme.SURFACE);
            Render2D.roundedRect(graphics, x + 5, y + 5, 9, 9, 2,
                    entry.enabled ? entry.espColor : Theme.OFF);
            drawText(graphics, entry.name, x + 19, y + 4,
                    entry.enabled ? Theme.TEXT : Theme.TEXT_DIM, false);
            drawChevronState(graphics, x + w - 12, y + 7, Theme.TEXT_MUTED, entry.expanded);
            zones.add(new Zone(x, y, w, BLOCK_HEADER_H - 2f, button -> {
                if (button == 0) {
                    entry.expanded = !entry.expanded;
                } else if (button == 1) {
                    entry.enabled = !entry.enabled;
                    AuraLB.markDirty();
                }
            }));
            y += BLOCK_HEADER_H;
            if (!entry.expanded) {
                continue;
            }

            float ix = x + 10f;
            float iw = w - 20f;
            y = drawBlockToggle(graphics, "ESP", entry.enabled, ix, y, iw, accent,
                    () -> entry.enabled = !entry.enabled);
            y = drawBlockHue(graphics, "ESP Color", entry.espColor, ix, y, iw,
                    value -> entry.espColor = value);
            y = drawBlockToggle(graphics, "Tracer", entry.tracer, ix, y, iw, accent,
                    () -> entry.tracer = !entry.tracer);
            y = drawBlockHue(graphics, "Tracer Color", entry.tracerColor, ix, y, iw,
                    value -> entry.tracerColor = value);
            y = drawBlockSlider(graphics, "Fill Opacity", entry.fillOpacity,
                    Math.round(entry.fillOpacity * 100f) + "%", ix, y, iw, accent,
                    value -> entry.fillOpacity = value);
            y = drawBlockSlider(graphics, "Stroke Opacity", entry.strokeOpacity,
                    Math.round(entry.strokeOpacity * 100f) + "%", ix, y, iw, accent,
                    value -> entry.strokeOpacity = value);
            y = drawBlockSlider(graphics, "Stroke Thickness", (entry.thickness - 0.5) / 3.5,
                    String.format(Locale.ROOT, "%.1f", entry.thickness), ix, y, iw, accent,
                    value -> entry.thickness = 0.5 + value * 3.5);
            y = drawBlockToggle(graphics, "Fill", entry.fill, ix, y, iw, accent,
                    () -> entry.fill = !entry.fill);
            y = drawBlockToggle(graphics, "Outline", entry.outline, ix, y, iw, accent,
                    () -> entry.outline = !entry.outline);
            y += 4f;
        }
        return y;
    }

    private float drawBlockToggle(GuiGraphicsExtractor graphics, String name, boolean on, float x, float y,
                                  float w, int accent, Runnable onClick) {
        drawText(graphics, name, x, y + 2, Theme.TEXT_DIM, false);
        float sh = 12f;
        float sw = 24f;
        float sx = x + w - sw;
        Render2D.roundedRect(graphics, sx, y + 1, sw, sh, sh / 2f,
                on ? ColorUtil.withAlpha(accent, 0.9f) : Theme.OFF);
        Render2D.roundedRect(graphics, on ? sx + sw - sh + 1 : sx + 1, y + 2, sh - 2, sh - 2, (sh - 2) / 2f,
                on ? 0xFF0E1117 : 0xFFD5DCE8);
        zones.add(new Zone(x, y - 1, w, BLOCK_TOGGLE_H, button -> {
            if (button == 0) {
                onClick.run();
                AuraLB.markDirty();
            }
        }));
        return y + BLOCK_TOGGLE_H;
    }

    private float drawBlockHue(GuiGraphicsExtractor graphics, String name, int color, float x, float y,
                               float w, java.util.function.IntConsumer setter) {
        drawText(graphics, name, x, y, Theme.TEXT_DIM, false);
        Render2D.roundedRect(graphics, x + w - 16, y - 1, 10, 10, 2, color);
        float barY = y + 11f;
        float barH = 6f;
        int segments = 24;
        float segmentW = w / segments;
        for (int i = 0; i < segments; i++) {
            Render2D.rect(graphics, x + i * segmentW, barY, segmentW + 1, barH,
                    ColorUtil.hsv(i / (float) segments, 0.72f, 1f));
        }
        float hue = hueOf(color);
        Render2D.roundedRect(graphics, x + w * hue - 2f, barY - 2f, 4, barH + 4, 2, 0xFFF2F5FA);
        zones.add(new Zone(x - 2, y - 1, w + 4, BLOCK_HUE_H, button -> {
            float fraction = Math.max(0f, Math.min(1f, (pointerX - x) / w));
            setter.accept(ColorUtil.hsv(fraction, 0.72f, 1f));
            AuraLB.markDirty();
        }));
        return y + BLOCK_HUE_H;
    }

    private float drawBlockSlider(GuiGraphicsExtractor graphics, String name, double fraction, String value,
                                  float x, float y, float w, int accent,
                                  java.util.function.DoubleConsumer setter) {
        drawText(graphics, name + "  " + value, x, y, Theme.TEXT_DIM, false);
        float barY = y + 13f;
        float barH = 4f;
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        Render2D.roundedRect(graphics, x, barY, w, barH, barH / 2f, 0x33FFFFFF);
        Render2D.roundedRect(graphics, x, barY, Math.max(barH, (float) (w * clamped)), barH, barH / 2f, accent);
        Render2D.roundedRect(graphics, (float) (x + w * clamped) - 2.5f, barY - 2.5f, 5, barH + 5, 2.5f, 0xFFF2F5FA);
        zones.add(new Zone(x - 2, y - 1, w + 4, BLOCK_SLIDER_H, button -> {
            setter.accept(Math.max(0.0, Math.min(1.0, (pointerX - x) / w)));
            AuraLB.markDirty();
        }));
        return y + BLOCK_SLIDER_H;
    }

    private static float hueOf(int color) {
        float r = ColorUtil.red(color) / 255f;
        float g = ColorUtil.green(color) / 255f;
        float b = ColorUtil.blue(color) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;
        if (delta <= 1.0E-5f) {
            return 0f;
        }
        float hue;
        if (max == r) {
            hue = ((g - b) / delta) % 6f;
        } else if (max == g) {
            hue = (b - r) / delta + 2f;
        } else {
            hue = (r - g) / delta + 4f;
        }
        hue /= 6f;
        return hue < 0f ? hue + 1f : hue;
    }

    private List<Module> visibleModules(Category category) {
        List<Module> base = moduleManager.getModules(category);
        if (search.isBlank()) {
            return base;
        }
        String query = search.toLowerCase(Locale.ROOT);
        List<Module> filtered = new ArrayList<>();
        for (Module module : base) {
            if (module.getName().toLowerCase(Locale.ROOT).contains(query)
                    || module.getDescription().toLowerCase(Locale.ROOT).contains(query)) {
                filtered.add(module);
            }
        }
        return filtered;
    }

    // ------------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // A row waiting for a binding takes the click as the binding itself, not as UI input.
        if (bindingModule != null) {
            bindingModule.setKeybind(vanillaMouseCode(event.button()));
            bindingModule = null;
            return true;
        }

        float mx = (float) event.x() / scale;
        float my = (float) event.y() / scale;
        int button = mapButton(event.button());

        boolean wasFocused = searchFocused;
        searchFocused = false;
        if (button == 1) {
            bindingModule = null;
        }

        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone zone = zones.get(i);
            if (inside(mx, my, zone.x(), zone.y(), zone.w(), zone.h())) {
                zone.action().accept(button);
                return true;
            }
        }
        if (wasFocused && button == 0) {
            searchFocused = false;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingPanel = null;
        activeSlider = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        float mx = (float) event.x() / scale;
        float my = (float) event.y() / scale;

        if (activeSlider != null) {
            updateSlider(mx);
            return true;
        }
        if (draggingPanel != null) {
            draggingPanel.x = mx - dragOffsetX;
            draggingPanel.y = my - dragOffsetY;
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        float mx = (float) mouseX / scale;
        float my = (float) mouseY / scale;
        for (Panel panel : panels) {
            float pw = config.getPanelWidth().getFloat();
            if (panel.collapsed || panel.height <= HEADER_H) {
                continue;
            }
            float content = measure(visibleModules(panel.category), panel);
            float viewHeight = panel.height - HEADER_H;
            float maxScroll = Math.max(0f, content - viewHeight);
            if (inside(mx, my, panel.x, panel.y, pw, panel.height)) {
                panel.scroll = Math.max(0f, Math.min(maxScroll, panel.scroll - (float) vertical * 18f));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();

        if (bindingModule != null) {
            bindingModule.setKeybind(keyCode == InputConstants.KEY_ESCAPE ? Module.UNBOUND : keyCode);
            bindingModule = null;
            return true;
        }

        if (searchFocused) {
            if (keyCode == InputConstants.KEY_BACKSPACE) {
                if (!search.isEmpty()) {
                    search = search.substring(0, search.length() - 1);
                }
                return true;
            }
            if (keyCode == InputConstants.KEY_ESCAPE) {
                if (!search.isEmpty()) {
                    search = "";
                    return true;
                }
                searchFocused = false;
                return true;
            }
        }

        if (keyCode == InputConstants.KEY_RSHIFT || keyCode == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        String typed = event.codepointAsString();
        if (searchFocused && typed != null && !typed.isEmpty()
                && !Character.isISOControl(typed.charAt(0)) && search.length() < 32) {
            search += typed;
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public void onClose() {
        config.setEnabled(false);
        Minecraft.getInstance().gui.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ helpers

    private void toggleExpanded(Module module) {
        if (!expanded.remove(module)) {
            expanded.add(module);
        }
    }

    private void drawChevron(GuiGraphicsExtractor graphics, float x, float y, boolean down, int color) {
        drawChevronState(graphics, x, y, color, down);
    }

    private void drawChevronState(GuiGraphicsExtractor graphics, float x, float y, int color, boolean open) {
        // Three stacked rows make a cheap, crisp chevron.
        if (open) {
            Render2D.rect(graphics, x, y + 4, 1, 1, color);
            Render2D.rect(graphics, x + 4, y + 4, 1, 1, color);
            Render2D.rect(graphics, x + 1, y + 3, 1, 1, color);
            Render2D.rect(graphics, x + 3, y + 3, 1, 1, color);
            Render2D.rect(graphics, x + 2, y + 2, 1, 1, color);
        } else {
            Render2D.rect(graphics, x, y + 1, 1, 1, color);
            Render2D.rect(graphics, x + 4, y + 1, 1, 1, color);
            Render2D.rect(graphics, x + 1, y + 2, 1, 1, color);
            Render2D.rect(graphics, x + 3, y + 2, 1, 1, color);
            Render2D.rect(graphics, x + 2, y + 3, 1, 1, color);
        }
    }

    private int glass(int color) {
        int alpha = (int) (ColorUtil.alpha(color) * config.getOpacity());
        return ColorUtil.withAlpha(color, alpha);
    }

    private static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private void drawText(GuiGraphicsExtractor graphics, String text, float x, float y, int color, boolean shadow) {
        graphics.text(font, text, (int) x, (int) y, color, shadow);
    }

    private void drawCentered(GuiGraphicsExtractor graphics, String text, float cx, float y,
                              int color, boolean shadow) {
        graphics.text(font, text, (int) (cx - font.width(text) / 2f), (int) y, color, shadow);
    }

    private String trim(String text, float maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        StringBuilder builder = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (font.width(builder.toString() + c) > maxWidth - 4) {
                break;
            }
            builder.append(c);
        }
        return builder + "…";
    }

    private static String formatNumber(NumberSetting setting) {
        int decimals = setting.getDecimals();
        if (decimals == 0) {
            return String.valueOf(Math.round(setting.get()));
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", setting.get());
    }

    private static String keyName(int key) {
        return KeyNames.display(key).toUpperCase(Locale.ROOT);
    }

    /**
     * SDL mouse button to vanilla's key space.
     *
     * <p>SDL counts from 1 with left first; vanilla counts down from -100 with left at exactly
     * -100, which is the same numbering {@code InputConstants.isKeyDown} expects.</p>
     */
    private static int vanillaMouseCode(int sdlButton) {
        return -100 - Math.max(0, sdlButton - 1);
    }

    /** SDL mouse buttons: 1 = left, 3 = right. Zone actions use 0 = left, 1 = right. */
    private static int mapButton(int sdlButton) {
        if (sdlButton == 1) {
            return 0;
        }
        if (sdlButton == 3) {
            return 1;
        }
        return sdlButton;
    }

    private static final class Panel {
        final Category category;
        final Anim anim = new Anim(0f, 16f);
        float x;
        float y;
        float scroll;
        float height;
        boolean collapsed;
        boolean moved;

        Panel(Category category) {
            this.category = category;
        }
    }

    private record Zone(float x, float y, float w, float h, Consumer<Integer> action) {
    }
}
