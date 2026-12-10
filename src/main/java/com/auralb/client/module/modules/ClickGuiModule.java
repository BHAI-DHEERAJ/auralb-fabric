package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.ui.ClickGuiScreen;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

public class ClickGuiModule extends Module {

    private final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.7, 1.6, 0.05));
    private final NumberSetting panelWidth = add(new NumberSetting("Panel Width", 210.0, 170.0, 280.0, 5.0, "px"));
    private final NumberSetting opacity = add(new NumberSetting("Glass Opacity", 0.88, 0.25, 1.0, 0.01));
    private final NumberSetting dim = add(new NumberSetting("Backdrop Dim", 0.35, 0.0, 0.85, 0.01));
    private final NumberSetting radius = add(new NumberSetting("Corner Radius", 9.0, 2.0, 16.0, 1.0));
    private final NumberSetting spacing = add(new NumberSetting("Panel Spacing", 12.0, 4.0, 28.0, 1.0));
    private final BoolSetting animations = add(new BoolSetting("Animations", true));
    private final BoolSetting descriptions = add(new BoolSetting("Descriptions", true));
    private final BoolSetting rainbow = add(new BoolSetting("Rainbow Accent", false));
    private final ColorSetting accent = add(new ColorSetting("Accent", 0xFF7AA2FF));

    private ClickGuiScreen screen;

    public ClickGuiModule() {
        super("ClickGUI", "The glass interface.", Category.CLIENT);
        setKeybind(GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    public void open() {
        if (mc().currentScreen != null && !(mc().currentScreen instanceof ClickGuiScreen)) {
            return;
        }
        if (screen == null) {
            screen = new ClickGuiScreen(this);
        }
        mc().setScreen(screen);
    }

    public NumberSetting getScale() {
        return scale;
    }

    public NumberSetting getPanelWidth() {
        return panelWidth;
    }

    public double getOpacity() {
        return opacity.get();
    }

    public double getDim() {
        return dim.get();
    }

    public float getRadius() {
        return radius.getFloat();
    }

    public float getSpacing() {
        return spacing.getFloat();
    }

    public boolean isAnimated() {
        return animations.get();
    }

    public boolean showDescriptions() {
        return descriptions.get();
    }

    public boolean isRainbow() {
        return rainbow.get();
    }

    public int getAccent() {
        if (rainbow.get()) {
            return com.auralb.client.util.ColorUtil.rainbow(4000, 0.62f, 1f, 255);
        }
        return accent.getArgb();
    }

    public int getAccentSecondary() {
        if (rainbow.get()) {
            return com.auralb.client.util.ColorUtil.rainbow(4000, 0.62f, 1f, 255);
        }
        return com.auralb.client.util.ColorUtil.lerp(accent.getArgb(), 0xFFB388FF, 0.45f);
    }

    public float getScaleValue() {
        return scale.getFloat();
    }

    @Override
    public void onDisable() {
        if (mc().currentScreen instanceof ClickGuiScreen gui && gui.isFor(this)) {
            mc().setScreen(null);
        }
    }
}
