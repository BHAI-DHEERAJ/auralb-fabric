package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Camera freecam: the view leaves the body and flies, the body stays exactly where it is.
 *
 * <p>The previous build flew the body and wrote the path into the player so the server received it.
 * That is a noclip fly, and any server without {@code allow-flight} answers it with
 * "flying is not enabled on this server" before any anticheat has to be involved. This module never
 * touches the player position, the player packet, or the player physics — nothing leaves the client,
 * so there is nothing to flag and nothing for the server to reject.
 *
 * <h2>Movement</h2>
 *
 * <p>Keys are sampled once per tick into a target point, and the camera is drawn between the
 * previous and current point across the frame's partial tick. That is the same interpolation vanilla
 * uses for the player, which is why the flight reads as smooth rather than stepping at 20 Hz. The
 * look direction is taken straight from the player's rotation, so the mouse stays as smooth as it
 * always is — the body turns, the camera flies.
 *
 * <h2>Camera clip</h2>
 *
 * <p>With clipping on, each tick's step is a raycast against block colliders and the camera stops at
 * the surface instead of entering the wall. The check runs from the current point toward the next
 * one, so a wall the camera is already inside will not trap it: the ray still gets out.
 */
public class Freecam extends Module {

    private static Freecam active;

    private final NumberSetting speed = add(new NumberSetting("Speed", 2.5, 0.5, 10.0, 0.5));
    private final BoolSetting cameraClip = add(new BoolSetting("Camera Clip", true));

    /** Where the camera is now, in eye-height coordinates. */
    private Vec3 pos;

    /** Where the camera was last tick; the render interpolates between the two. */
    private Vec3 prev;

    private Object level;

    public Freecam() {
        super("Freecam", "Flies the view away from the body. Client-side only, with camera clipping.",
                Category.RENDER);
        setKeybind(InputConstants.KEY_V);
    }

    public static Freecam active() {
        return active;
    }

    /** True while a free camera point exists; movement and mining modules check this. */
    public static boolean isActive() {
        return active != null && active.isEnabled() && active.pos != null;
    }

    /** True once the mixins have a point to render. */
    public boolean isDriving() {
        return pos != null;
    }

    /** Interpolated camera point for this frame, so flight is smooth between ticks. */
    public Vec3 renderPos(float partialTick) {
        if (pos == null) {
            return null;
        }
        if (prev == null) {
            return pos;
        }
        return new Vec3(
                Mth.lerp(partialTick, prev.x, pos.x),
                Mth.lerp(partialTick, prev.y, pos.y),
                Mth.lerp(partialTick, prev.z, pos.z));
    }

    @Override
    public void onEnable() {
        active = this;
        if (mc().player == null) {
            pos = null;
            prev = null;
            level = null;
            return;
        }
        pos = mc().player.getEyePosition();
        prev = pos;
        level = mc().level;
    }

    @Override
    public void onDisable() {
        active = null;
        pos = null;
        prev = null;
        level = null;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (mc().player.isDeadOrDying()) {
            setEnabled(false);
            return;
        }

        // Dimension change: the old point belongs to a level that is gone.
        if (level != mc().level) {
            level = mc().level;
            pos = mc().player.getEyePosition();
            prev = pos;
        }
        if (pos == null) {
            pos = mc().player.getEyePosition();
            prev = pos;
        }

        prev = pos;

        if (mc().gui.screen() != null) {
            return;
        }

        double step = 0.215 * speed.get();
        if (step <= 0.0) {
            return;
        }

        float yaw = mc().player.getYRot();
        float pitch = mc().player.getXRot();

        double mx = 0.0;
        double my = 0.0;
        double mz = 0.0;

        Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
        Vec3 left = Vec3.directionFromRotation(0f, yaw - 90f);

        if (mc().options.keyUp.isDown()) {
            mx += forward.x;
            my += forward.y;
            mz += forward.z;
        }
        if (mc().options.keyDown.isDown()) {
            mx -= forward.x;
            my -= forward.y;
            mz -= forward.z;
        }
        if (mc().options.keyLeft.isDown()) {
            mx += left.x;
            mz += left.z;
        }
        if (mc().options.keyRight.isDown()) {
            mx -= left.x;
            mz -= left.z;
        }
        if (mc().options.keyJump.isDown()) {
            my += 1.0;
        }
        if (mc().options.keyShift.isDown()) {
            my -= 1.0;
        }

        double len = Math.sqrt(mx * mx + my * my + mz * mz);
        if (len < 1.0E-9) {
            return;
        }

        Vec3 wanted = pos.add(mx / len * step, my / len * step, mz / len * step);
        pos = cameraClip.get() ? clip(pos, wanted) : wanted;
    }

    /** Stops the step at the first block surface between the two points. */
    private Vec3 clip(Vec3 from, Vec3 to) {
        if (mc().level == null || mc().player == null) {
            return to;
        }
        BlockHitResult hit = mc().level.clip(new ClipContext(from, to,
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc().player));
        if (hit.getType() == HitResult.Type.MISS) {
            return to;
        }
        // Back off along the ray so the near plane never sits inside the face it stopped on.
        Vec3 surface = hit.getLocation();
        Vec3 normal = new Vec3(hit.getDirection().getStepX(), hit.getDirection().getStepY(),
                hit.getDirection().getStepZ());
        return surface.add(normal.scale(0.05));
    }
}
