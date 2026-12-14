package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ToolUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Holds the fastest hotbar tool for the block under the crosshair.
 *
 * <p>The block decides the tool: sand and dirt want a shovel, wood an axe, stone a pickaxe. The
 * module also remembers the slot you had and switches back to it a short time after you stop
 * looking at the block.</p>
 */
public class AutoTool extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 4.5, 1.0, 6.0, 0.1, "m"));
    private final BoolSetting switchBack = add(new BoolSetting("Switch Back", true));
    private final NumberSetting delay = add(new NumberSetting("Delay", 300.0, 0.0, 3000.0, 50.0, "ms"));

    private int previousSlot = -1;
    private long switchTime;

    public AutoTool() {
        super("AutoTool", "Holds the best tool for the block you look at: shovel for sand, axe for wood.",
                Category.WORLD);
    }

    @Override
    public void onDisable() {
        restore();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().player.isDeadOrDying() || Freecam.isActive()) {
            return;
        }

        HitResult hit = mc().hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            maybeRestore();
            return;
        }
        BlockState state = mc().level.getBlockState(blockHit.getBlockPos());
        if (state.isAir() || mc().player.getEyePosition()
                .distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(blockHit.getBlockPos())) > range.get() * range.get()) {
            maybeRestore();
            return;
        }

        int current = mc().player.getInventory().getSelectedSlot();
        if (previousSlot == -1) {
            previousSlot = current;
        }
        switchTime = System.currentTimeMillis();
        ToolUtil.equipBestTool(mc(), state);
        int now = mc().player.getInventory().getSelectedSlot();
        if (now == current && previousSlot == current) {
            previousSlot = -1;
        }
    }

    private void maybeRestore() {
        if (previousSlot == -1) {
            return;
        }
        if (!switchBack.get() || System.currentTimeMillis() - switchTime >= delay.getLong()) {
            restore();
        }
    }

    private void restore() {
        if (previousSlot == -1) {
            return;
        }
        ToolUtil.selectSlot(mc(), previousSlot);
        previousSlot = -1;
    }
}
