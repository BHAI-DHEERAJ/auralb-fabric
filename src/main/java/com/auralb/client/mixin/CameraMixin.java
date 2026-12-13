package com.auralb.client.mixin;

import com.auralb.client.module.modules.Fov;
import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Camera hooks for freecam, field of view and zoom.
 *
 * <p>Freecam writes its position at the <em>head</em> of {@code extractRenderState}, so every
 * value derived later (position, block position, quaternion, view matrix) comes from the detached
 * camera. The rotation is not touched; it stays the player's, which is vanilla look. The cull frustum is then rebuilt at the freecam position at the <em>tail</em>:
 * the vanilla frustum is built around the body, and reusing it hid everything the camera flew to.
 * The old code called {@code killFrustum()}, which only clears the captured-frustum cache and did
 * not change the cull frustum at all.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void auralb$freecamPosition(CameraRenderState state, DeltaTracker delta, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        // Only the position is moved. The rotation stays the player's, so the mouse turns the
        // camera exactly like vanilla turns the player.
        float partialTick = delta == null ? 0f : delta.getGameTimeDeltaPartialTick(false);
        setPosition(freecam.getCameraPosition(partialTick));
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void auralb$freecamFrustum(CameraRenderState state, DeltaTracker delta, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        if (state.viewRotationMatrix == null || state.projectionMatrix == null || state.pos == null) {
            return;
        }
        Frustum frustum = new Frustum(state.viewRotationMatrix, state.projectionMatrix);
        frustum.prepare(state.pos.x, state.pos.y, state.pos.z);
        state.cullFrustum = frustum;
        state.isFrustumCaptured = false;
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void auralb$fovOverride(float partialTick, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Zoom.apply(Fov.apply(cir.getReturnValueF())));
    }
}
