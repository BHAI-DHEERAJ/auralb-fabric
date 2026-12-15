package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.VehicleDrive;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

/**
 * Boat fly: turns whatever you are riding into a plane.
 *
 * <p>It is restricted to boats on purpose. A boat already has a server-side movement packet of its
 * own, which is the packet this module steers, so the motion is the same shape the server expects
 * from a real boat — the client just chooses where it goes and how high. Horses and pigs cannot
 * report a position at all, so flying one would only desync the rider.</p>
 *
 * <p>Vertical speed comes from jump and sneak; when neither is held gravity is cancelled and the
 * boat holds its height, softened by {@code Fall Speed} so you can drift down without sinking like a
 * stone. {@code Lock Yaw} keeps the boat facing where you look, which also keeps it from spinning
 * while you strafe.</p>
 */
public class BoatFly extends Module {

    private final NumberSetting speed = add(new NumberSetting("Speed", 10.0, 0.0, 50.0, 0.5, "m/s"));
    private final NumberSetting verticalSpeed = add(new NumberSetting("Vertical Speed", 6.0, 0.0, 20.0, 0.5, "m/s"));
    private final NumberSetting fallSpeed = add(new NumberSetting("Fall Speed", 0.0, 0.0, 10.0, 0.1, "m/s"));
    private final BoolSetting lockYaw = add(new BoolSetting("Lock Yaw", true));
    private final BoolSetting sendPacket = add(new BoolSetting("Move Packet", true));

    private Entity lastVehicle;

    public BoatFly() {
        super("BoatFly", "Flies a boat: keys steer it, jump and sneak change height.", Category.MOVEMENT);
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
        if (vehicle == null || !(vehicle instanceof AbstractBoat)) {
            VehicleDrive.restoreGravity(lastVehicle);
            lastVehicle = null;
            return;
        }
        if (lastVehicle != vehicle) {
            VehicleDrive.restoreGravity(lastVehicle);
            lastVehicle = vehicle;
        }

        double vertical = VehicleDrive.verticalInput(verticalSpeed.get());
        if (vertical == 0.0) {
            // Nothing pressed: hold height, but let Fall Speed bleed altitude off if it is set.
            vertical = -fallSpeed.get();
        }

        VehicleDrive.apply(vehicle, speed.get(), vertical, true, lockYaw.get(), sendPacket.get());
    }
}
