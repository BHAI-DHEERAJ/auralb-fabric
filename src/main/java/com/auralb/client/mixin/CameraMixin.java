package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the freecam transform <em>before</em> vanilla extracts the camera render state.
 *
 * <p>Doing it at the tail only moved {@code state.pos}: the orientation quaternion,
 * view-rotation matrix, block position and frustum had already been copied from the player
 * camera, so the world kept rendering from the body and the detached camera could not look
 * around. Applying it here lets vanilla derive all of those from the freecam values.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void auralb$applyFreecam(CameraRenderState state, DeltaTracker delta, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }

        float partialTick = delta == null ? 0f : delta.getGameTimeDeltaPartialTick(false);
        setPosition(freecam.getCameraPosition(partialTick));
        setRotation(freecam.getYaw(), freecam.getPitch());

        // The captured frustum belongs to the player's camera position; using it here culls
        // everything the body cannot see. Dropping it renders every section while detached.
        ((Camera) (Object) this).killFrustum();
    }
}
