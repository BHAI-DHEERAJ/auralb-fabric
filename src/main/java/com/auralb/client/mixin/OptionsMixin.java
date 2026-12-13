package com.auralb.client.mixin;

import com.auralb.client.module.modules.Freecam;
import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports third person while the freecam flies.
 *
 * <p>The game only draws your own body when the camera is not first person, so this is what makes
 * the freecam show the player standing where you left it. The stored camera setting is not
 * changed, and the real value comes back as soon as the freecam turns off.
 */
@Mixin(Options.class)
public abstract class OptionsMixin {

    @Inject(method = "getCameraType", at = @At("RETURN"), cancellable = true)
    private void auralb$freecamThirdPerson(CallbackInfoReturnable<CameraType> cir) {
        if (Freecam.isActive() && cir.getReturnValue() == CameraType.FIRST_PERSON) {
            cir.setReturnValue(CameraType.THIRD_PERSON_BACK);
        }
    }
}
