package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Critical hits on every attack.
 *
 * <p>A critical hit only happens when the attacker is falling when the server applies the hit.
 * So the attack is held in {@link #interceptAttack}, the player jumps, and the hit is sent once
 * the player is off the ground and falling. Holding the attack key repeats this naturally.
 */
public class Critical extends Module {

    private final BoolSetting autoJump = add(new BoolSetting("Auto Jump", true));
    private final BoolSetting waitForDrop = add(new BoolSetting("Wait For Fall", true));

    private Entity pending;
    private int pendingTicks;

    public Critical() {
        super("Critical", "Jumps before an attack so every hit crits.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        pending = null;
        pendingTicks = 0;
    }

    @Override
    public void onTick() {
        if (pending != null) {
            pendingTicks++;
            if (pendingTicks > 20 || pending.isRemoved() || !pending.isAlive()
                    || mc().level == null || pending.level() != mc().level) {
                pending = null;
            } else if (canCrit(mc().player)) {
                Entity target = pending;
                pending = null;
                if (mc().gameMode != null) {
                    mc().gameMode.attack(mc().player, target);
                }
            }
        }

        if (!autoJump.get() || pending != null || mc().player == null || mc().options == null) {
            return;
        }
        if (!mc().player.onGround() || mc().gui.screen() != null) {
            return;
        }
        // Pre-jump while the attack key is held and a mob is under the crosshair.
        if (mc().options.keyAttack.isDown()
                && mc().hitResult instanceof net.minecraft.world.phys.EntityHitResult) {
            mc().player.jumpFromGround();
        }
    }

    /** Called from the attack mixin. Returns true when the attack must be delayed. */
    public static boolean interceptAttack(Player player, Entity target) {
        AuraLB client = AuraLB.get();
        if (client == null) {
            return false;
        }
        Critical module = client.getModuleManager().get(Critical.class);
        if (module == null || !module.isEnabled() || player == null || target == null) {
            return false;
        }
        if (!module.waitForDrop.get()) {
            return false;
        }
        if (canCrit(player)) {
            return false;
        }
        module.pending = target;
        module.pendingTicks = 0;
        if (module.autoJump.get() && player.onGround()) {
            player.jumpFromGround();
        }
        return true;
    }

    private static boolean canCrit(Player player) {
        return player != null
                && player.fallDistance > 0.0
                && !player.onGround()
                && !player.isInWater()
                && !player.isPassenger()
                && !player.hasEffect(MobEffects.BLINDNESS)
                && !player.isSpectator();
    }
}
