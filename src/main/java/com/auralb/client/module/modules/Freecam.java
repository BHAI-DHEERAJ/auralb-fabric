package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class Freecam extends Module {

    public static Freecam instance;

    public final NumberSetting travelSpeed = add(new NumberSetting("Travel Speed", 1.5, 0.1, 10.0, 0.1));
    public final NumberSetting turboBoost = add(new NumberSetting("Turbo Boost", 2.0, 1.0, 8.0, 0.5));
    public final BoolSetting smoothMotion = add(new BoolSetting("Smooth Motion", true));
    public final BoolSetting ghostCrouch = add(new BoolSetting("Ghost Crouch", false));
    public final BoolSetting echoInput = add(new BoolSetting("Echo Input", false));
    public final BoolSetting detachedView = add(new BoolSetting("Detached View", true));
    public final BoolSetting revealEntities = add(new BoolSetting("Reveal Entities", true));
    public final BoolSetting scrollSteer = add(new BoolSetting("Scroll Steer", true));
    public final NumberSetting viewRange = add(new NumberSetting("View Range", 16.0, 4.0, 32.0, 1.0));

    private static final double SMOOTH_BASE = 0.001;
    private static final float LOOK_SENSITIVITY = 0.5f;
    private static final float MAX_FRAME_DELTA = 0.1f;
    private static final float MIN_FRAME_DELTA = 0.016f;

    private double px, py, pz;
    private double ppx, ppy, ppz;
    private double vx, vy, vz;
    private float yaw;
    private float pitch;
    private float previousYaw;
    private float previousPitch;
    private float currentSpeed;
    private long lastFrameTime;
    private CameraType savedPerspective;
    private float savedPlayerYaw;
    private float savedPlayerPitch;
    private boolean wasSneaking;
    private boolean heldSneak;
    private boolean heldSprint;
    private int savedViewDistance;
    private ResourceKey<Level> dimension;

    private boolean posNotNull;
    private Vec3 pos;

    public Freecam() {
        super("Freecam", "Fly a detached camera while your body stays frozen.", Category.RENDER);
        setKeybind(InputConstants.KEY_V);
        instance = this;
    }

    public static Freecam active() {
        return instance != null && instance.isEnabled() && instance.posNotNull ? instance : null;
    }

    public static boolean isActive() {
        return active() != null;
    }

    public boolean isDriving() {
        return posNotNull;
    }

    public Vec3 renderPos(float partialTick) {
        if (!posNotNull) return null;
        double x = Mth.lerp(partialTick, ppx, px);
        double y = Mth.lerp(partialTick, ppy, py);
        double z = Mth.lerp(partialTick, ppz, pz);
        return new Vec3(x, y, z);
    }

    public float getInterpolatedYaw(float partialTick) {
        return previousYaw + Mth.wrapDegrees(yaw - previousYaw) * partialTick;
    }

    public float getInterpolatedPitch(float partialTick) {
        return Mth.lerp(partialTick, previousPitch, pitch);
    }

    public void addRotation(double dx, double dy) {
        yaw += (float) (dx * 0.15 * LOOK_SENSITIVITY);
        pitch += (float) (dy * 0.15 * LOOK_SENSITIVITY);
        yaw = Mth.wrapDegrees(yaw);
        pitch = Mth.clamp(pitch, -90f, 90f);
    }

    public void addScroll(double amount) {
        if (!scrollSteer.get() || amount == 0.0) return;
        currentSpeed = Mth.clamp(currentSpeed + (float) Math.signum(amount) * 0.2f,
                (float) travelSpeed.getMin(), (float) travelSpeed.getMax());
    }

    @Override
    public void onEnable() {
        instance = this;
        if (mc().player == null || mc().level == null) {
            setEnabled(false);
            return;
        }
        savedPerspective = mc().options.getCameraType();
        savedPlayerYaw = mc().player.getYRot();
        savedPlayerPitch = mc().player.getXRot();
        wasSneaking = mc().player.isCrouching();
        captureHeldInput();
        yaw = mc().player.getYRot();
        pitch = mc().player.getXRot();
        previousYaw = yaw;
        previousPitch = pitch;
        dimension = mc().level.dimension();
        Vec3 camPos = mc().player.getEyePosition();
        px = camPos.x; py = camPos.y; pz = camPos.z;
        ppx = px; ppy = py; ppz = pz;
        vx = 0; vy = 0; vz = 0;
        currentSpeed = travelSpeed.getFloat();
        lastFrameTime = System.currentTimeMillis();
        pos = camPos;
        posNotNull = true;
    }

    @Override
    public void onDisable() {
        instance = null;
        if (mc().player != null) {
            mc().player.setYRot(savedPlayerYaw);
            mc().player.setXRot(savedPlayerPitch);
            mc().player.setYHeadRot(savedPlayerYaw);
            mc().player.setYBodyRot(savedPlayerYaw);
            mc().player.setShiftKeyDown(wasSneaking);
            mc().player.setSprinting(false);
        }
        if (savedPerspective != null) {
            mc().options.setCameraType(savedPerspective);
        } else {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
        }
        restoreLoadedWorld();
        vx = 0; vy = 0; vz = 0;
        heldSneak = false;
        heldSprint = false;
        pos = null;
        posNotNull = false;
    }

    private void expandLoadedWorld() {
        if (mc().options == null) return;
        savedViewDistance = mc().options.renderDistance().get();
        int target = Mth.clamp((int) Math.round(viewRange.get()), 2, 32);
        if (target > savedViewDistance) {
            mc().options.renderDistance().set(target);
        }
    }

    private void restoreLoadedWorld() {
        if (mc().options == null) return;
        mc().options.renderDistance().set(savedViewDistance);
    }

    private void captureHeldInput() {
        heldSneak = mc().options != null && (mc().options.keyShift.isDown() || (mc().player != null && mc().player.isCrouching()));
        heldSprint = mc().options != null && (mc().options.keySprint.isDown() || (mc().player != null && mc().player.isSprinting()));
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) return;
        if (dimension != null && !dimension.equals(mc().level.dimension())) {
            setEnabled(false);
            return;
        }

        mc().player.setYRot(savedPlayerYaw);
        mc().player.setXRot(savedPlayerPitch);
        mc().player.setYHeadRot(savedPlayerYaw);
        mc().player.setYBodyRot(savedPlayerYaw);
        mc().player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        mc().player.fallDistance = 0.0f;
        if (echoInput.get()) {
            mc().player.setShiftKeyDown(heldSneak);
            mc().player.setSprinting(heldSprint);
        } else if (ghostCrouch.get() || wasSneaking) {
            mc().player.setShiftKeyDown(ghostCrouch.get() || wasSneaking);
        }

        tickCameraView(1.0f);
        pos = new Vec3(px, py, pz);
    }

    public void tickCameraView(float tickProgress) {
        if (mc().player == null || mc().level == null) return;

        previousYaw = yaw;
        previousPitch = pitch;
        long now = System.currentTimeMillis();
        float delta = (float) (now - lastFrameTime) / 1000.0f;
        lastFrameTime = now;
        delta = Math.min(delta, MAX_FRAME_DELTA);
        if (delta < MIN_FRAME_DELTA) delta = MIN_FRAME_DELTA;

        ppx = px; ppy = py; ppz = pz;

        float moveYaw = previousYaw + Mth.wrapDegrees(yaw - previousYaw) * tickProgress;
        double yawRad = Math.toRadians(moveYaw);
        double sinYaw = -Math.sin(yawRad);
        double cosYaw = Math.cos(yawRad);
        double rightX = -cosYaw;
        double rightZ = sinYaw;

        double moveX = 0, moveY = 0, moveZ = 0;
        double step = currentSpeed * 2.0;
        if (mc().options != null && mc().options.keySprint.isDown()) {
            step *= Math.max(1.0, turboBoost.get());
        }
        boolean frontView = mc().options != null && mc().options.getCameraType() == CameraType.THIRD_PERSON_FRONT;

        if (mc().options != null) {
            if (mc().options.keyUp.isDown()) { moveX += sinYaw * step; moveZ += cosYaw * step; }
            if (mc().options.keyDown.isDown()) { moveX -= sinYaw * step; moveZ -= cosYaw * step; }
            if (mc().options.keyRight.isDown()) {
                if (frontView) { moveX -= rightX * step; moveZ -= rightZ * step; }
                else { moveX += rightX * step; moveZ += rightZ * step; }
            }
            if (mc().options.keyLeft.isDown()) {
                if (frontView) { moveX += rightX * step; moveZ += rightZ * step; }
                else { moveX -= rightX * step; moveZ -= rightZ * step; }
            }
            if (mc().options.keyJump.isDown()) moveY += step;
            if (mc().options.keyShift.isDown()) moveY -= step;
        }

        if (smoothMotion.get()) {
            double blend = 1.0 - Math.pow(SMOOTH_BASE, delta);
            vx = Mth.lerp((float) blend, (float) vx, (float) (moveX * 5.0));
            vy = Mth.lerp((float) blend, (float) vy, (float) (moveY * 5.0));
            vz = Mth.lerp((float) blend, (float) vz, (float) (moveZ * 5.0));
        } else {
            vx = moveX * 5.0;
            vy = moveY * 5.0;
            vz = moveZ * 5.0;
        }

        px += vx * delta;
        py += vy * delta;
        pz += vz * delta;
    }
}
