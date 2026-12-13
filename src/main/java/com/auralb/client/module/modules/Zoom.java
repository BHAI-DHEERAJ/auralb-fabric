package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.util.Mth;

/**
 * Hold-to-zoom.
 *
 * <p>The module is a hold module: it is on only while its key is held, handled by
 * {@code ModuleManager}. The field of view is scaled in {@code CameraMixin} and interpolated per
 * frame, so the zoom eases in instead of jumping between 20 Hz tick steps.
 */
public class Zoom extends Module {

    private final NumberSetting zoom = add(new NumberSetting("Zoom", 4.0, 1.5, 20.0, 0.5, "x"));
    private final NumberSetting smoothness = add(new NumberSetting("Smoothness", 0.5, 0.0, 0.95, 0.05));
    private final BoolSetting reduceSensitivity = add(new BoolSetting("Reduce Sensitivity", true));

    /** Current scale applied to the FOV: 1.0 is unzoomed, 1/zoom is fully zoomed. */
    private float current = 1.0f;
    private long lastFrameNs;

    public Zoom() {
        super("Zoom", "Hold to zoom in.", Category.RENDER);
        setKeybind(InputConstants.KEY_C);
    }

    @Override
    public boolean isHoldMode() {
        return true;
    }

    @Override
    public void onEnable() {
        lastFrameNs = 0;
    }

    @Override
    public void onDisable() {
        current = 1.0f;
        lastFrameNs = 0;
    }

    /** Called every frame from the camera hook. */
    public static float apply(float fov) {
        Zoom module = instance();
        if (module == null || !module.isEnabled()) {
            return fov;
        }
        return module.animate(fov);
    }

    /** Mouse delta multiplier used by the mouse hook; 1.0 means no change. */
    public static double sensitivityScale() {
        Zoom module = instance();
        if (module == null || !module.isEnabled() || !module.reduceSensitivity.get()) {
            return 1.0;
        }
        return Mth.clamp(module.current, 0.05f, 1.0f);
    }

    private static Zoom instance() {
        AuraLB client = AuraLB.get();
        if (client == null) {
            return null;
        }
        return client.getModuleManager().get(Zoom.class);
    }

    private float animate(float fov) {
        long now = System.nanoTime();
        double delta = lastFrameNs == 0 ? 0.016 : Math.min(0.1, (now - lastFrameNs) / 1.0e9);
        lastFrameNs = now;

        float target = 1.0f / zoom.getFloat();
        double speed = 6.0 + 26.0 * (1.0 - smoothness.get());
        float blend = (float) (1.0 - Math.exp(-delta * speed));
        current += (target - current) * blend;
        if (Math.abs(target - current) < 0.001f) {
            current = target;
        }
        return fov * current;
    }
}
