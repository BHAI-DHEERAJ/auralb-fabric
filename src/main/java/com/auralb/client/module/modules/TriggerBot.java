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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

public class TriggerBot extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 3.2, 1.0, 6.0, 0.1));
    private final NumberSetting cps = add(new NumberSetting("CPS", 9.0, 1.0, 20.0, 0.5));
    private final NumberSetting jitter = add(new NumberSetting("Jitter", 15.0, 0.0, 100.0, 1.0, "%"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", true));
    private final BoolSetting hostileOnly = add(new BoolSetting("Hostile Only", false));
    private final BoolSetting passives = add(new BoolSetting("Animals", false));
    private final BoolSetting weaponOnly = add(new BoolSetting("Weapon Only", false));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));
    private final BoolSetting rotate = add(new BoolSetting("Rotate", false));
    private final BoolSetting ignoreInvisible = add(new BoolSetting("Ignore Invisible", true));
    private final BoolSetting onlyReady = add(new BoolSetting("Only Ready", true));
    private final ModeSetting priority = add(new ModeSetting("Priority", "Crosshair", "Crosshair", "Health", "Distance"));

    private long nextHit;

    public TriggerBot() {
        super("TriggerBot", "Attacks whatever the crosshair is on, with humanised timing.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        nextHit = 0;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().gui.screen() != null || mc().player.isDeadOrDying()) {
            return;
        }
        // The crosshair belongs to the freecam, not the body.
        if (Freecam.isActive()) {
            return;
        }
        // 1.9+ combat: never swing before the cooldown bar is full.
        if (onlyReady.get() && mc().player.getAttackStrengthScale(0.5f) < 0.92f) {
            return;
        }
        if (weaponOnly.get() && !isWeapon()) {
            return;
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

        mc().gameMode.attack(mc().player, target);
        if (swing.get()) {
            mc().player.swing(InteractionHand.MAIN_HAND,
                    mc().player.getMainHandItem().getAttackAnimation(), false);
        }

        double base = 1000.0 / Math.max(0.1, cps.get());
        double variance = base * (jitter.get() / 100.0);
        long delay;
        if (variance <= 0.0) {
            delay = (long) base;
        } else {
            delay = (long) (base + ThreadLocalRandom.current().nextDouble(-variance, variance));
        }
        if (delay < 1) {
            delay = 1;
        }
        nextHit = now + delay;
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
        // Reach is decided by the server: never aim beyond the vanilla entity interaction range,
        // otherwise the attack packet is ignored and the trigger appears to "sometimes" work.
        double maxRange = Math.min(range.get(), mc().player.entityInteractionRange() + 0.05);

        if (priority.is("Crosshair")) {
            HitResult hit = mc().hitResult;
            if (hit instanceof EntityHitResult entityHit && valid(entityHit.getEntity(), maxRange)) {
                return entityHit.getEntity();
            }
            return raycastEntity(maxRange);
        }

        Entity best = null;
        double bestValue = Double.MAX_VALUE;
        for (Entity entity : com.auralb.client.util.Entities.all()) {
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

    /** Fallback raycast using the vanilla entity pick so the trigger still fires when the
     *  crosshair pick is stale. */
    private Entity raycastEntity(double reach) {
        Vec3 eye = mc().player.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(mc().player.getXRot(), mc().player.getYRot());
        Vec3 end = eye.add(look.scale(reach));
        net.minecraft.world.level.ClipContext clip = new net.minecraft.world.level.ClipContext(
                eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, mc().player);
        net.minecraft.world.phys.BlockHitResult blockHit = mc().level.clip(clip);
        if (blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            end = blockHit.getLocation();
        }
        net.minecraft.world.phys.AABB box = mc().player.getBoundingBox()
                .expandTowards(look.scale(reach)).inflate(1.0);
        net.minecraft.world.phys.EntityHitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil
                .getEntityHitResult(mc().player, eye, end, box,
                        e -> valid(e, reach), eye.distanceToSqr(end));
        return hit == null ? null : hit.getEntity();
    }

    private boolean valid(Entity entity, double maxRange) {
        if (!(entity instanceof LivingEntity living) || entity == mc().player) {
            return false;
        }
        if (living.isDeadOrDying() || living.getHealth() <= 0) {
            return false;
        }
        if (ignoreInvisible.get() && living.isInvisible()) {
            return false;
        }
        if (entity instanceof Player) {
            if (!players.get()) {
                return false;
            }
            if (mc().player.isAlliedTo(entity)) {
                return false;
            }
        } else if (entity instanceof net.minecraft.world.entity.Mob mob) {
            if (!mobs.get()) {
                return false;
            }
            if (hostileOnly.get() && !(mob instanceof net.minecraft.world.entity.monster.Enemy)) {
                return false;
            }
            if (!passives.get() && mob instanceof net.minecraft.world.entity.animal.Animal) {
                return false;
            }
            if (mob instanceof net.minecraft.world.entity.npc.Npc) {
                return false;
            }
        } else {
            // Armour stands, boats, projectiles: nothing to hit.
            return false;
        }
        return mc().player.distanceTo(entity) <= maxRange;
    }
}
