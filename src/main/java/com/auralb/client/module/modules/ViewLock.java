package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;

public class ViewLock extends Module {

    private final BoolSetting lockYaw = add(new BoolSetting("Lock Yaw", true));
    private final BoolSetting lockPitch = add(new BoolSetting("Lock Pitch", true));

    private float savedYaw;
    private float savedPitch;

    public ViewLock() {
        super("ViewLock", "Locks your camera yaw and pitch.", Category.CLIENT);
    }

    @Override
    public void onEnable() {
        if (mc().player != null) {
            savedYaw = mc().player.getYRot();
            savedPitch = mc().player.getXRot();
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null) {
            return;
        }
        if (lockYaw.get()) {
            mc().player.setYRot(savedYaw);
            mc().player.yRotO = savedYaw;
        }
        if (lockPitch.get()) {
            mc().player.setXRot(savedPitch);
            mc().player.xRotO = savedPitch;
        }
    }
}
