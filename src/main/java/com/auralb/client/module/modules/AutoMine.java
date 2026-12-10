package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.RotationUtil;
import com.auralb.client.util.WorldRenderUtil;
import net.minecraft.block.BlockState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class AutoMine extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 4.5, 1.0, 6.0, 0.1));
    private final NumberSetting delay = add(new NumberSetting("Delay", 0.0, 0.0, 200.0, 5.0, "ms"));
    private final ModeSetting filter = add(new ModeSetting("Filter", "All", "All", "Ores", "Logs"));
    private final BoolSetting autoTool = add(new BoolSetting("Auto Tool", true));
    private final BoolSetting rotate = add(new BoolSetting("Rotate", true));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));
    private final BoolSetting highlight = add(new BoolSetting("Highlight", true));

    private BlockPos target;
    private long nextBreak;

    public AutoMine() {
        super("AutoMine", "Continuously mines the block you are looking at.", Category.WORLD);
    }

    @Override
    public void onDisable() {
        target = null;
        nextBreak = 0;
        if (mc().interactionManager != null) {
            mc().interactionManager.cancelBlockBreaking();
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().world == null || mc().interactionManager == null) {
            return;
        }
        if (mc().currentScreen != null || mc().player.isDead()) {
            return;
        }
        // The crosshair belongs to the freecam, not the body.
        if (com.auralb.client.module.modules.Freecam.isActive()) {
            return;
        }

        HitResult hit = mc().crosshairTarget;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            reset();
            return;
        }

        BlockPos pos = blockHit.getBlockPos();
        BlockState state = mc().world.getBlockState(pos);
        if (state.isAir() || !allowed(state)) {
            reset();
            return;
        }

        Vec3d center = Vec3d.ofCenter(pos);
        if (mc().player.getEyePos().distanceTo(center) > range.get()) {
            reset();
            return;
        }

        if (!pos.equals(target)) {
            target = pos;
            nextBreak = 0;
            mc().interactionManager.cancelBlockBreaking();
        }

        if (rotate.get()) {
            RotationUtil.rotateTowards(RotationUtil.anglesTo(center), 22f);
        }

        long now = System.currentTimeMillis();
        if (now < nextBreak) {
            return;
        }
        nextBreak = now + delay.getLong();

        if (autoTool.get()) {
            equipBestTool(state);
        }

        Direction side = blockHit.getSide();
        mc().interactionManager.updateBlockBreakingProgress(pos, side);
        if (swing.get()) {
            mc().player.swingHand(Hand.MAIN_HAND);
        }
    }

    @Override
    public void onWorldRender(WorldRenderContext context) {
        if (!highlight.get() || target == null || mc().world == null) {
            return;
        }
        BlockState state = mc().world.getBlockState(target);
        if (state.isAir()) {
            return;
        }
        Vec3d camera = context.camera().getPos();
        var matrices = context.matrixStack();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        WorldRenderUtil.box(matrices, state.getOutlineShape(mc().world, target).getBoundingBox().offset(target),
                0xB3A6E3A1, 0x3387FF9F);
        matrices.pop();
    }

    private void reset() {
        if (target != null) {
            target = null;
            if (mc().interactionManager != null) {
                mc().interactionManager.cancelBlockBreaking();
            }
        }
    }

    private boolean allowed(BlockState state) {
        if (filter.is("All")) {
            return true;
        }
        String path = Registries.BLOCK.getId(state.getBlock()).getPath();
        if (filter.is("Ores")) {
            return path.endsWith("_ore") || path.equals("ancient_debris") || path.equals("obsidian");
        }
        return path.endsWith("_log") || path.endsWith("_wood") || path.endsWith("_stem")
                || path.endsWith("_hyphae");
    }

    private void equipBestTool(BlockState state) {
        int current = mc().player.getInventory().selectedSlot;
        int best = current;
        float bestSpeed = speed(current, state);
        for (int slot = 0; slot < 9; slot++) {
            float speed = speed(slot, state);
            if (speed > bestSpeed + 0.001f) {
                bestSpeed = speed;
                best = slot;
            }
        }
        if (best != current) {
            mc().player.getInventory().selectedSlot = best;
            if (mc().getNetworkHandler() != null) {
                mc().getNetworkHandler().sendPacket(
                        new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(best));
            }
        }
    }

    private float speed(int slot, BlockState state) {
        ItemStack stack = mc().player.getInventory().getStack(slot);
        if (stack.isEmpty()) {
            return 1.0f;
        }
        return MathHelper.clamp(stack.getMiningSpeedMultiplier(state), 1.0f, 100f);
    }
}
