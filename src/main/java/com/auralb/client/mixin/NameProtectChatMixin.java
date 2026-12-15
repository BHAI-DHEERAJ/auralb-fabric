package com.auralb.client.mixin;

import com.auralb.client.module.modules.NameProtect;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Chat lines, at the moment they are added.
 *
 * <p>All three entry points are covered, because a server message, a player message and a client
 * note each take a different path into the list.</p>
 */
@Mixin(ChatComponent.class)
public abstract class NameProtectChatMixin {

    @ModifyVariable(method = "addServerSystemMessage", at = @At("HEAD"), argsOnly = true)
    private Component auralb$nameProtectSystem(Component message) {
        return rewrite(message);
    }

    @ModifyVariable(method = "addClientSystemMessage", at = @At("HEAD"), argsOnly = true)
    private Component auralb$nameProtectClient(Component message) {
        return rewrite(message);
    }

    @ModifyVariable(method = "addPlayerMessage", at = @At("HEAD"), argsOnly = true)
    private Component auralb$nameProtectPlayer(Component message) {
        return rewrite(message);
    }

    private static Component rewrite(Component message) {
        NameProtect module = NameProtect.get();
        if (module == null || !module.isEnabled()) {
            return message;
        }
        return module.rewrite(message);
    }
}
