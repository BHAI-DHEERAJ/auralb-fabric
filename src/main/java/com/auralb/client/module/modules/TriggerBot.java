package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.concurrent.ThreadLocalRandom;

public class TriggerBot extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 3.2, 1.0, 6.0, 0.1));
    private final NumberSetting cps = add(new NumberSetting("CPS", 9.0, 1.0, 20.0, 0.5));
    private final NumberSetting jitter = add(new NumberSetting("Jitter", 15.0, 0.0, 100.0, 1.0, "%"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", false));
    private final BoolSetting weaponOnly = add(new BoolSetting("Weapon Only", false));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));
    private final BoolSetting rotate = add(new BoolSetting("Rotate", false));
    private final BoolSetting ignoreInvisible = add(new BoolSetting("Ignore Invisible", true));
    private final BoolSetting onlyReady = add(new BoolSetting("Only Ready", true));
    private final ModeSetting priority = add(new ModeSetting("Priority", "Crosshair", "Crosshair", "Health", "Distance"));

    private long nextHit;

    public TriggerBot() {
        super("TriggerBot", "Attacks whatever the crosshair is on, with humanised timing.", Category.COMBAT);
        setKeybind(org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN);
    }

    @Override
    public void onDisable() {
        nextHit = 0;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().world == null || mc().interactionManager == null) {
            return;
        }
        if (mc().currentScreen != null || mc().player.isDead()) {
            return;
        }
        // The crosshair belongs to the freecam, not the body.
        if (com.auralb.client.module.modules.Freecam.isActive()) {
            return;
        }
        // 1.9+ combat: never swing before the cooldown bar is full.
        if (onlyReady.get() && mc().player.getAttackCooldownProgress(0f) < 0.92f) {
            return;
        }
        if (weaponOnly.get()) {
            var held = mc().player.getMainHandStack().getItem();
            boolean isWeapon = held instanceof net.minecraft.item.SwordItem
                    || held instanceof net.minecraft.item.AxeItem
                    || held instanceof net.minecraft.item.TridentItem
                    || held == net.minecraft.item.Items.MACE;
            if (!isWeapon) {
                return;
            }
        }

        Entity target = resolveTarget();
        if (target == null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now < nextHit) {
            return;
        }

        if (rotate.get()) {
            com.auralb.client.util.RotationUtil.rotateTowards(
                    com.auralb.client.util.RotationUtil.anglesTo(target.getBoundingBox().getCenter()), 28f);
        }

        mc().interactionManager.attackEntity(mc().player, target);
        if (swing.get()) {
            mc().player.swingHand(Hand.MAIN_HAND);
        }

        double base = 1000.0 / Math.max(0.1, cps.get());
        double variance = base * (jitter.get() / 100.0);
        nextHit = now + (long) (base + ThreadLocalRandom.current().nextDouble(-variance, variance));
    }

    private Entity resolveTarget() {
        double maxRange = range.get();

        if (priority.is("Crosshair")) {
            HitResult hit = mc().crosshairTarget;
            if (hit instanceof EntityHitResult entityHit) {
                return valid(entityHit.getEntity(), maxRange) ? entityHit.getEntity() : null;
            }
            return null;
        }

        Entity best = null;
        double bestValue = Double.MAX_VALUE;
        for (Entity entity : mc().world.getEntities()) {
            if (!valid(entity, maxRange)) {
                continue;
            }
            double value = priority.is("Health") && entity instanceof LivingEntity living
                    ? living.getHealth()
                    : mc().player.distanceTo(entity);
            if (value < bestValue) {
                bestValue = value;
                best = entity;
            }
        }
        return best;
    }

    private boolean valid(Entity entity, double maxRange) {
        if (!(entity instanceof LivingEntity living) || entity == mc().player) {
            return false;
        }
        if (living.isDead() || living.getHealth() <= 0) {
            return false;
        }
        if (ignoreInvisible.get() && living.isInvisible()) {
            return false;
        }
        if (entity instanceof PlayerEntity) {
            if (!players.get()) {
                return false;
            }
            if (mc().player.isTeammate(entity) && mc().player != entity) {
                return false;
            }
        } else if (!mobs.get()) {
            return false;
        }
        return mc().player.distanceTo(entity) <= maxRange;
    }
}
