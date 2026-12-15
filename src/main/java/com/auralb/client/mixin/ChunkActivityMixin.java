package com.auralb.client.mixin;

import com.auralb.client.util.ChunkActivity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds server-sent block changes into {@link ChunkActivity}.
 *
 * <p>{@code setServerVerifiedBlockState} is the single point every authoritative block update goes
 * through, including the ones the client had already predicted, so a change recorded here is a
 * change the server actually made.</p>
 */
@Mixin(ClientLevel.class)
public abstract class ChunkActivityMixin {

    @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
    private void auralb$recordActivity(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        ChunkActivity.record(pos);
    }
}
