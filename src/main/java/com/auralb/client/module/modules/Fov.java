package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.NumberSetting;

/** Replaces the field of view with a fixed value, ignoring the vanilla FOV slider. */
public class Fov extends Module {

    private final NumberSetting fov = add(new NumberSetting("FOV", 100.0, 30.0, 160.0, 1.0));

    public Fov() {
        super("Fov", "Overrides the field of view.", Category.RENDER);
    }

    public static float apply(float vanilla) {
        AuraLB client = AuraLB.get();
        if (client == null) {
            return vanilla;
        }
        Fov module = client.getModuleManager().get(Fov.class);
        if (module == null || !module.isEnabled()) {
            return vanilla;
        }
        return module.fov.getFloat();
    }
}
