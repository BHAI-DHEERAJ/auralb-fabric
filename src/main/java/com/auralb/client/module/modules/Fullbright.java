package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public class Fullbright extends Module {

    private final ModeSetting mode = add(new ModeSetting("Mode", "Night Vision", "Night Vision", "Vanilla Gamma"));
    private final NumberSetting strength = add(new NumberSetting("Refresh", 400.0, 60.0, 1200.0, 20.0, "ticks"));

    private double previousGamma = -1;

    public Fullbright() {
        super("Fullbright", "Turns the lights on everywhere.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        previousGamma = -1;
    }

    @Override
    public void onDisable() {
        // The applied effect is short-lived; letting it run out avoids stripping a
        // night vision potion the player actually drank.
        if (previousGamma >= 0 && mc().options != null) {
            mc().options.gamma().set(previousGamma);
            previousGamma = -1;
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }

        if (mode.is("Night Vision")) {
            MobEffectInstance current = mc().player.getEffect(MobEffects.NIGHT_VISION);
            // Short duration so it expires with the module; re-applied with a buffer.
            if (current == null || current.getDuration() < 200) {
                mc().player.addEffect(new MobEffectInstance(
                        MobEffects.NIGHT_VISION, strength.getInt(), 0,
                        false, false, false));
            }
            return;
        }

        if (previousGamma < 0) {
            previousGamma = mc().options.gamma().get();
        }
        if (mc().options.gamma().get() < 1.0) {
            mc().options.gamma().set(1.0);
        }
    }
}
