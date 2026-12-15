package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import com.auralb.client.util.Entities;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class KillAura extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 3.0, 1.0, 6.0, 0.1, "m"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", true));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));

    public KillAura() {
        super("KillAura", "Attacks nearby entities automatically.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().player.isDeadOrDying()) {
            return;
        }

        List<Entity> targets = new ArrayList<>();
        for (Entity e : Entities.all()) {
            if (!(e instanceof LivingEntity living) || e == mc().player) {
                continue;
            }
            if (!living.isAlive()) {
                continue;
            }
            if (living instanceof Player p) {
                if (!players.get()) continue;
                if (p.isCreative() || p.isSpectator()) continue;
            } else {
                if (!mobs.get()) continue;
            }
            if (mc().player.distanceTo(e) > range.get()) continue;
            targets.add(e);
        }
        targets.sort(Comparator.comparingDouble(e -> mc().player.distanceTo(e)));

        if (targets.isEmpty()) {
            return;
        }
        Entity target = targets.get(0);

        if (mc().player.getAttackStrengthScale(0.5f) < 1.0f) {
            return;
        }
        if (mc().player.cannotAttackWithItem(mc().player.getItemInHand(InteractionHand.MAIN_HAND), 0)) {
            return;
        }

        mc().gameMode.attack(mc().player, target);
        if (swing.get()) {
            net.minecraft.world.item.component.SwingAnimation anim =
                    mc().player.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation();
            if (anim != null) {
                mc().player.swing(InteractionHand.MAIN_HAND, anim, true);
            }
        }
    }
}
