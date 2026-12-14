package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.MoveOverride;
import net.minecraft.world.phys.Vec3;

/**
 * Plain walking to a flat coordinate: no path search and no block breaking.
 *
 * <p>The player always faces the target and walks straight at it. A jump goes in when a block
 * stops the feet or the player is in water. Set the target with {@code .walkto <x> <z>}, or type the
 * numbers in the module settings and switch it on.</p>
 */
public class WalkTo extends Module {

    private final NumberSetting targetX = add(new NumberSetting("Target X", 100.0,
            -30000000.0, 30000000.0, 1.0));
    private final NumberSetting targetZ = add(new NumberSetting("Target Z", 100.0,
            -30000000.0, 30000000.0, 1.0));
    private final NumberSetting arrival = add(new NumberSetting("Arrival Radius", 2.0, 0.5, 16.0, 0.5, "m"));
    private final BoolSetting sprint = add(new BoolSetting("Sprint", true));
    private final BoolSetting autoJump = add(new BoolSetting("Auto Jump", true));
    private final BoolSetting stopStuck = add(new BoolSetting("Stop If Stuck", true));

    private int stuckTicks;
    private int jumpCooldown;
    private Vec3 lastPosition = Vec3.ZERO;

    public WalkTo() {
        super("WalkTo", "Walks straight to a flat coordinate without mining.", Category.WORLD);
    }

    /** Used by the .walkto command. */
    public void setTarget(double x, double z) {
        targetX.setValue(x);
        targetZ.setValue(z);
        stuckTicks = 0;
        jumpCooldown = 0;
        lastPosition = Vec3.ZERO;
        if (!isEnabled()) {
            setEnabled(true);
        }
    }

    public void stopWalking() {
        MoveOverride.clear();
        if (isEnabled()) {
            setEnabled(false);
        }
    }

    public double getTargetX() {
        return targetX.get();
    }

    public double getTargetZ() {
        return targetZ.get();
    }

    @Override
    public void onEnable() {
        stuckTicks = 0;
        jumpCooldown = 0;
        lastPosition = Vec3.ZERO;
    }

    @Override
    public void onDisable() {
        MoveOverride.clear();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (mc().player.isDeadOrDying()) {
            MoveOverride.clear();
            return;
        }

        double dx = targetX.get() + 0.5 - mc().player.getX();
        double dz = targetZ.get() + 0.5 - mc().player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);

        if (distance <= arrival.get()) {
            MoveOverride.clear();
            CommandManager.reply("Reached " + (int) targetX.get() + " " + (int) targetZ.get());
            setEnabled(false);
            return;
        }

        faceTarget(dx, dz);

        if (jumpCooldown > 0) {
            jumpCooldown--;
        }
        boolean inWater = mc().player.isInWater() || mc().player.isInLava();
        boolean jump = autoJump.get() && jumpCooldown == 0
                && (inWater || mc().player.horizontalCollision);
        MoveOverride.forward(jump, sprint.get());

        // Stuck handling: a jump first, then stop when the player cannot move at all.
        if (mc().player.position().distanceToSqr(lastPosition) < 0.0025) {
            stuckTicks++;
            if (stuckTicks == 25 && autoJump.get()) {
                mc().player.jumpFromGround();
                jumpCooldown = 10;
            }
            if (stuckTicks > 100) {
                stuckTicks = 0;
                MoveOverride.clear();
                if (stopStuck.get()) {
                    CommandManager.reply("WalkTo stuck, stopped");
                    setEnabled(false);
                    return;
                }
            }
        } else {
            stuckTicks = 0;
        }
        lastPosition = mc().player.position();
    }

    /** Turns the player toward the target and keeps the pitch as it is. */
    private void faceTarget(double dx, double dz) {
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        mc().player.setYRot(yaw);
        mc().player.setYHeadRot(yaw);
    }
}
