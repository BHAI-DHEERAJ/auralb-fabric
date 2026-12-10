package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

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
        if (mc().player != null && mode.is("Night Vision")) {
            mc().player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
        if (previousGamma >= 0 && mc().options != null) {
            mc().options.getGamma().setValue(previousGamma);
            previousGamma = -1;
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().world == null) {
            return;
        }

        if (mode.is("Night Vision")) {
            StatusEffectInstance current = mc().player.getStatusEffect(StatusEffects.NIGHT_VISION);
            // Short duration so it expires with the module; re-applied with a buffer.
            if (current == null || current.getDuration() < 200) {
                mc().player.addStatusEffect(new StatusEffectInstance(
                        StatusEffects.NIGHT_VISION, strength.getInt(), 0,
                        false, false, false));
            }
            return;
        }

        if (previousGamma < 0) {
            previousGamma = mc().options.getGamma().getValue();
        }
        if (mc().options.getGamma().getValue() < 1.0) {
            mc().options.getGamma().setValue(1.0);
        }
    }
}
