package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zeroes the movement input after vanilla has read the keys, so the player body
 * stays put while the freecam flies.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void auralb$freezeInput(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.isFreezing()) {
            return;
        }
        KeyboardInput input = (KeyboardInput) (Object) this;
        input.movementForward = 0f;
        input.movementSideways = 0f;
        input.playerInput = PlayerInput.DEFAULT;
    }
}
