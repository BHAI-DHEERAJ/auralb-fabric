package com.auralb.client.mixin;

import com.auralb.client.module.modules.Fov;
import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.NoCameraClip;
import com.auralb.client.module.modules.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Field of view, zoom, and the freecam transplant.
 *
 * <p>The freecam hook runs around {@code Camera.update} rather than after it. Everything the frame
 * needs — the eye point, the view rotation, the cull frustum, the fog probe — is derived from the
 * camera entity inside that method, so the free camera only has to sit on the entity for the length
 * of the call: the entity is moved onto the free point at the head and put back at the return. The
 * camera therefore ends up genuinely at the free point, with a frustum built for it, while the body
 * itself never moves a block and never sends a packet.</p>
 *
 * <p>Old position and old rotation are written with the new ones so the entity's own interpolation
 * resolves to exactly the free point. The player's rotation is not touched: the view flies, the body
 * turns, which keeps the mouse response identical to normal play.</p>
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    private Entity entity;

    private Vec3 auralb$savedPos;
    private double auralb$savedXo;
    private double auralb$savedYo;
    private double auralb$savedZo;
    private float auralb$savedXRot;
    private float auralb$savedYRot;
    private float auralb$savedXRotO;
    private float auralb$savedYRotO;
    private boolean auralb$transplanted;

    @Inject(method = "update", at = @At("HEAD"))
    private void auralb$freecamApply(DeltaTracker delta, CallbackInfo ci) {
        auralb$transplanted = false;
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.isDriving()
                || entity == null || delta == null) {
            return;
        }
        Vec3 at = freecam.renderPos(delta.getGameTimeDeltaPartialTick(false));
        if (at == null) {
            return;
        }

        auralb$savedPos = entity.position();
        auralb$savedXo = entity.xo;
        auralb$savedYo = entity.yo;
        auralb$savedZo = entity.zo;
        auralb$savedXRot = entity.getXRot();
        auralb$savedYRot = entity.getYRot();
        auralb$savedXRotO = entity.xRotO;
        auralb$savedYRotO = entity.yRotO;

        float partial = delta.getGameTimeDeltaPartialTick(false);
        float fyaw = freecam.getInterpolatedYaw(partial);
        float fpitch = freecam.getInterpolatedPitch(partial);

        entity.setPos(at.x, at.y, at.z);
        entity.setXRot(fpitch);
        entity.setYRot(fyaw);
        entity.xo = at.x;
        entity.yo = at.y;
        entity.zo = at.z;
        entity.xRotO = fpitch;
        entity.yRotO = fyaw;
        auralb$transplanted = true;
    }

    @Inject(method = "update", at = @At("RETURN"))
    private void auralb$freecamRestore(DeltaTracker delta, CallbackInfo ci) {
        if (!auralb$transplanted) {
            return;
        }
        auralb$transplanted = false;
        if (entity == null || auralb$savedPos == null) {
            return;
        }
        entity.setPos(auralb$savedPos.x, auralb$savedPos.y, auralb$savedPos.z);
        entity.xo = auralb$savedXo;
        entity.yo = auralb$savedYo;
        entity.zo = auralb$savedZo;
        entity.setXRot(auralb$savedXRot);
        entity.setYRot(auralb$savedYRot);
        entity.xRotO = auralb$savedXRotO;
        entity.yRotO = auralb$savedYRotO;
    }

    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void auralb$noCameraClip(float desiredDistance, CallbackInfoReturnable<Float> cir) {
        if (NoCameraClip.active()) {
            cir.setReturnValue(desiredDistance);
        }
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void auralb$fovOverride(float partialTick, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Zoom.apply(Fov.apply(cir.getReturnValueF())));
    }
}
