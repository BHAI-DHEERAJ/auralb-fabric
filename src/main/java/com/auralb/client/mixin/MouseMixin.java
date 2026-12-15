package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.Zoom;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zoom sensitivity.
 *
 * <p>Zoom lowers the mouse delta before vanilla applies its sensitivity, which is how real zoom
 * mods keep aim usable when the field of view is narrow. The freecam wheel and click hooks are gone
 * with the camera-only freecam; the new one has one setting and no click filtering.
 */
@Mixin(MouseHandler.class)
public abstract class MouseMixin {

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void auralb$freecamLook(double sensitivity, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam != null) {
            freecam.addRotation(accumulatedDX, accumulatedDY);
            accumulatedDX = 0;
            accumulatedDY = 0;
            ci.cancel();
            return;
        }
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void auralb$zoomSensitivity(double sensitivity, CallbackInfo ci) {
        double scale = Zoom.sensitivityScale();
        if (Math.abs(scale - 1.0) > 1.0E-4) {
            accumulatedDX *= scale;
            accumulatedDY *= scale;
        }
    }
}
