package com.auralb.client.ui;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.module.ModuleManager;
import com.auralb.client.module.modules.ClickGuiModule;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.setting.Setting;
import com.auralb.client.util.Anim;
import com.auralb.client.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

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

    private Module hoveredModule;

    public ClickGuiScreen(ClickGuiModule config) {
        super(Text.literal("AuraLB"));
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
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        scale = config.getScaleValue();
        vw = width / scale;
        vh = height / scale;
        float mx = mouseX / scale;
        float my = mouseY / scale;

        if (config.getDim() > 0.005) {
            context.fill(0, 0, width, height, ColorUtil.withAlpha(0xFF000000, (float) config.getDim()));
        }

        context.getMatrices().push();
        context.getMatrices().scale(scale, scale, 1f);

        zones.clear();
        hoveredModule = null;

        drawTopBar(context, mx, my);

        for (Panel panel : panels) {
            if (config.isAnimated()) {
                panel.anim.update();
            } else {
                panel.anim.snap(1f);
            }
            drawPanel(context, panel, mx, my);
        }

        drawFooter(context);

        if (config.showDescriptions() && hoveredModule != null) {
            drawTooltip(context, hoveredModule, mx, my);
        }

        context.getMatrices().pop();
    }

    // ------------------------------------------------------------------ top bar

    private void drawTopBar(DrawContext context, float mx, float my) {
        int accent = config.getAccent();
        int accent2 = config.getAccentSecondary();

        float barW = 360f;
        float barH = 30f;
        float x = (vw - barW) / 2f;
        float y = 18f;

        Render2D.shadow(context, x, y, barW, barH, 12, Theme.SHADOW, 6);
        Render2D.roundedRect(context, x, y, barW, barH, 12, glass(0xFF161B26));
        Render2D.outline(context, x, y, barW, barH, 12, 1, Theme.BORDER);

        drawText(context, "AuraLB", x + 14, y + 10, accent, true);
        float titleW = textRenderer.getWidth("AuraLB");

        int enabled = 0;
        for (Module module : moduleManager.getModules()) {
            if (module.isEnabled()) {
                enabled++;
            }
        }
        String counter = enabled + " / " + moduleManager.getModules().size();
        drawText(context, counter, x + 20 + titleW, y + 11, Theme.TEXT_MUTED, false);

        // search field
        float sx = x + barW - 154;
        float sy = y + 6;
        float sw = 142;
        float sh = 18;
        Render2D.roundedRect(context, sx, sy, sw, sh, 9,
                searchFocused ? glass(0xFF232C3D) : Theme.SURFACE);
        boolean hover = inside(mx, my, sx, sy, sw, sh);
        if (hover || searchFocused) {
            Render2D.outline(context, sx, sy, sw, sh, 9, 1, ColorUtil.multiplyAlpha(accent, 0.7f));
        }
        String shown = search.isEmpty() ? "Search..." : search;
        int textColor = search.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT;
        drawText(context, trim(shown, sw - 10), sx + 8, sy + 5, textColor, false);
        if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) {
            float caret = sx + 8 + textRenderer.getWidth(trim(shown, sw - 10));
            Render2D.rect(context, caret + 1, sy + 4, 1, 10, accent);
        }

        zones.add(new Zone(sx, sy, sw, sh, button -> searchFocused = true));

        Render2D.gradientLine(context, x + 12, y + barH - 1, barW - 24, accent, accent2);
    }

    private void drawFooter(DrawContext context) {
        String hint = "drag headers  ·  scroll lists  ·  right-click a row to bind  ·  RSHIFT close";
        drawCentered(context, hint, vw / 2f, vh - 22, Theme.TEXT_MUTED, false);
    }

    private void drawTooltip(DrawContext context, Module module, float mx, float my) {
        String text = module.getDescription();
        if (text == null || text.isEmpty()) {
            return;
        }
        float w = textRenderer.getWidth(text) + 16;
        float h = 18;
        float x = Math.min(mx + 12, vw - w - 4);
        float y = Math.min(my + 12, vh - h - 4);
        Render2D.shadow(context, x, y, w, h, 6, Theme.SHADOW, 4);
        Render2D.roundedRect(context, x, y, w, h, 6, glass(0xFF11151D));
        Render2D.outline(context, x, y, w, h, 6, 1, Theme.BORDER);
        drawText(context, text, x + 8, y + 5, Theme.TEXT, false);
    }

    // ------------------------------------------------------------------- panels

    private void drawPanel(DrawContext context, Panel panel, float mx, float my) {
        if (panel.anim.get() <= 0.01f) {
            return;
        }

        float pw = config.getPanelWidth().getFloat();
        float radius = config.getRadius();
        List<Module> list = visibleModules(panel.category);
        float contentHeight = measure(list, panel);
        float open = panel.anim.get();
        float panelHeight = HEADER_H + (panel.collapsed ? 0 : Math.max(0, contentHeight)) * open;
        int accent = config.getAccent();
        int accent2 = config.getAccentSecondary();

        Render2D.shadow(context, panel.x, panel.y, pw, panelHeight, radius, Theme.SHADOW, 7);
        Render2D.roundedGradient(context, panel.x, panel.y, pw, panelHeight, radius,
                glass(Theme.GLASS_TOP), glass(Theme.GLASS_BOTTOM));
        Render2D.outline(context, panel.x, panel.y, pw, panelHeight, radius, 1, Theme.BORDER);
        Render2D.gradientLine(context, panel.x + 10, panel.y + HEADER_H - 1, pw - 20,
                ColorUtil.withAlpha(accent, 0.55f), ColorUtil.withAlpha(accent2, 0.25f));

        // header
        drawText(context, panel.category.getLabel(), panel.x + 12, panel.y + 11,
                panel.collapsed ? Theme.TEXT_DIM : Theme.TEXT, true);
        drawText(context, String.valueOf(list.size()), panel.x + 12 + textRenderer.getWidth(panel.category.getLabel()) + 6,
                panel.y + 12, Theme.TEXT_MUTED, false);

        // collapse chevron
        float chevX = panel.x + pw - 20;
        float chevY = panel.y + 13;
        drawChevron(context, chevX, chevY, !panel.collapsed, Theme.TEXT_DIM);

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

        Render2D.enableScissor(context, panel.x * scale, viewTop * scale, pw * scale, viewHeight * scale);
        float y = viewTop - panel.scroll + PAD;
        float viewBottom = viewTop + viewHeight;
        for (Module module : list) {
            if (!module.isVisible()) {
                continue;
            }
            y = drawModuleRow(context, panel, module, y, pw, mx, my, accent, viewTop, viewBottom);
        }
        Render2D.disableScissor(context);

        if (maxScroll > 0.5f) {
            float trackH = viewHeight - 8;
            float thumbH = Math.max(14f, trackH * (viewHeight / contentHeight));
            float progress = panel.scroll / maxScroll;
            float barX = panel.x + pw - 4;
            Render2D.roundedRect(context, barX, viewTop + 4, 2, trackH, 1, 0x22FFFFFF);
            Render2D.roundedRect(context, barX, viewTop + 4 + (trackH - thumbH) * progress,
                    2, thumbH, 1, ColorUtil.withAlpha(accent, 0.8f));
        }
    }

    private float drawModuleRow(DrawContext context, Panel panel, Module module, float y, float pw,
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
        Render2D.roundedRect(context, x, y + 2, w, ROW_H - 4, 7, bg);
        if (on) {
            Render2D.roundedRect(context, x, y + 6, 2.5f, ROW_H - 12, 1.5f, accent);
        }

        // toggle dot
        Render2D.roundedRect(context, x + 9, y + 9, 6, 6, 3, on ? accent : Theme.OFF);
        if (on) {
            Render2D.roundedRect(context, x + 7, y + 7, 10, 10, 5,
                    ColorUtil.withAlpha(accent, 0.22f));
        }

        drawText(context, module.getName(), x + 21, y + 8, on ? Theme.TEXT : Theme.TEXT_DIM, false);

        float right = x + w - 8;
        // expand arrow
        if (!module.getSettings().isEmpty()) {
            float ax = right - 9;
            float ay = y + ROW_H / 2f - 1;
            drawChevron(context, ax, ay - 2, true, Theme.TEXT_MUTED, open);
            zones.add(new Zone(ax - 8, ay - 8, 18, 18, button -> toggleExpanded(module)));
        }

        int key = module.getKeybind();
        if (key != GLFW.GLFW_KEY_UNKNOWN) {
            String label = keyName(key);
            float kw = textRenderer.getWidth(label);
            float kx = right - 22 - kw;
            Render2D.roundedRect(context, kx - 5, y + 6, kw + 10, 12, 4, 0x33FFFFFF);
            drawText(context, label, kx, y + 8, Theme.TEXT_DIM, false);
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
            next = drawSettings(context, module, next, x + 10, w - 16, pw, mx, my, accent);
        }
        return next;
    }

    private float drawSettings(DrawContext context, Module module, float y, float x, float w,
                               float pw, float mx, float my, int accent) {
        List<Setting<?>> settings = module.getSettings();
        for (Setting<?> setting : settings) {
            if (!setting.isVisible()) {
                continue;
            }
            y += drawSetting(context, setting, y, x, w, mx, accent);
        }
        return y;
    }

    private float drawSetting(DrawContext context, Setting<?> setting, float y, float x, float w,
                              float mx, int accent) {
        if (setting instanceof BoolSetting bool) {
            drawText(context, bool.getName(), x, y + 5, Theme.TEXT_DIM, false);
            float sw = 24;
            float sh = 12;
            float sx = x + w - sw;
            float sy = y + 4;
            boolean on = bool.get();
            Render2D.roundedRect(context, sx, sy, sw, sh, sh / 2f,
                    on ? ColorUtil.withAlpha(accent, 0.9f) : Theme.OFF);
            Render2D.roundedRect(context, on ? sx + sw - sh + 1 : sx + 1, sy + 1, sh - 2, sh - 2, (sh - 2) / 2f,
                    on ? 0xFF0E1117 : 0xFFD5DCE8);
            zones.add(new Zone(x, y, w, 20, button -> bool.toggle()));
            return 21f;
        }

        if (setting instanceof NumberSetting number) {
            String label = String.format(Locale.ROOT, "%s  %s%s", number.getName(),
                    formatNumber(number), number.getSuffix());
            drawText(context, label, x, y + 3, Theme.TEXT_DIM, false);
            float barY = y + 18;
            float barH = 4;
            Render2D.roundedRect(context, x, barY, w, barH, barH / 2f, 0x33FFFFFF);
            float fill = (float) Math.max(0, Math.min(1, number.getProgress()));
            Render2D.roundedRect(context, x, barY, Math.max(barH, w * fill), barH, barH / 2f, accent);
            Render2D.roundedRect(context, x + w * fill - 3, barY - 2, 6, barH + 4, 3, 0xFFF2F5FA);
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
            drawText(context, mode.getName(), x, y + 5, Theme.TEXT_DIM, false);
            String value = mode.get();
            float vw2 = textRenderer.getWidth(value) + 14;
            float bx = x + w - vw2;
            Render2D.roundedRect(context, bx, y + 3, vw2, 14, 7, ColorUtil.withAlpha(accent, 0.22f));
            drawText(context, value, bx + 7, y + 6, Theme.TEXT, false);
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
            drawText(context, color.getName(), x, y + 3, Theme.TEXT_DIM, false);
            float barY = y + 18;
            float barH = 6;
            int left = ColorUtil.withAlpha(color.getArgb(), 0.95f);
            Render2D.roundedRect(context, x, barY, w, barH, barH / 2f, 0x33FFFFFF);
            int segments = 20;
            float segmentW = w / segments;
            for (int i = 0; i < segments; i++) {
                int c = ColorUtil.withAlpha(ColorUtil.hsv(i / (float) segments, 0.72f, 1f), 0.92f);
                Render2D.rect(context, x + i * segmentW, barY, segmentW + 1, barH, c);
            }
            Render2D.roundedRect(context, x, barY, 3, barH, 1.5f, left);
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float mx = (float) mouseX / scale;
        float my = (float) mouseY / scale;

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
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingPanel = null;
        activeSlider = null;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        float mx = (float) mouseX / scale;
        float my = (float) mouseY / scale;

        if (activeSlider != null) {
            updateSlider(mx);
            return true;
        }
        if (draggingPanel != null) {
            draggingPanel.x = mx - dragOffsetX;
            draggingPanel.y = my - dragOffsetY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        float mx = (float) mouseX / scale;
        float my = (float) mouseY / scale;
        for (Panel panel : panels) {
            float pw = config.getPanelWidth().getFloat();
            List<Module> list = visibleModules(panel.category);
            float content = measure(list, panel);
            float visible = Math.max(1f, content - HEADER_H);
            if (inside(mx, my, panel.x, panel.y, pw, HEADER_H + visible)) {
                panel.scroll = Math.max(0f, Math.min(content, panel.scroll - (float) vertical * 18f));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (bindingModule != null) {
            bindingModule.setKeybind(keyCode == GLFW.GLFW_KEY_ESCAPE ? GLFW.GLFW_KEY_UNKNOWN : keyCode);
            bindingModule = null;
            return true;
        }

        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!search.isEmpty()) {
                    search = search.substring(0, search.length() - 1);
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                if (!search.isEmpty()) {
                    search = "";
                    return true;
                }
                searchFocused = false;
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (searchFocused && !Character.isISOControl(chr) && search.length() < 32) {
            search += chr;
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public void close() {
        config.setEnabled(false);
        if (client != null) {
            client.setScreen(null);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ------------------------------------------------------------------ helpers

    private void toggleExpanded(Module module) {
        if (!expanded.remove(module)) {
            expanded.add(module);
        }
    }

    private void drawChevron(DrawContext context, float x, float y, boolean down, int color) {
        drawChevron(context, x, y, false, color, down);
    }

    private void drawChevron(DrawContext context, float x, float y, boolean expandable, int color, boolean open) {
        // Three stacked rows make a cheap, crisp chevron.
        if (open) {
            Render2D.rect(context, x, y + 4, 1, 1, color);
            Render2D.rect(context, x + 4, y + 4, 1, 1, color);
            Render2D.rect(context, x + 1, y + 3, 1, 1, color);
            Render2D.rect(context, x + 3, y + 3, 1, 1, color);
            Render2D.rect(context, x + 2, y + 2, 1, 1, color);
        } else {
            Render2D.rect(context, x, y + 1, 1, 1, color);
            Render2D.rect(context, x + 4, y + 1, 1, 1, color);
            Render2D.rect(context, x + 1, y + 2, 1, 1, color);
            Render2D.rect(context, x + 3, y + 2, 1, 1, color);
            Render2D.rect(context, x + 2, y + 3, 1, 1, color);
        }
    }

    private int glass(int color) {
        int alpha = (int) (ColorUtil.alpha(color) * config.getOpacity());
        return ColorUtil.withAlpha(color, alpha);
    }

    private static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private void drawText(DrawContext context, String text, float x, float y, int color, boolean shadow) {
        context.drawText(textRenderer, text, (int) x, (int) y, color, shadow);
    }

    private void drawCentered(DrawContext context, String text, float cx, float y, int color, boolean shadow) {
        context.drawText(textRenderer, text, (int) (cx - textRenderer.getWidth(text) / 2f), (int) y, color, shadow);
    }

    private String trim(String text, float maxWidth) {
        if (textRenderer.getWidth(text) <= maxWidth) {
            return text;
        }
        StringBuilder builder = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (textRenderer.getWidth(builder.toString() + c) > maxWidth - 4) {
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
        try {
            return InputUtil.fromKeyCode(key, 0).getLocalizedText().getString().toUpperCase(Locale.ROOT);
        } catch (Throwable ignored) {
            return "KEY";
        }
    }

    private static final class Panel {
        final Category category;
        final Anim anim = new Anim(0f, 16f);
        float x;
        float y;
        float scroll;
        boolean collapsed;
        boolean moved;

        Panel(Category category) {
            this.category = category;
        }
    }

    private record Zone(float x, float y, float w, float h, Consumer<Integer> action) {
    }
}
