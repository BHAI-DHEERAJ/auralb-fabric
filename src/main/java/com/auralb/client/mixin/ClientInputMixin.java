package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import net.minecraft.client.player.ClientInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zeroes the movement input after vanilla has read the keys, so the player body stays put
 * while the freecam flies.
 */
@Mixin(ClientInput.class)
public abstract class ClientInputMixin {

    @Shadow
    public Input keyPresses;

    @Shadow
    public Vec2 moveVector;

    @Inject(method = "tick", at = @At("TAIL"))
    private void auralb$freezeInput(CallbackInfo ci) {
        Freecam freecam = Freecam.active();
        if (freecam == null || !freecam.isEnabled() || !freecam.isFreezing()) {
            return;
        }
        keyPresses = Input.EMPTY;
        moveVector = Vec2.ZERO;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void auralb$applyMoveOverride(CallbackInfo ci) {
        if (!com.auralb.client.util.MoveOverride.isActive()) {
            return;
        }
        // The freecam freezes the body; a path walker must not fight it.
        Freecam freecam = Freecam.active();
        if (freecam != null && freecam.isEnabled() && freecam.hasCamera() && freecam.isFreezing()) {
            return;
        }
        float forward = com.auralb.client.util.MoveOverride.forward();
        float sideways = com.auralb.client.util.MoveOverride.sideways();
        keyPresses = new Input(forward > 0.1f, forward < -0.1f, sideways < -0.1f, sideways > 0.1f,
                com.auralb.client.util.MoveOverride.jump(),
                com.auralb.client.util.MoveOverride.sneak(),
                com.auralb.client.util.MoveOverride.sprint());
        moveVector = new Vec2(sideways, forward);
    }
}
