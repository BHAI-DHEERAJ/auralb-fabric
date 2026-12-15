package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Moves whatever the player is riding.
 *
 * <p>Shared by the vehicle modules so they all send the same thing: the entity's delta is set, its
 * position is advanced by that delta, and a {@code ServerboundMoveVehiclePacket} carries the result
 * to the server. That packet is the only way the server learns where the vehicle is, so every module
 * that moves one has to send it or the server keeps the old position and snaps the rider back.</p>
 *
 * <p>The horizontal direction is built from the player's yaw plus the held keys, exactly the way
 * vanilla builds it, and normalised so a diagonal is not faster than a straight line. Speeds are
 * blocks per second and divided by twenty at the point of use, because the entity delta is per tick.</p>
 */
public final class VehicleDrive {

    private VehicleDrive() {
    }

    /** The entity the player is riding, or null. */
    public static Entity ridden(Player player) {
        return player == null ? null : player.getVehicle();
    }

    /** True when any of the given keys are down, used to tell "idle" from "moving". */
    public static boolean moving() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) {
            return false;
        }
        return mc.options.keyUp.isDown() || mc.options.keyDown.isDown()
                || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown();
    }

    /**
     * Applies one tick of movement to {@code vehicle}.
     *
     * @param bps        horizontal blocks per second, 0 to leave the horizontal delta alone
     * @param vertical   vertical blocks per second, {@link Double#NaN} to leave it alone
     * @param noGravity  keep the vehicle from falling when nothing is pressed
     * @param lockYaw    copy the player's yaw onto the vehicle so it faces where you steer
     */
    public static void apply(Entity vehicle, double bps, double vertical, boolean noGravity,
                             boolean lockYaw, boolean sendPacket) {
        Minecraft mc = Minecraft.getInstance();
        if (vehicle == null || mc.player == null) {
            return;
        }
        Player player = mc.player;

        Vec3 velocity = vehicle.getDeltaMovement();
        double vx = velocity.x;
        double vy = velocity.y;
        double vz = velocity.z;

        if (bps > 0.0) {
            float yaw = player.getYRot();
            double rad = Math.toRadians(yaw);
            double fx = -Math.sin(rad);
            double fz = Math.cos(rad);
            // Left of the forward vector.
            double lx = -fz;
            double lz = fx;

            double forward = key(mc.options.keyUp.isDown()) - key(mc.options.keyDown.isDown());
            double strafe = key(mc.options.keyLeft.isDown()) - key(mc.options.keyRight.isDown());

            double dx = fx * forward + lx * strafe;
            double dz = fz * forward + lz * strafe;
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 1.0E-4) {
                double step = bps / 20.0;
                vx = dx / len * step;
                vz = dz / len * step;
            } else {
                vx = 0.0;
                vz = 0.0;
            }
        }

        if (!Double.isNaN(vertical)) {
            if (vertical != 0.0) {
                vy = vertical / 20.0;
            } else if (noGravity) {
                vy = 0.0;
            }
        } else if (noGravity) {
            vy = 0.0;
        }

        if (lockYaw) {
            vehicle.setYRot(player.getYRot());
        }
        if (noGravity) {
            vehicle.setNoGravity(true);
        }

        vehicle.setDeltaMovement(vx, vy, vz);
        vehicle.setPos(vehicle.getX() + vx, vehicle.getY() + vy, vehicle.getZ() + vz);
        if (sendPacket) {
            sync(vehicle);
        }
    }

    /** Vertical speed from the jump and sneak keys, in blocks per second. */
    public static double verticalInput(double bps) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) {
            return 0.0;
        }
        double up = key(mc.options.keyJump.isDown());
        double down = key(mc.options.keyShift.isDown());
        return (up - down) * bps;
    }

    /** Sends the current vehicle position to the server. */
    public static void sync(Entity vehicle) {
        Minecraft mc = Minecraft.getInstance();
        if (vehicle == null || mc.getConnection() == null) {
            return;
        }
        mc.getConnection().send(ServerboundMoveVehiclePacket.fromEntity(vehicle));
    }

    /** Puts gravity back when a module releases a vehicle it froze. */
    public static void restoreGravity(Entity vehicle) {
        if (vehicle != null) {
            vehicle.setNoGravity(false);
        }
    }

    private static double key(boolean down) {
        return down ? 1.0 : 0.0;
    }
}
