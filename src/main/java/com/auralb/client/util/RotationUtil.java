package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class RotationUtil {

    private RotationUtil() {
    }

    public static float[] anglesTo(Vec3 target) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 eyes = mc.player.getEyePosition();
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    public static void rotateTowards(float[] target, float speed) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        float yawDelta = Mth.wrapDegrees(target[0] - mc.player.getYRot());
        float pitchDelta = target[1] - mc.player.getXRot();
        float stepYaw = Mth.clamp(yawDelta, -speed, speed);
        float stepPitch = Mth.clamp(pitchDelta, -speed, speed);
        mc.player.setYRot(mc.player.getYRot() + stepYaw);
        mc.player.setXRot(Mth.clamp(mc.player.getXRot() + stepPitch, -90f, 90f));
    }

    public static boolean canSee(Entity entity) {
        return entity != null && clearPath(entity.getBoundingBox().getCenter());
    }

    public static boolean boxVisible(AABB box) {
        return clearPath(box.getCenter());
    }

    private static boolean clearPath(Vec3 end) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return false;
        }
        Vec3 start = mc.player.getEyePosition();
        ClipContext context = new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player);
        return mc.level.clip(context).getType() == HitResult.Type.MISS;
    }

    public static float distanceTo(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || entity == null) {
            return Float.MAX_VALUE;
        }
        return mc.player.distanceTo(entity);
    }
}
