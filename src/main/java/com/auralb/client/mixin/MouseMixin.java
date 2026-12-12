package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While freecam is active the accumulated cursor delta drives the detached camera instead of
 * the player's rotation, the wheel changes flight speed, and clicks do not reach the world
 * (the body is somewhere else and would swing at nothing).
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
