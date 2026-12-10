package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Detaches the camera from the player. The camera position/rotation is applied by
 * {@code CameraMixin} at the tail of {@code Camera#update}, so vanilla never
 * overwrites it. Mouse deltas are consumed by {@code MouseMixin} while active.
 */
public class Freecam extends Module {

    private static Freecam active;

    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.2, 5.0, 0.1));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 96.0, 8.0, 256.0, 1.0, "m"));
    private final BoolSetting mouseLook = add(new BoolSetting("Mouse Look", true));
    private final BoolSetting vertical = add(new BoolSetting("Vertical", true));
    private final BoolSetting freezePlayer = add(new BoolSetting("Freeze Player", true));

    private Vec3d position;
    private float yaw;
    private float pitch;

    public Freecam() {
        super("Freecam", "Fly the camera away from your body.", Category.RENDER);
        setKeybind(org.lwjgl.glfw.GLFW.GLFW_KEY_V);
    }

    public static Freecam active() {
        return active;
    }

    public Vec3d getCameraPosition() {
        return position == null ? Vec3d.ZERO : position;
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
        position = mc().player.getEyePos();
        yaw = mc().player.getYaw();
        pitch = mc().player.getPitch();
    }

    @Override
    public void onDisable() {
        active = null;
        position = null;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().world == null) {
            return;
        }
        if (position == null) {
            position = mc().player.getEyePos();
            yaw = mc().player.getYaw();
            pitch = mc().player.getPitch();
        }
        if (mc().currentScreen != null) {
            return;
        }

        Vec3d forward = Vec3d.fromPolar(pitch, yaw);
        Vec3d right = Vec3d.fromPolar(0f, yaw + 90f);
        Vec3d delta = Vec3d.ZERO;

        if (mc().options.forwardKey.isPressed()) {
            delta = delta.add(forward);
        }
        if (mc().options.backKey.isPressed()) {
            delta = delta.subtract(forward);
        }
        if (mc().options.leftKey.isPressed()) {
            delta = delta.subtract(right);
        }
        if (mc().options.rightKey.isPressed()) {
            delta = delta.add(right);
        }
        if (vertical.get()) {
            if (mc().options.jumpKey.isPressed()) {
                delta = delta.add(0, 1, 0);
            }
            if (mc().options.sneakKey.isPressed()) {
                delta = delta.add(0, -1, 0);
            }
        }

        double step = speed.get() * 0.32;
        if (mc().options.sprintKey.isPressed()) {
            step *= 2.4;
        }
        if (delta.lengthSquared() > 1.0E-6) {
            position = position.add(delta.normalize().multiply(step));
        }

        Vec3d origin = mc().player.getEyePos();
        double max = maxDistance.get();
        Vec3d offset = position.subtract(origin);
        if (offset.lengthSquared() > max * max) {
            position = origin.add(offset.normalize().multiply(max));
        }
    }

    /** Called from the mouse mixin with the raw cursor delta for this frame. */
    public void addLook(double deltaX, double deltaY) {
        if (!mouseLook.get()) {
            return;
        }
        double sensitivity = mc().options.getMouseSensitivity().getValue() * 0.6 + 0.2;
        yaw += (float) (deltaX * sensitivity * 0.15);
        pitch = MathHelper.clamp(pitch - (float) (deltaY * sensitivity * 0.15), -90f, 90f);
        yaw = MathHelper.wrapDegrees(yaw);
    }
}
