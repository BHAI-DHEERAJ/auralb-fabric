package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public class TriggerBot extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 3.0, 1.0, 6.0, 0.1, "m"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", true));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));

    public TriggerBot() {
        super("TriggerBot", "Attacks the entity in your crosshair.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null || mc().hitResult == null) {
            return;
        }
        if (mc().hitResult.getType() != HitResult.Type.ENTITY) {
            return;
        }
        Entity target = ((EntityHitResult) mc().hitResult).getEntity();
        if (!(target instanceof LivingEntity living) || !living.isAlive() || target == mc().player) {
            return;
        }
        if (target instanceof net.minecraft.world.entity.player.Player p) {
            if (!players.get() || p.isCreative() || p.isSpectator()) return;
        } else {
            if (!mobs.get()) return;
        }
        if (mc().player.distanceTo(target) > range.get()) {
            return;
        }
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
