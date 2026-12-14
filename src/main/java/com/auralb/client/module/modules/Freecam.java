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
 * Detached camera.
 *
 * <p>Same model as the classic legit freecam: the mouse turns the <em>player</em>, so looking
 * around is exactly vanilla — same sensitivity, same smoothing, no custom look math. The camera
 * then sits at a point away from the body, and WASD moves that point relative to the player yaw.
 * The body is pinned on the ground, so the player does not walk while the camera flies. In the
 * air the body keeps normal physics, so a jump still comes back down.
 */
public class Freecam extends Module {

    private static Freecam active;

    private final NumberSetting speed = add(new NumberSetting("Speed", 2.5, 0.0, 10.0, 0.5));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 128.0, 8.0, 512.0, 1.0, "m"));
    private final BoolSetting disableOnDamage = add(new BoolSetting("Disable on damage", true));
    private final BoolSetting freezePlayer = add(new BoolSetting("Freeze Player", true));
    private final BoolSetting scrollSpeed = add(new BoolSetting("Scroll Speed", true));
    private final BoolSetting allowDigging = add(new BoolSetting("Allow digging", false));
    private final BoolSetting allowInteracting = add(new BoolSetting("Allow interacting", false));
    private final BoolSetting allowPlacing = add(new BoolSetting("Allow placing", false));

    private Vec3 pos;
    private Vec3 prevPos;
    private Vec3 anchor;

    public Freecam() {
        super("Freecam", "Leave your body and look around. Camera-only, position packets keep flowing.", Category.RENDER);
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

    public boolean isFreezing() {
        return freezePlayer.get();
    }

    public boolean allowDigging() {
        return allowDigging.get();
    }

    public boolean allowPlacing() {
        return allowPlacing.get();
    }

    public boolean allowInteracting() {
        return allowInteracting.get();
    }

    /** Camera yaw is the player yaw; kept for callers that ask for it. */
    public float getYaw() {
        return mc().player == null ? 0f : mc().player.getYRot();
    }

    public float getPitch() {
        return mc().player == null ? 0f : mc().player.getXRot();
    }

    /**
     * Holds the body where it stands while it is on the ground, and lets normal motion run while
     * it is in the air. Called at the end of {@code LocalPlayer#tick} and at the head of
     * {@code sendPosition}. A jump larger than eight blocks in one tick is a server teleport, so
     * the anchor follows it.
     */
    public void anchorPlayer(LocalPlayer player) {
        if (anchor == null) {
            anchor = player.position();
            return;
        }
        if (player.position().distanceToSqr(anchor) > 64.0) {
            anchor = player.position();
            return;
        }
        if (freezePlayer.get()) {
            // Pin the body completely: no gravity, no jump, no walk, no sneak drift.
            player.setPos(anchor);
            player.setOldPosAndRot();
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.setSprinting(false);
            try {
                player.input.keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
                player.input.moveVector = new net.minecraft.world.phys.Vec2(0.0F, 0.0F);
            } catch (Throwable ignored) {
            }
            try {
                mc().options.keyUp.setDown(false);
                mc().options.keyDown.setDown(false);
                mc().options.keyLeft.setDown(false);
                mc().options.keyRight.setDown(false);
                mc().options.keyJump.setDown(false);
                mc().options.keyShift.setDown(false);
                mc().options.keySprint.setDown(false);
            } catch (Throwable ignored) {
            }
            anchor = player.position();
        }
        player.setSprinting(false);
    }

    public Vec3 getCameraPosition() {
        return pos == null ? Vec3.ZERO : pos;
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

    @Override
    public void onEnable() {
        active = this;
        if (mc().player == null) {
            return;
        }
        anchor = mc().player.position();
        pos = mc().player.getEyePosition();
        prevPos = pos;
    }

    @Override
    public void onDisable() {
        active = null;
        pos = null;
        prevPos = null;
        anchor = null;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (disableOnDamage.get() && mc().player.hurtTime != 0) {
            setEnabled(false);
            return;
        }
        if (pos == null) {
            pos = mc().player.getEyePosition();
            prevPos = pos;
            anchor = mc().player.position();
        }

        prevPos = pos;

        // A screen owns the keys; the camera holds still.
        if (mc().gui.screen() != null) {
            return;
        }

        double step = 0.215 * speed.get();
        float yaw = mc().player.getYRot();

        if (mc().options.keyUp.isDown()) {
            pos = pos.add(horizontal(yaw, step));
        }
        if (mc().options.keyDown.isDown()) {
            pos = pos.subtract(horizontal(yaw, step));
        }
        if (mc().options.keyLeft.isDown()) {
            pos = pos.add(horizontal(yaw - 90f, step));
        }
        if (mc().options.keyRight.isDown()) {
            pos = pos.add(horizontal(yaw + 90f, step));
        }
        if (mc().options.keyJump.isDown()) {
            pos = pos.add(0, 0.93 * step, 0);
        }
        if (mc().options.keyShift.isDown()) {
            pos = pos.subtract(0, 0.93 * step, 0);
        }

        leash();
    }

    private static Vec3 horizontal(float yaw, double step) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad) * step, 0, Math.cos(rad) * step);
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
        }
    }

    /** Wheel ticks while flying. One notch is a tenth of the speed range. */
    public void addScroll(double amount) {
        if (!scrollSpeed.get() || amount == 0.0) {
            return;
        }
        double next = Mth.clamp(speed.get() + Math.signum(amount) * 0.1, 0.5, 10.0);
        if (Math.abs(next - speed.get()) < 1.0E-6) {
            return;
        }
        speed.set(next);
        AuraLB.markDirty();
    }
}
