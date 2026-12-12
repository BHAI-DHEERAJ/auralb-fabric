package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the body pinned while the freecam is flying.
 *
 * <p>The client owns player position, so a frozen body means the server sees a stationary
 * player: nothing to rubber-band, nothing flagged as "moved wrongly". Two hooks are needed —
 * the end of {@code tick} undoes local physics (gravity, knockback, pistons), and the head of
 * {@code sendPosition} rewrites the outgoing movement packet so the server never learns about
 * the drift that happened mid-tick.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void auralb$anchorAfterTick(CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        freecam.anchorPlayer((LocalPlayer) (Object) this);
    }

    @Inject(method = "sendPosition", at = @At("HEAD"))
    private void auralb$anchorBeforePacket(CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.hasCamera()) {
            return;
        }
        freecam.anchorPlayer((LocalPlayer) (Object) this);
    }
}
