package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import com.auralb.client.util.MoveOverride;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Overrides the walk input after the keyboard has read it.
 *
 * <p>The hook has to sit on {@link KeyboardInput#tick()}: that class overrides
 * {@code ClientInput.tick()} without calling it, so a hook on the parent never ran and the path
 * walkers sent no movement at all.</p>
 *
 * <p>While the freecam is flying the view, the body must not walk: the keys belong to the camera.
 * Zeroing the input here means the player's own movement code sees a player standing perfectly still,
 * so nothing the freecam does can produce a movement packet.</p>
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Shadow
    public Input keyPresses;

    @Shadow
    protected Vec2 moveVector;

    @Inject(method = "tick", at = @At("TAIL"))
    private void auralb$overrideInput(CallbackInfo ci) {
        if (Freecam.isActive()) {
            keyPresses = new Input(false, false, false, false, false, false, false);
            moveVector = Vec2.ZERO;
            return;
        }

        if (!MoveOverride.isActive()) {
            return;
        }

        float forward = MoveOverride.forward();
        float sideways = MoveOverride.sideways();
        keyPresses = new Input(forward > 0.1f, forward < -0.1f, sideways < -0.1f, sideways > 0.1f,
                MoveOverride.jump(), MoveOverride.sneak(), MoveOverride.sprint());
        moveVector = new Vec2(sideways, forward);
    }
}
