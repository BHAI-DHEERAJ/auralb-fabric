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
    private final BoolSetting ignoreInvisible = add(new BoolSetting("Ignore Invisible", true));

    private long nextHit;

    public TriggerBot() {
        super("TriggerBot", "Attacks whatever the crosshair is on.", Category.COMBAT);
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
        if (Freecam.isActive()) {
            return;
        }
        if (weaponOnly.get() && !isWeapon()) {
            return;
        }

        // Cooldown: only attack when the attack bar is full.
        if (mc().player.getAttackStrengthScale(1.0f) < 0.95f) {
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

        mc().gameMode.attack(mc().player, target);
        if (swing.get()) {
            mc().player.swing(InteractionHand.MAIN_HAND,
                    mc().player.getMainHandItem().getAttackAnimation(), false);
        }

        double base = 1000.0 / Math.max(0.1, cps.get());
        double variance = base * (jitter.get() / 100.0);
        long delay = (long) (variance <= 0.0 ? base
                : base + ThreadLocalRandom.current().nextDouble(-variance, variance));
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
        double maxRange = Math.min(range.get(), mc().player.entityInteractionRange());

        // First: whatever the crosshair is actually on.
        HitResult hit = mc().hitResult;
        if (hit instanceof EntityHitResult entityHit) {
            Entity e = entityHit.getEntity();
            if (valid(e, maxRange)) {
                return e;
            }
        }

        // Fallback: nearest valid entity along the look vector.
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
            return false;
        }
        return mc().player.distanceTo(entity) <= maxRange;
    }
}