package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.RotationUtil;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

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
        if (mc().gameMode != null) {
            mc().gameMode.stopDestroyBlock();
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().gui.screen() != null || mc().player.isDeadOrDying()) {
            return;
        }
        // The crosshair belongs to the freecam, not the body.
        if (Freecam.isActive()) {
            return;
        }

        HitResult hit = mc().hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            reset();
            return;
        }

        BlockPos pos = blockHit.getBlockPos();
        BlockState state = mc().level.getBlockState(pos);
        if (state.isAir() || !allowed(state)) {
            reset();
            return;
        }

        var center = net.minecraft.world.phys.Vec3.atCenterOf(pos);
        if (mc().player.getEyePosition().distanceTo(center) > range.get()) {
            reset();
            return;
        }

        if (!pos.equals(target)) {
            target = pos;
            nextBreak = 0;
            mc().gameMode.stopDestroyBlock();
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

        Direction side = blockHit.getDirection();
        mc().gameMode.continueDestroyBlock(pos, side);
        if (swing.get()) {
            mc().player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (!highlight.get() || target == null || mc().level == null) {
            return;
        }
        BlockState state = mc().level.getBlockState(target);
        if (state.isAir()) {
            return;
        }
        VoxelShape shape = state.getShape(mc().level, target);
        frame.box(shape.bounds().move(target), 0x3387FF9F, 0xB3A6E3A1, 1.5f, true);
    }

    private void reset() {
        if (target != null) {
            target = null;
            if (mc().gameMode != null) {
                mc().gameMode.stopDestroyBlock();
            }
        }
    }

    private boolean allowed(BlockState state) {
        if (filter.is("All")) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (filter.is("Ores")) {
            return path.endsWith("_ore") || path.equals("ancient_debris") || path.equals("obsidian");
        }
        return path.endsWith("_log") || path.endsWith("_wood") || path.endsWith("_stem")
                || path.endsWith("_hyphae");
    }

    private void equipBestTool(BlockState state) {
        int current = mc().player.getInventory().getSelectedSlot();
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
            mc().player.getInventory().setSelectedSlot(best);
            if (mc().getConnection() != null) {
                mc().getConnection().send(new ServerboundSetCarriedItemPacket(best));
            }
        }
    }

    private float speed(int slot, BlockState state) {
        ItemStack stack = mc().player.getInventory().getItem(slot);
        if (stack.isEmpty()) {
            return 1.0f;
        }
        return Math.min(100f, Math.max(1.0f, stack.getDestroySpeed(state)));
    }
}
