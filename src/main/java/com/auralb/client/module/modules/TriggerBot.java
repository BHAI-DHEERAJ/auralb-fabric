package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.concurrent.ThreadLocalRandom;

public class TriggerBot extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 3.2, 1.0, 6.0, 0.1));
    private final NumberSetting cps = add(new NumberSetting("CPS", 9.0, 1.0, 20.0, 0.5));
    private final NumberSetting jitter = add(new NumberSetting("Jitter", 15.0, 0.0, 100.0, 1.0, "%"));
    private final ModeSetting timing = add(new ModeSetting("Timing", "Full Charge",
            "Full Charge", "Fast"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", true));
    private final BoolSetting weaponOnly = add(new BoolSetting("Weapon Only", false));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));
    private final BoolSetting pauseEating = add(new BoolSetting("Pause While Eating", true));

    private int delayTicks;

    public TriggerBot() {
        super("TriggerBot", "Attacks the crosshair target.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        delayTicks = 0;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().gui.screen() != null || mc().player.isDeadOrDying()) {
            return;
        }
        if (Freecam.isActive()) {
            return;
        }
        if (pauseEating.get() && mc().player.isUsingItem()) {
            return;
        }
        if (weaponOnly.get() && !isWeapon()) {
            return;
        }
        if ("Full Charge".equals(timing.get())
                && mc().player.getAttackStrengthScale(1.0f) < 0.95f) {
            return;
        }
        if (delayTicks > 0) {
            delayTicks--;
            return;
        }

        Entity target = resolveTarget();
        if (target == null) {
            return;
        }

        try {
            mc().gameMode.attack(mc().player, target);
        } catch (Throwable ignored) {
            return;
        }
        if (swing.get()) {
            try {
                mc().player.swing(InteractionHand.MAIN_HAND,
                        mc().player.getMainHandItem().getAttackAnimation(), false);
            } catch (Throwable ignored) {
            }
        }

        double base = 1000.0 / Math.max(0.1, cps.get());
        double variance = base * (jitter.get() / 100.0);
        double delayMs = variance <= 0.0
                ? base
                : base + ThreadLocalRandom.current().nextDouble(-variance, variance);
        long ms = Math.max(50L, (long) delayMs);
        delayTicks = Math.max(1, (int) Math.round(ms / 50.0));
    }

    private boolean isWeapon() {
        var stack = mc().player.getMainHandItem();
        if (stack.isEmpty()) {
            return false;
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.endsWith("_sword") || path.endsWith("_axe") || path.equals("trident")
                || path.equals("mace");
    }

    private Entity resolveTarget() {
        double maxRange = Math.min(range.get(), mc().player.entityInteractionRange());
        HitResult hit = mc().hitResult;
        if (hit instanceof EntityHitResult entityHit) {
            Entity e = entityHit.getEntity();
            if (valid(e, maxRange)) {
                return e;
            }
        }
        return null;
    }

    private boolean valid(Entity entity, double maxRange) {
        if (!(entity instanceof LivingEntity living) || entity == mc().player) {
            return false;
        }
        if (living.isDeadOrDying() || living.getHealth() <= 0.0f) {
            return false;
        }
        if (entity instanceof Player) {
            if (!players.get()) {
                return false;
            }
        } else if (entity instanceof Mob) {
            if (!mobs.get()) {
                return false;
            }
        } else {
            return false;
        }
        return mc().player.distanceTo(entity) <= maxRange;
    }
}
