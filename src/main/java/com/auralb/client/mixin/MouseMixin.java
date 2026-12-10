package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While freecam is active the accumulated cursor delta drives the detached camera instead
 * of the player's rotation.
 */
@Mixin(MouseHandler.class)
public abstract class MouseMixin {

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"), cancellable = true)
    private void auralb$freecamLook(CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        if (freecam.isMouseLook()) {
            freecam.addLook(accumulatedDX, accumulatedDY);
        }
        accumulatedDX = 0;
        accumulatedDY = 0;
        ci.cancel();
    }
}
