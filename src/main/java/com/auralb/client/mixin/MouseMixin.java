package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import com.auralb.client.module.modules.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mouse hooks.
 *
 * <p>Freecam does not touch the look: the mouse turns the player as usual, and the camera uses
 * the player rotation. Only the wheel (flight speed) and the clicks (blocked by setting) are
 * intercepted while the camera is detached.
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

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void auralb$zoomSensitivity(double sensitivity, CallbackInfo ci) {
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
        if (Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        freecam.addScroll(yOffset);
        ci.cancel();
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void auralb$freecamClick(long window, MouseButtonInfo button, int action,
                                     CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        if (Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        // Only the press is judged; releases always pass so no key stays stuck.
        if (action != 1) {
            return;
        }
        int code = button.button();
        HitResult hit = Minecraft.getInstance().hitResult;
        boolean onBlock = hit != null && hit.getType() == HitResult.Type.BLOCK;
        boolean onEntity = hit instanceof EntityHitResult;

        if (code == 0 && onBlock && !freecam.allowDigging()) {
            ci.cancel();
        } else if (code == 0 && onEntity && !freecam.allowInteracting()) {
            ci.cancel();
        } else if (code == 1 && onBlock && !freecam.allowPlacing()) {
            ci.cancel();
        } else if (code == 1 && onEntity && !freecam.allowInteracting()) {
            ci.cancel();
        }
    }
}
