package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * One place for block breaking, so every mining module sends what a real player sends.
 *
 * <p>When the crosshair is on the block, only the attack key is held down and vanilla does the
 * start, continue and swing work. When the crosshair is somewhere else (a walker that picks its own
 * block), the destroy calls are made here instead. Mixing both on one block sends doubled packets,
 * so a block uses one route or the other, never both.</p>
 */
public final class Breaker {

    private static BlockPos target;
    private static boolean viaCrosshair;

    private Breaker() {
    }

    /**
     * Keep breaking {@code pos} this tick. Call it every tick until the block is gone or the module
     * stops, then call {@link #clear()}.
     */
    public static void attack(BlockPos pos, Direction side) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null || mc.options == null || mc.level == null) {
            return;
        }
        BlockPos block = pos.immutable();
        Direction face = side == null ? Direction.UP : side;

        HitResult hit = mc.hitResult;
        boolean crosshairOnBlock = hit instanceof BlockHitResult blockHit
                && hit.getType() == HitResult.Type.BLOCK
                && blockHit.getBlockPos().equals(block);
        if (crosshairOnBlock != viaCrosshair) {
            release(mc);
            viaCrosshair = crosshairOnBlock;
        }

        if (crosshairOnBlock) {
            // Vanilla reads the attack key and runs startAttack/continueAttack for us.
            target = block;
            mc.options.keyAttack.setDown(true);
            return;
        }

        if (mc.options.keyAttack.isDown()) {
            mc.options.keyAttack.setDown(false);
        }
        MultiPlayerGameMode mode = mc.gameMode;
        if (!block.equals(target)) {
            target = block;
            mode.stopDestroyBlock();
            mode.startDestroyBlock(block, face);
        }
        mode.continueDestroyBlock(block, face);
        mc.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
    }

    /** Stop breaking and let go of the attack key. */
    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        release(mc);
        target = null;
        viaCrosshair = false;
    }

    public static boolean isBreaking() {
        return target != null;
    }

    /** True when vanilla is driving the swing, so the module must not swing as well. */
    public static boolean usesCrosshair() {
        return viaCrosshair;
    }

    private static void release(Minecraft mc) {
        if (mc.options != null && mc.options.keyAttack.isDown()) {
            mc.options.keyAttack.setDown(false);
        }
        if (mc.gameMode != null && mc.gameMode.isDestroying()) {
            mc.gameMode.stopDestroyBlock();
        }
    }
}
