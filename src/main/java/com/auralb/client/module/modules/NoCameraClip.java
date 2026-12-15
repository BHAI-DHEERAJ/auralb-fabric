package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;

public class NoCameraClip extends Module {
    public static NoCameraClip instance;

    public NoCameraClip() {
        super("NoCameraClip", "Stops the camera from clipping into blocks.", Category.RENDER);
        instance = this;
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }
}
