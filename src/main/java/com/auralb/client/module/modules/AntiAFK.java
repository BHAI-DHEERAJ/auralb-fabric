package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.MoveOverride;

import java.util.concurrent.ThreadLocalRandom;

/** Keeps the session active with small, human looking movements. */
public class AntiAFK extends Module {

    private final BoolSetting walk = add(new BoolSetting("Walk", true));
    private final BoolSetting jump = add(new BoolSetting("Jump", false));
    private final BoolSetting look = add(new BoolSetting("Look Around", true));
    private final NumberSetting interval = add(new NumberSetting("Interval", 4.0, 1.0, 30.0, 0.5, "s"));

    private int timer;
    private int walkTicks;

    public AntiAFK() {
        super("AntiAFK", "Random small movements so you are not kicked for inactivity.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        timer = 0;
        walkTicks = 0;
    }

    @Override
    public void onDisable() {
        MoveOverride.clear();
        walkTicks = 0;
    }

    @Override
    public void onTick() {
        if (mc().player == null) {
            return;
        }
        if (walkTicks-- > 0) {
            MoveOverride.forward(jump.get() && walkTicks % 7 == 0, false);
            return;
        }
        MoveOverride.clear();
        if (--timer > 0) {
            return;
        }
        timer = Math.max(20, (int) (interval.get() * 20.0) + ThreadLocalRandom.current().nextInt(40));

        if (look.get()) {
            mc().player.setYRot(ThreadLocalRandom.current().nextFloat() * 360f - 180f);
            mc().player.setXRot(ThreadLocalRandom.current().nextFloat() * 30f - 15f);
            mc().player.setYHeadRot(mc().player.getYRot());
        }
        if (walk.get()) {
            walkTicks = 12 + ThreadLocalRandom.current().nextInt(30);
        }
        if (jump.get() && mc().player.onGround()) {
            mc().player.jumpFromGround();
        }
        if (ThreadLocalRandom.current().nextInt(3) == 0) {
            mc().player.swing(net.minecraft.world.InteractionHand.MAIN_HAND,
                    net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        }
    }
}
