package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Flies for you while you ride an entity.
 *
 * <p>Mount a boat, horse, pig or strider and turn the module on. Each tick the ridden entity gets a
 * velocity from your look direction and your keys: forward/back, left/right, jump up and sneak
 * down. Gravity is switched off for the entity while the module is on, so it stays in the air.</p>
 *
 * <p>The server still checks the entity, so on a strict server the flight can be pulled back. The
 * client movement is the fastest thing a client can do.</p>
 */
public class EntityFly extends Module {

    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.1, 10.0, 0.1));
    private final BoolSetting noGravity = add(new BoolSetting("No Gravity", true));
    private final BoolSetting verticalKeys = add(new BoolSetting("Vertical Keys", true));

    private Entity lastVehicle;

    public EntityFly() {
        super("EntityFly", "Flies while you ride an entity: look and use the movement keys.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        lastVehicle = null;
        CommandManager.reply("EntityFly: mount a boat or an animal first");
    }

    @Override
    public void onDisable() {
        releaseVehicle();
        lastVehicle = null;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (mc().player.isDeadOrDying() || Freecam.isActive()) {
            return;
        }
        Entity vehicle = mc().player.getVehicle();
        if (vehicle == null) {
            releaseVehicle();
            lastVehicle = null;
            return;
        }
        if (lastVehicle != vehicle) {
            releaseVehicle();
            lastVehicle = vehicle;
        }
        if (noGravity.get()) {
            vehicle.setNoGravity(true);
        }

        double forward = key(mc().options.keyUp.isDown()) - key(mc().options.keyDown.isDown());
        double strafe = key(mc().options.keyRight.isDown()) - key(mc().options.keyLeft.isDown());
        double lift = 0.0;
        if (verticalKeys.get()) {
            lift = key(mc().options.keyJump.isDown()) - key(mc().options.keyShift.isDown());
        }

        if (forward == 0.0 && strafe == 0.0 && lift == 0.0) {
            vehicle.setDeltaMovement(0.0, noGravity.get() ? 0.0 : vehicle.getDeltaMovement().y, 0.0);
            return;
        }

        Vec3 look = mc().player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 1e-4) {
            flat = new Vec3(0.0, 0.0, 1.0);
        }
        flat = flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0.0, flat.x);

        Vec3 direction = flat.scale(forward).add(right.scale(strafe));
        if (direction.lengthSqr() > 1e-4) {
            direction = direction.normalize();
        }
        double vertical = lift;
        if (lift == 0.0 && forward != 0.0) {
            // Looking up or down tilts the flight, like freecam movement.
            vertical = look.y * forward;
        }

        double s = speed.get();
        Vec3 velocity = new Vec3(direction.x * s, vertical * s, direction.z * s);
        vehicle.setDeltaMovement(velocity);
    }

    private void releaseVehicle() {
        if (lastVehicle != null) {
            lastVehicle.setNoGravity(false);
        }
    }

    private static double key(boolean down) {
        return down ? 1.0 : 0.0;
    }
}
