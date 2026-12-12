package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Detaches the camera from the player.
 *
 * <p>The camera render state is rewritten at the <em>head</em> of
 * {@code Camera#extractRenderState}, so the orientation quaternion, view-rotation matrix,
 * block position and frustum are all derived from the detached camera rather than the body.
 * Writing to the state afterwards leaves every derived matrix holding the player's values,
 * which is what made the camera feel glued and unrotatable.
 *
 * <p>Movement runs on the tick (20 Hz) into {@code pos}, while {@link #getCameraPosition(float)}
 * lerps between {@code prevPos} and {@code pos} per frame, so motion is smooth at any framerate.
 */
public class Freecam extends Module {

    private static Freecam active;

    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.2, 8.0, 0.1));
    private final NumberSetting sprintMultiplier = add(new NumberSetting("Sprint x", 2.6, 1.0, 6.0, 0.1));
    private final NumberSetting smoothness = add(new NumberSetting("Smoothness", 0.55, 0.0, 1.0, 0.01));
    private final NumberSetting lookSpeed = add(new NumberSetting("Look Speed", 1.0, 0.2, 3.0, 0.05));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 128.0, 8.0, 512.0, 1.0, "m"));
    private final BoolSetting mouseLook = add(new BoolSetting("Mouse Look", true));
    private final BoolSetting vertical = add(new BoolSetting("Vertical", true));
    private final BoolSetting freezePlayer = add(new BoolSetting("Freeze Player", true));
    private final BoolSetting scrollSpeed = add(new BoolSetting("Scroll Speed", true));
    private final BoolSetting blockInteractions = add(new BoolSetting("Block Interactions", true));

    private Vec3 pos;
    private Vec3 prevPos;
    private Vec3 anchor;
    private Vec3 velocity = Vec3.ZERO;
    private float yaw;
    private float pitch;

    public Freecam() {
        super("Freecam", "Detached spectator camera with smoothed flight.", Category.RENDER);
        setKeybind(InputConstants.KEY_V);
    }

    public static Freecam active() {
        return active;
    }

    public boolean hasCamera() {
        return pos != null;
    }

    public static boolean isActive() {
        return active != null && active.isEnabled() && active.hasCamera();
    }

    public boolean isMouseLook() {
        return mouseLook.get();
    }

    public boolean isFreezing() {
        return freezePlayer.get();
    }

    /** True while the body is pinned and its position packets are rewritten. */
    public boolean isAnchored() {
        return freezePlayer.get() && anchor != null;
    }

    /**
     * Pins the body in place and makes the server agree.
     *
     * <p>Called from {@code LocalPlayerMixin} at the end of {@code LocalPlayer#tick} (so client
     * physics cannot drift the body) and at the head of {@code sendPosition} (so the movement
     * packet carries the anchor instead of wherever physics put the body). Something that moves
     * the player more than eight blocks in one tick is a server teleport, so the anchor follows
     * it rather than fighting it.
     */
    public void anchorPlayer(LocalPlayer player) {
        if (!freezePlayer.get()) {
            armAnchor(player);
            return;
        }
        if (anchor == null) {
            anchor = player.position();
            return;
        }
        if (player.position().distanceToSqr(anchor) > 64.0) {
            anchor = player.position();
            return;
        }
        player.setPos(anchor);
        player.setOldPosAndRot();
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    /** Called while the module is enabled but the body is not frozen. */
    public void armAnchor(LocalPlayer player) {
        anchor = player.position();
    }

    public boolean blocksInteractions() {
        return blockInteractions.get();
    }

    public float getYaw() {
        return yaw;
    }

    public float getPitch() {
        return pitch;
    }

    /** Frame-interpolated camera position, so 20 Hz movement reads as continuous. */
    public Vec3 getCameraPosition(float partialTick) {
        if (pos == null) {
            return Vec3.ZERO;
        }
        if (prevPos == null) {
            return pos;
        }
        double t = Mth.clamp(partialTick, 0f, 1f);
        return new Vec3(
                Mth.lerp(t, prevPos.x, pos.x),
                Mth.lerp(t, prevPos.y, pos.y),
                Mth.lerp(t, prevPos.z, pos.z));
    }

    public Vec3 getCameraPosition() {
        return pos == null ? Vec3.ZERO : pos;
    }

    public double getDistanceToPlayer() {
        if (pos == null || mc().player == null) {
            return 0.0;
        }
        return pos.distanceTo(mc().player.getEyePosition());
    }

    public double getCurrentSpeed() {
        return speed.get();
    }

    @Override
    public void onEnable() {
        active = this;
        velocity = Vec3.ZERO;
        if (mc().player == null) {
            return;
        }
        pos = mc().player.getEyePosition();
        prevPos = pos;
        anchor = mc().player.position();
        yaw = mc().player.getYRot();
        pitch = mc().player.getXRot();
    }

    @Override
    public void onDisable() {
        active = null;
        pos = null;
        prevPos = null;
        anchor = null;
        velocity = Vec3.ZERO;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (pos == null) {
            pos = mc().player.getEyePosition();
            prevPos = pos;
            yaw = mc().player.getYRot();
            pitch = mc().player.getXRot();
        }

        prevPos = pos;

        boolean typing = mc().gui.screen() != null;
        Vec3 desired = Vec3.ZERO;

        if (!typing) {
            Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
            Vec3 right = Vec3.directionFromRotation(0f, yaw + 90f);

            if (mc().options.keyUp.isDown()) {
                desired = desired.add(forward);
            }
            if (mc().options.keyDown.isDown()) {
                desired = desired.subtract(forward);
            }
            if (mc().options.keyLeft.isDown()) {
                desired = desired.subtract(right);
            }
            if (mc().options.keyRight.isDown()) {
                desired = desired.add(right);
            }
            if (vertical.get()) {
                if (mc().options.keyJump.isDown()) {
                    desired = desired.add(0, 1, 0);
                }
                if (mc().options.keyShift.isDown()) {
                    desired = desired.add(0, -1, 0);
                }
            }
        }

        double step = speed.get() * 0.32;
        if (mc().options.keySprint.isDown()) {
            step *= sprintMultiplier.get();
        }

        Vec3 target = desired.lengthSqr() > 1.0E-6
                ? desired.normalize().scale(step)
                : Vec3.ZERO;

        // Exponential approach: smoothness 0 is instant, 1 is a long glide.
        double blend = Mth.clamp(1.0 - smoothness.get() * 0.92, 0.05, 1.0);
        velocity = velocity.add(target.subtract(velocity).scale(blend));
        if (velocity.lengthSqr() < 1.0E-7) {
            velocity = Vec3.ZERO;
        }

        pos = pos.add(velocity);
        leash();
    }

    private void leash() {
        if (mc().player == null || pos == null) {
            return;
        }
        Vec3 origin = mc().player.getEyePosition();
        double max = maxDistance.get();
        Vec3 offset = pos.subtract(origin);
        if (offset.lengthSqr() > max * max) {
            pos = origin.add(offset.normalize().scale(max));
            velocity = Vec3.ZERO;
        }
    }

    /** Raw cursor delta for this frame, forwarded by the mouse mixin. */
    public void addLook(double deltaX, double deltaY) {
        if (!mouseLook.get()) {
            return;
        }
        double sensitivity = (mc().options.sensitivity().get() * 0.6 + 0.2) * lookSpeed.get();
        yaw += (float) (deltaX * sensitivity * 0.15);
        pitch = Mth.clamp(pitch - (float) (deltaY * sensitivity * 0.15), -90f, 90f);
        yaw = Mth.wrapDegrees(yaw);
    }

    /** Wheel ticks while flying. One notch is a tenth of the speed range. */
    public void addScroll(double amount) {
        if (!scrollSpeed.get() || amount == 0.0) {
            return;
        }
        double next = Mth.clamp(speed.get() + Math.signum(amount) * 0.2, 0.2, 8.0);
        if (Math.abs(next - speed.get()) < 1.0E-6) {
            return;
        }
        speed.set(next);
        AuraLB.markDirty();
    }
}
