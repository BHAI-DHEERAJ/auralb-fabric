package com.auralb.client.mixin;

import com.auralb.client.module.modules.Fov;
import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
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
 * <p>The freecam position is written right after the camera takes the body position, inside
 * {@code Camera.update}. That is where the game builds the cull frustum from the camera position
 * and the projection matrix. When the position changed only later in {@code extractRenderState},
 * the level was still culled with the frustum around the body, so chunks near the flying camera
 * were dropped and the world looked like it had holes. Moving the camera first makes the frustum,
 * the block position, the fog and the render state all come from the freecam.
 *
 * <p>The rotation is not touched: it stays the player's, so the mouse turns the camera exactly
 * like vanilla turns the player.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 position);

    /**
     * Places the camera before {@code update} builds the cull frustum. {@code alignWithEntity} is
     * the last step that writes the position, so this is the right hook: everything after it
     * (frustum, block position, fog, render state) then comes from the freecam.
     */
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void auralb$freecamBeforeCull(float partialTick, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        setPosition(freecam.getCameraPosition(partialTick));
    }

    /** Same position again when the render state is filled, in case the hook above is skipped. */
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void auralb$freecamPosition(CameraRenderState state, DeltaTracker delta, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        float partialTick = delta == null ? 0f : delta.getGameTimeDeltaPartialTick(false);
        setPosition(freecam.getCameraPosition(partialTick));
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void auralb$fovOverride(float partialTick, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Zoom.apply(Fov.apply(cir.getReturnValueF())));
    }
}
