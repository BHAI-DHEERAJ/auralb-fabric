package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.Zoom;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mouse hooks.
 *
 * <p>While freecam is active, the accumulated cursor delta turns the detached camera instead of
 * the body, and the wheel changes flight speed. Vanilla's own turning is cancelled as well, so a
 * smoothed-camera setting cannot rotate the player behind the freecam's back.
 *
 * <p>Zoom lowers the mouse delta before vanilla applies its sensitivity, which is how real zoom
 * mods keep aim usable when the field of view is narrow.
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
        // A screen owns the mouse; let vanilla hand the movement to the screen.
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        if (freecam.isMouseLook()) {
            freecam.addLook(accumulatedDX, accumulatedDY);
        }
        accumulatedDX = 0;
        accumulatedDY = 0;
        ci.cancel();
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void auralb$blockPlayerTurn(double sensitivity, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam != null && freecam.isEnabled() && freecam.hasCamera()) {
            accumulatedDX = 0;
            accumulatedDY = 0;
            ci.cancel();
            return;
        }
        double scale = Zoom.sensitivityScale();
        if (Math.abs(scale - 1.0) > 1.0E-4) {
            accumulatedDX *= scale;
            accumulatedDY *= scale;
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void auralb$freecamScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        freecam.addScroll(yOffset);
        ci.cancel();
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void auralb$freecamClick(long window, MouseButtonInfo button, int action,
                                     CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()
                || !freecam.blocksInteractions()) {
            return;
        }
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        // Keep the drag state sane, but never let the body attack, use, or throw while detached.
        if (action == 1) {
            return;
        }
        ci.cancel();
    }
}
