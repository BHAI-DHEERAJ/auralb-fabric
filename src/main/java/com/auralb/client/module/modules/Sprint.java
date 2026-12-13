package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;

/** Keeps the player sprinting whenever the forward key is held. */
public class Sprint extends Module {

    private final BoolSetting stopWhenSneaking = add(new BoolSetting("Stop When Sneaking", true));

    public Sprint() {
        super("Sprint", "Sprints whenever you move forward.", Category.CLIENT);
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().options == null) {
            return;
        }
        if (stopWhenSneaking.get() && mc().player.isShiftKeyDown()) {
            return;
        }
        if (mc().options.keyUp.isDown() && !mc().player.isSprinting()) {
            mc().player.setSprinting(true);
        }
    }
}
