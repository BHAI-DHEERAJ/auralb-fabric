package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Detached camera.
 *
 * <p>The mouse turns the player, so looking around is vanilla. WASD moves the camera point relative
 * to the player yaw. The body is pinned, so the player does not walk while the camera flies.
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

    public float getYaw() {
        return mc().player == null ? 0f : mc().player.getYRot();
    }

    public float getPitch() {
        return mc().player == null ? 0f : mc().player.getXRot();
    }

    public void anchorPlayer(LocalPlayer player) {
        if (anchor == null) {
            anchor = player.position();
            return;
        }
        if (player.position().distanceToSqr(anchor) > 64.0) {
            anchor = player.position();
            return;
        }
        if (!freezePlayer.get()) {
            return;
        }
        player.setPos(anchor);
        player.setOldPosAndRot();
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.setSprinting(false);
        try {
            player.input.keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
        } catch (Throwable ignored) {
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options != null) {
                mc.options.keyUp.setDown(false);
                mc.options.keyDown.setDown(false);
                mc.options.keyLeft.setDown(false);
                mc.options.keyRight.setDown(false);
                mc.options.keyJump.setDown(false);
                mc.options.keyShift.setDown(false);
                mc.options.keySprint.setDown(false);
            }
        } catch (Throwable ignored) {
        }
        anchor = player.position();
    }

    public Vec3 getCameraPosition() {
        return pos == null ? Vec3.ZERO : pos;
    }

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

        if (mc().gui.screen() != null) {
            return;
        }

        double step = 0.215 * speed.get();
        if (step <= 0.0) {
            return;
        }

        float yaw = mc().player.getYRot();
        double mx = 0.0;
        double my = 0.0;
        double mz = 0.0;

        if (mc().options.keyUp.isDown()) {
            Vec3 h = horizontal(yaw, 1.0);
            mx += h.x;
            mz += h.z;
        }
        if (mc().options.keyDown.isDown()) {
            Vec3 h = horizontal(yaw, 1.0);
            mx -= h.x;
            mz -= h.z;
        }
        if (mc().options.keyLeft.isDown()) {
            Vec3 h = horizontal(yaw - 90f, 1.0);
            mx += h.x;
            mz += h.z;
        }
        if (mc().options.keyRight.isDown()) {
            Vec3 h = horizontal(yaw + 90f, 1.0);
            mx += h.x;
            mz += h.z;
        }
        if (mc().options.keyJump.isDown()) {
            my += 1.0;
        }
        if (mc().options.keyShift.isDown()) {
            my -= 1.0;
        }

        double len = Math.sqrt(mx * mx + my * my + mz * mz);
        if (len > 1.0E-9) {
            double inv = 1.0 / len;
            mx *= inv;
            my *= inv;
            mz *= inv;
            pos = pos.add(mx * step, my * step * 0.93, mz * step);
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

    public void addScroll(double amount) {
        if (!scrollSpeed.get() || amount == 0.0) {
            return;
        }
        double next = Mth.clamp(speed.get() + Math.signum(amount) * 0.1, 0.0, 10.0);
        if (Math.abs(next - speed.get()) < 1.0E-6) {
            return;
        }
        speed.set(next);
        AuraLB.markDirty();
    }
}