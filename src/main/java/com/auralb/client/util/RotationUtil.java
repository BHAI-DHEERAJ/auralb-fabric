package com.auralb.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public final class RotationUtil {

    private RotationUtil() {
    }

    public static float[] anglesTo(Vec3d target) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d eyes = mc.player.getEyePos();
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    public static void rotateTowards(float[] target, float speed) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        float yawDelta = MathHelper.wrapDegrees(target[0] - mc.player.getYaw());
        float pitchDelta = target[1] - mc.player.getPitch();
        float stepYaw = MathHelper.clamp(yawDelta, -speed, speed);
        float stepPitch = MathHelper.clamp(pitchDelta, -speed, speed);
        mc.player.setYaw(mc.player.getYaw() + stepYaw);
        mc.player.setPitch(MathHelper.clamp(mc.player.getPitch() + stepPitch, -90f, 90f));
    }

    public static boolean canSee(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || entity == null) {
            return false;
        }
        Vec3d start = mc.player.getEyePos();
        Vec3d end = entity.getBoundingBox().getCenter();
        RaycastContext context = new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player);
        return mc.world.raycast(context).getType() == net.minecraft.util.hit.HitResult.Type.MISS;
    }

    public static boolean boxVisible(Box box) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            return false;
        }
        Vec3d start = mc.player.getEyePos();
        Vec3d end = box.getCenter();
        RaycastContext context = new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player);
        return mc.world.raycast(context).getType() == net.minecraft.util.hit.HitResult.Type.MISS;
    }

    public static float distanceTo(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || entity == null) {
            return Float.MAX_VALUE;
        }
        return mc.player.distanceTo(entity);
    }
}
