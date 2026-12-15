package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;

public class AutoSneak extends Module {
    public AutoSneak() {
        super("AutoSneak", "Keeps sneak held.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (mc().player == null) return;
        try {
            mc().options.keyShift.setDown(true);
        } catch (Throwable ignored) {
        }
        mc().player.setShiftKeyDown(true);
    }

    @Override
    public void onDisable() {
        try {
            mc().options.keyShift.setDown(false);
        } catch (Throwable ignored) {
        }
        if (mc().player != null) mc().player.setShiftKeyDown(false);
    }
}
