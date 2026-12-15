package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.VehicleDrive;
import net.minecraft.world.entity.Entity;

/**
 * Horizontal speed for anything you ride.
 *
 * <p>It only touches the X and Z delta — height stays whatever the mount's own physics says, so a
 * boat still floats, a horse still falls, and nothing here can lift you into the air. That is the
 * difference between this and {@link BoatFly}: speed without flight, which is what keeps the motion
 * looking like a fast mount rather than a flying one.</p>
 */
public class EntitySpeed extends Module {

    private final NumberSetting horizontalSpeed = add(new NumberSetting("Horizontal Speed", 10.0, 0.0, 50.0, 0.5, "m/s"));
    private final BoolSetting onlyOnGround = add(new BoolSetting("Only On Ground", false));
    private final BoolSetting inWater = add(new BoolSetting("In Water", true));
    private final BoolSetting sendPacket = add(new BoolSetting("Move Packet", true));

    private Entity lastVehicle;

    public EntitySpeed() {
        super("EntitySpeed", "Makes a ridden mount faster horizontally, without changing its height.",
                Category.MOVEMENT);
    }

    @Override
    public void onEnable() {
        lastVehicle = null;
    }

    @Override
    public void onDisable() {
        VehicleDrive.restoreGravity(lastVehicle);
        lastVehicle = null;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().player.isDeadOrDying()) {
            return;
        }
        if (Freecam.isActive()) {
            return;
        }

        Entity vehicle = VehicleDrive.ridden(mc().player);
        if (vehicle == null || !appliesTo(vehicle)) {
            lastVehicle = null;
            return;
        }
        lastVehicle = vehicle;

        // Height is not written: NaN means "leave the vertical delta as the mount left it".
        VehicleDrive.apply(vehicle, VehicleDrive.moving() ? horizontalSpeed.get() : 0.0,
                Double.NaN, false, false, sendPacket.get());
    }

    private boolean appliesTo(Entity vehicle) {
        if (onlyOnGround.get() && !vehicle.onGround() && !vehicle.isInWater()) {
            return false;
        }
        return inWater.get() || !vehicle.isInWater();
    }
}
