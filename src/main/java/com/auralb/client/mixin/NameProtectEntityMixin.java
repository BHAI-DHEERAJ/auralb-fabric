package com.auralb.client.mixin;

import com.auralb.client.module.modules.NameProtect;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nametags and any other place that asks an entity for its display name.
 *
 * <p>Replacing the component here means the renderer never has the real name in the first place, so
 * there is nothing to recover from a screenshot.</p>
 */
@Mixin(Entity.class)
public abstract class NameProtectEntityMixin {

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void auralb$nameProtectDisplayName(CallbackInfoReturnable<Component> cir) {
        NameProtect module = NameProtect.get();
        if (module == null || !module.isEnabled()) {
            return;
        }
        Component original = cir.getReturnValue();
        cir.setReturnValue(module.rewrite(original));
    }
}
