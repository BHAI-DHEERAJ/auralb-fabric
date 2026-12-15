package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Critical hits on a jump.
 *
 * <p>The old build flagged because it jumped from inside the attack handler: {@code jumpFromGround}
 * ran while {@code MultiPlayerGameMode.attack} was executing, i.e. after the tick had already built
 * and sent the movement packet. The server got an upward motion that the client had already
 * described as grounded — the textbook "invalid motion" / flight flag, and it fired on every single
 * hit because the module had no rate limit.
 *
 * <p>Now the jump is only ever requested during {@code attack} and performed in {@link #onTick},
 * where vanilla tick order applies it like a real jump: the packet that follows describes exactly
 * the motion the client is using. On top of that:
 *
 * <ul>
 *   <li>a hit is only held when a crit can actually land, so nothing is delayed for nothing;</li>
 *   <li>sprinting skips the module outright, because vanilla refuses crits while sprinting and the
 *       hold would only stutter the attack;</li>
 *   <li>{@code Crit Chance} keeps the crit rate human instead of 100% of hits;</li>
 *   <li>{@code Max Hold} releases the hit after a few ticks, so a blocked crit never looks like a
 *       player who stopped attacking.</li>
 * </ul>
 */
public class Critical extends Module {

    private final NumberSetting chance = add(new NumberSetting("Crit Chance", 90.0, 0.0, 100.0, 5.0, "%"));
    private final NumberSetting maxHold = add(new NumberSetting("Max Hold", 6.0, 1.0, 20.0, 1.0, "t"));
    private final BoolSetting autoJump = add(new BoolSetting("Auto Jump", true));
    private final BoolSetting waitForFall = add(new BoolSetting("Wait For Fall", true));

    private Entity pending;
    private int pendingTicks;
    private boolean jumpQueued;

    public Critical() {
        super("Critical", "Jumps before a hit so the swing crits, without breaking motion.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        pending = null;
        pendingTicks = 0;
        jumpQueued = false;
    }

    @Override
    public void onTick() {
        if (mc().player == null) {
            return;
        }

        // The jump lives here, never inside the attack call: this is the same path a key press
        // takes, so the movement packet the server receives matches the motion the client applied.
        if (jumpQueued) {
            jumpQueued = false;
            jumpNow();
        }

        if (pending == null) {
            return;
        }

        pendingTicks++;
        if (pendingTicks > maxHold.getInt()
                || pending.isRemoved() || !pending.isAlive()
                || mc().level == null || pending.level() != mc().level) {
            pending = null;
            return;
        }

        if (canCrit(mc().player)) {
            Entity target = pending;
            pending = null;
            if (mc().gameMode != null) {
                mc().gameMode.attack(mc().player, target);
            }
        }
    }

    private void jumpNow() {
        if (!autoJump.get() || mc().player == null) {
            return;
        }
        if (!mc().player.onGround() || mc().player.isInWater() || mc().player.isPassenger()) {
            return;
        }
        // Never fight a jump the player is already holding.
        if (mc().options != null && mc().options.keyJump.isDown()) {
            return;
        }
        mc().player.jumpFromGround();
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
        if (!module.waitForFall.get()) {
            return false;
        }
        // Vanilla refuses crits while sprinting, so holding the hit would stutter for nothing.
        if (player.isSprinting()) {
            return false;
        }
        if (canCrit(player)) {
            return false;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) >= module.chance.get()) {
            return false;
        }
        // Already holding this exact hit: keep the timer running instead of restarting it.
        if (module.pending == target) {
            return true;
        }
        module.pending = target;
        module.pendingTicks = 0;
        if (module.autoJump.get() && player.onGround()) {
            module.jumpQueued = true;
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
