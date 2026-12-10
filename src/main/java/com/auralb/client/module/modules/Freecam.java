package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Detaches the camera from the player. The camera position/rotation is applied by
 * {@code CameraMixin} after vanilla has extracted the camera render state, so nothing
 * overwrites it. Mouse deltas are consumed by {@code MouseMixin} while active, and player
 * movement is zeroed by {@code ClientInputMixin}.
 */
public class Freecam extends Module {

    private static Freecam active;

    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.2, 5.0, 0.1));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 96.0, 8.0, 256.0, 1.0, "m"));
    private final BoolSetting mouseLook = add(new BoolSetting("Mouse Look", true));
    private final BoolSetting vertical = add(new BoolSetting("Vertical", true));
    private final BoolSetting freezePlayer = add(new BoolSetting("Freeze Player", true));

    private Vec3 position;
    private float yaw;
    private float pitch;

    public Freecam() {
        super("Freecam", "Fly the camera away from your body.", Category.RENDER);
        setKeybind(InputConstants.KEY_V);
    }

    public static Freecam active() {
        return active;
    }

    public Vec3 getCameraPosition() {
        return position == null ? Vec3.ZERO : position;
    }

    public float getYaw() {
        return yaw;
    }

    public float getPitch() {
        return pitch;
    }

    public boolean isMouseLook() {
        return mouseLook.get();
    }

    public boolean hasCamera() {
        return position != null;
    }

    public static boolean isActive() {
        return active != null && active.isEnabled() && active.hasCamera();
    }

    public boolean isFreezing() {
        return freezePlayer.get();
    }

    @Override
    public void onEnable() {
        active = this;
        if (mc().player == null) {
            return;
        }
        position = mc().player.getEyePosition();
        yaw = mc().player.getYRot();
        pitch = mc().player.getXRot();
    }

    @Override
    public void onDisable() {
        active = null;
        position = null;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (position == null) {
            position = mc().player.getEyePosition();
            yaw = mc().player.getYRot();
            pitch = mc().player.getXRot();
        }
        if (mc().gui.screen() != null) {
            return;
        }

        Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
        Vec3 right = Vec3.directionFromRotation(0f, yaw + 90f);
        Vec3 delta = Vec3.ZERO;

        if (mc().options.keyUp.isDown()) {
            delta = delta.add(forward);
        }
        if (mc().options.keyDown.isDown()) {
            delta = delta.subtract(forward);
        }
        if (mc().options.keyLeft.isDown()) {
            delta = delta.subtract(right);
        }
        if (mc().options.keyRight.isDown()) {
            delta = delta.add(right);
        }
        if (vertical.get()) {
            if (mc().options.keyJump.isDown()) {
                delta = delta.add(0, 1, 0);
            }
            if (mc().options.keyShift.isDown()) {
                delta = delta.add(0, -1, 0);
            }
        }

        double step = speed.get() * 0.32;
        if (mc().options.keySprint.isDown()) {
            step *= 2.4;
        }
        if (delta.lengthSqr() > 1.0E-6) {
            position = position.add(delta.normalize().scale(step));
        }

        Vec3 origin = mc().player.getEyePosition();
        double max = maxDistance.get();
        Vec3 offset = position.subtract(origin);
        if (offset.lengthSqr() > max * max) {
            position = origin.add(offset.normalize().scale(max));
        }
    }

    /** Called from the mouse mixin with the raw cursor delta for this frame. */
    public void addLook(double deltaX, double deltaY) {
        if (!mouseLook.get()) {
            return;
        }
        double sensitivity = mc().options.sensitivity().get() * 0.6 + 0.2;
        yaw += (float) (deltaX * sensitivity * 0.15);
        pitch = Mth.clamp(pitch - (float) (deltaY * sensitivity * 0.15), -90f, 90f);
        yaw = Mth.wrapDegrees(yaw);
    }
}
