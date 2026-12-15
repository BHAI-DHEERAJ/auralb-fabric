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

/**
 * Attacks whatever the crosshair is on.
 *
 * <p>The old build attacked once and then went quiet, for three reasons that are all gone now:
 * it gated on a half-charged attack bar, so every hit reset the charge and landed weak; it kept
 * sending hits inside the ten-tick server invulnerability window, where damage is silently dropped;
 * and it scheduled the next hit after the attack call, so any throw below the attack (the swing
 * animation lookup) re-fired the module every tick into those same dead frames.
 *
 * <p>Now: the next attack time is written before anything is sent, a full charge is required by
 * default, and one target cannot be hit twice inside its invulnerability window.
 *
 * <p>{@code Timing}: {@code Full Charge} waits for the vanilla attack bar, which is correct for
 * cooldown combat (1.9+ servers). {@code Fast} keeps the CPS limiter and the invulnerability guard
 * but skips the charge gate, which is the shape 1.8-era servers want.
 */
public class TriggerBot extends Module {

    /** Server invulnerability after a hit. A second hit inside this window deals nothing. */
    private static final int HIT_WINDOW_TICKS = 10;

    /** Below this charge the hit is weak; above it the swing is treated as full. */
    private static final float FULL_CHARGE = 0.95f;

    /** Floor between two attacks, so a misconfigured CPS cannot turn into a packet flood. */
    private static final long MIN_INTERVAL_MS = 50L;

    private final NumberSetting range = add(new NumberSetting("Range", 3.2, 1.0, 6.0, 0.1));
    private final NumberSetting cps = add(new NumberSetting("CPS", 9.0, 1.0, 20.0, 0.5));
    private final NumberSetting jitter = add(new NumberSetting("Jitter", 15.0, 0.0, 100.0, 1.0, "%"));
    private final ModeSetting timing = add(new ModeSetting("Timing", "Full Charge",
            "Full Charge", "Fast"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", true));
    private final BoolSetting weaponOnly = add(new BoolSetting("Weapon Only", false));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));

    private long nextAttackMs;
    private int lastTargetId = -1;
    private int lastHitTick = -HIT_WINDOW_TICKS;

    public TriggerBot() {
        super("TriggerBot", "Attacks the crosshair target on a humanised CPS.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        nextAttackMs = 0;
        lastTargetId = -1;
        lastHitTick = -HIT_WINDOW_TICKS;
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
        if (weaponOnly.get() && !isWeapon()) {
            return;
        }
        if ("Full Charge".equals(timing.get())
                && mc().player.getAttackStrengthScale(1.0f) < FULL_CHARGE) {
            return;
        }

        Entity target = resolveTarget();
        if (target == null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now < nextAttackMs) {
            return;
        }

        // One target cannot take damage twice inside its invulnerability window.
        if (target.getId() == lastTargetId
                && mc().player.tickCount - lastHitTick < HIT_WINDOW_TICKS) {
            return;
        }

        // Scheduled before the send: a throw below must not re-arm the module this tick.
        nextAttackMs = now + interval();
        lastTargetId = target.getId();
        lastHitTick = mc().player.tickCount;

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
                // A missing swing animation is cosmetic; the attack already left.
            }
        }
    }

    private long interval() {
        double base = 1000.0 / Math.max(0.1, cps.get());
        double variance = base * (jitter.get() / 100.0);
        double delay = variance <= 0.0
                ? base
                : base + ThreadLocalRandom.current().nextDouble(-variance, variance);
        return Math.max(MIN_INTERVAL_MS, (long) delay);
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

        // Whatever the crosshair is actually on wins.
        HitResult hit = mc().hitResult;
        if (hit instanceof EntityHitResult entityHit) {
            Entity e = entityHit.getEntity();
            if (valid(e, maxRange)) {
                return e;
            }
        }

        // Fallback: nearest valid entity along the look vector, stopped by the first block.
        net.minecraft.world.phys.Vec3 eye = mc().player.getEyePosition();
        net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation(
                mc().player.getXRot(), mc().player.getYRot());
        net.minecraft.world.phys.Vec3 end = eye.add(look.scale(maxRange));
        net.minecraft.world.level.ClipContext clip = new net.minecraft.world.level.ClipContext(
                eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, mc().player);
        net.minecraft.world.phys.BlockHitResult blockHit = mc().level.clip(clip);
        if (blockHit.getType() != HitResult.Type.MISS) {
            end = blockHit.getLocation();
        }
        net.minecraft.world.phys.AABB box = mc().player.getBoundingBox()
                .expandTowards(look.scale(maxRange)).inflate(1.0);
        net.minecraft.world.phys.EntityHitResult er = net.minecraft.world.entity.projectile.ProjectileUtil
                .getEntityHitResult(mc().player, eye, end, box, e -> valid(e, maxRange),
                        eye.distanceToSqr(end));
        return er == null ? null : er.getEntity();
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
