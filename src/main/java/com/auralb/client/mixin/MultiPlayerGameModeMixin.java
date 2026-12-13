package com.auralb.client.mixin;

import com.auralb.client.module.modules.Critical;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the Critical module hold an attack until the player is falling. */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void auralb$criticalDelay(Player player, Entity target, CallbackInfo ci) {
        if (Critical.interceptAttack(player, target)) {
            ci.cancel();
        }
    }
}
