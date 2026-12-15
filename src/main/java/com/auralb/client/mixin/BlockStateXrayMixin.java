package com.auralb.client.mixin;

import com.auralb.client.module.modules.XRay;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * XRay hooks.
 *
 * <p>{@code getRenderShape} is the single decision both renderers make before baking a block
 * into a chunk mesh — vanilla's {@code SectionCompiler} and Sodium's
 * {@code ChunkBuilderMeshingTask} both call it — so returning {@code INVISIBLE} here hides a
 * block everywhere without touching either pipeline.
 *
 * <p>{@code isSolidRender} and {@code canOcclude} go false as well, otherwise the hidden block
 * keeps culling the faces of the ore sitting next to it and the ores render half-hollow.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateXrayMixin {

    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void auralb$xrayRenderShape(CallbackInfoReturnable<RenderShape> cir) {
        if ((Object) this instanceof BlockState state && XRay.hides(state)) {
            cir.setReturnValue(RenderShape.INVISIBLE);
        }
    }

    @Inject(method = "isSolidRender", at = @At("HEAD"), cancellable = true)
    private void auralb$xraySolidRender(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof BlockState state && XRay.hides(state)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "canOcclude", at = @At("HEAD"), cancellable = true)
    private void auralb$xrayOcclusion(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof BlockState state && XRay.hides(state)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "skipRendering", at = @At("HEAD"), cancellable = true)
    private void auralb$xraySkipRendering(BlockState other, net.minecraft.core.Direction direction,
                                          CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof BlockState state && XRay.hides(state)) {
            cir.setReturnValue(false);
        }
    }
}
