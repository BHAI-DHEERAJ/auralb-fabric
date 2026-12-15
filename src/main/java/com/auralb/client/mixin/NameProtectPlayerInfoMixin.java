package com.auralb.client.mixin;

import com.auralb.client.module.modules.NameProtect;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tab list rows: the display name the server set, rewritten before the list draws it. */
@Mixin(PlayerInfo.class)
public abstract class NameProtectPlayerInfoMixin {

    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void auralb$nameProtectTabList(CallbackInfoReturnable<Component> cir) {
        NameProtect module = NameProtect.get();
        if (module == null || !module.isEnabled()) {
            return;
        }
        Component original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        cir.setReturnValue(module.rewrite(original));
    }
}
