package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Breaker;
import com.auralb.client.util.MoveOverride;
import com.auralb.client.util.ToolUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class AutoTunnel extends Module {
    private final BoolSetting sprint = add(new BoolSetting("Sprint", true));
    private final BoolSetting autoTool = add(new BoolSetting("Auto Tool", true));
    private final NumberSetting height = add(new NumberSetting("Height", 2.0, 1.0, 3.0, 1.0));

    public AutoTunnel() {
        super("AutoTunnel", "Walks forward and mines the block in front.", Category.WORLD);
    }

    @Override
    public void onDisable() {
        MoveOverride.clear();
        Breaker.clear();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) return;
        if (mc().player.isDeadOrDying() || Freecam.isActive()) {
            MoveOverride.clear();
            Breaker.clear();
            return;
        }
        Direction heading = Direction.fromYRot(mc().player.getYRot());
        BlockPos feet = mc().player.blockPosition();
        BlockPos front = feet.relative(heading);
        // mine solid blocks in the column
        for (int y = 0; y < height.getInt(); y++) {
            BlockPos pos = front.above(y);
            if (!mc().level.isLoaded(pos)) return;
            BlockState state = mc().level.getBlockState(pos);
            if (state.isAir() || state.getCollisionShape(mc().level, pos).isEmpty()) continue;
            if (state.getDestroySpeed(mc().level, pos) < 0.0f) {
                MoveOverride.clear();
                Breaker.clear();
                return;
            }
            if (autoTool.get()) ToolUtil.equipBestTool(mc(), state);
            Vec3 center = Vec3.atCenterOf(pos);
            mc().player.setYRot(mc().player.getYRot());
            Breaker.attack(pos, heading.getOpposite());
            return;
        }
        // clear ahead, walk forward
        MoveOverride.forward(false, sprint.get());
    }
}
