package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Flies for you while you ride an entity.
 *
 * <p>Mount a boat, minecart, horse, pig or strider and turn the module on. Each tick the ridden
 * entity is moved along your look direction and your keys: forward/back, left/right, jump up and
 * sneak down. The new position also goes to the server with a "move vehicle" packet, so the server
 * keeps the entity with you. Gravity is off for the entity while the module is on.</p>
 */
public class EntityFly extends Module {

    private final ModeSetting mode = add(new ModeSetting("Mode", "Bypass", "Bypass", "Normal"));
    private final NumberSetting speed = add(new NumberSetting("Speed", 10.0, 1.0, 60.0, 1.0, "m/s"));
    private final NumberSetting maxStep = add(new NumberSetting("Max Step", 0.4, 0.1, 1.5, 0.1, "m"));
    private final BoolSetting noGravity = add(new BoolSetting("No Gravity", true));
    private final BoolSetting verticalKeys = add(new BoolSetting("Vertical Keys", true));
    private final BoolSetting sendPacket = add(new BoolSetting("Move Packet", true));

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

        // The speed setting is blocks per second; the tick works in blocks per tick.
        double step = speed.get() / 20.0;
        boolean bypass = mode.is("Bypass");
        if (bypass) {
            // Small steps look like normal vehicle motion, so the server accepts each move.
            step = Math.min(step, maxStep.get());
        }
        if (forward == 0.0 && strafe == 0.0 && lift == 0.0) {
            vehicle.setDeltaMovement(0.0, noGravity.get() ? 0.0 : vehicle.getDeltaMovement().y, 0.0);
            if (bypass) {
                // Keep sending the position, so the server stays in step with the client.
                vehicle.setOldPosAndRot();
                sync(vehicle);
            }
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
        if (vertical > 1.0) {
            vertical = 1.0;
        } else if (vertical < -1.0) {
            vertical = -1.0;
        }

        Vec3 velocity = new Vec3(direction.x * step, vertical * step, direction.z * step);
        vehicle.setDeltaMovement(velocity);
        vehicle.setPos(vehicle.getX() + velocity.x, vehicle.getY() + velocity.y, vehicle.getZ() + velocity.z);
        sync(vehicle);
    }

    /** Sends the vehicle position to the server. */
    private void sync(Entity vehicle) {
        if (!sendPacket.get() || mc().getConnection() == null) {
            return;
        }
        mc().getConnection().send(ServerboundMoveVehiclePacket.fromEntity(vehicle));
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
