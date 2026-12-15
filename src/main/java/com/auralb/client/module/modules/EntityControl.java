package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.VehicleDrive;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

/**
 * Ride anything without a saddle.
 *
 * <p>Vanilla only hands you the controls when the animal is saddled and the server says so. This
 * module bypasses the question entirely: while you sit on a supported mount it writes the movement
 * itself and reports the result to the server, so an unsaddled pig or horse steers like a saddled
 * one. Nothing about the mount is spoofed client-side, which is why the server accepts the moves.</p>
 *
 * <p>{@code Lock Yaw} turns the animal to face where you look, so it does not keep its own heading
 * while you strafe. Vehicles keep their own physics: boats are left to {@link BoatFly} because a
 * boat already reports position and two writers would fight over it.</p>
 */
public class EntityControl extends Module {

    private final NumberSetting speed = add(new NumberSetting("Speed", 6.0, 0.0, 30.0, 0.5, "m/s"));
    private final BoolSetting boats = add(new BoolSetting("Boats", false));
    private final BoolSetting horses = add(new BoolSetting("Horses", true));
    private final BoolSetting camels = add(new BoolSetting("Camels", true));
    private final BoolSetting pigs = add(new BoolSetting("Pigs", true));
    private final BoolSetting striders = add(new BoolSetting("Striders", true));
    private final BoolSetting happyGhasts = add(new BoolSetting("Happy Ghasts", true));
    private final BoolSetting lockYaw = add(new BoolSetting("Lock Yaw", true));
    private final BoolSetting cancelJump = add(new BoolSetting("Cancel Mount Jump", true));
    private final BoolSetting sendPacket = add(new BoolSetting("Move Packet", true));

    private Entity lastVehicle;

    public EntityControl() {
        super("EntityControl", "Steers a rideable mount without a saddle.", Category.MOVEMENT);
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

    private boolean isTarget(Entity vehicle) {
        if (vehicle instanceof AbstractBoat) {
            return boats.get();
        }
        if (vehicle instanceof Camel) {
            return camels.get();
        }
        if (vehicle instanceof Pig) {
            return pigs.get();
        }
        if (vehicle instanceof Strider) {
            return striders.get();
        }
        if (vehicle instanceof HappyGhast) {
            return happyGhasts.get();
        }
        return vehicle instanceof AbstractHorse && horses.get();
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
        if (vehicle == null || !isTarget(vehicle)) {
            VehicleDrive.restoreGravity(lastVehicle);
            lastVehicle = null;
            return;
        }
        if (lastVehicle != vehicle) {
            VehicleDrive.restoreGravity(lastVehicle);
            lastVehicle = vehicle;
        }

        // Jump while riding a ground mount: a hop the server accepts, instead of the invisible
        // "mount jump" vanilla sends for an unsaddled animal and then refuses.
        double vertical = Double.NaN;
        if (cancelJump.get() && mc().options.keyJump.isDown() && vehicle.onGround()) {
            vehicle.setDeltaMovement(vehicle.getDeltaMovement().x, 0.42, vehicle.getDeltaMovement().z);
            VehicleDrive.sync(vehicle);
            return;
        }

        VehicleDrive.apply(vehicle, VehicleDrive.moving() ? speed.get() : 0.0, vertical,
                false, lockYaw.get(), sendPacket.get());
    }
}
