package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;

/** Disables camera / view bobbing while it is on. */
public class NoBobbing extends Module {

    private Boolean previousBob = null;

    public NoBobbing() {
        super("NoBobbing", "Stops view bobbing while moving.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        previousBob = null;
    }

    @Override
    public void onDisable() {
        if (previousBob != null && mc().options != null) {
            try {
                mc().options.bobView().set(previousBob);
            } catch (Throwable ignored) {
            }
            previousBob = null;
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().options == null) {
            return;
        }
        try {
            if (previousBob == null) {
                previousBob = mc().options.bobView().get();
            }
            if (mc().options.bobView().get()) {
                mc().options.bobView().set(false);
            }
        } catch (Throwable ignored) {
        }
    }
}