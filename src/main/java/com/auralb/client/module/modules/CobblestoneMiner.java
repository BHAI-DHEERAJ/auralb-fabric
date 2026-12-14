package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Set;

/**
 * Stone farm on the LogGrinder loop: walk to stone with the same A* route, break it, collect the
 * cobblestone, and dig straight down when the scan finds nothing.
 */
public class CobblestoneMiner extends LogGrinder {

    private static final Set<net.minecraft.world.level.block.Block> STONE = new HashSet<>();

    static {
        STONE.add(Blocks.STONE);
        STONE.add(Blocks.COBBLESTONE);
        STONE.add(Blocks.DEEPSLATE);
        STONE.add(Blocks.COBBLED_DEEPSLATE);
        STONE.add(Blocks.TUFF);
        STONE.add(Blocks.ANDESITE);
        STONE.add(Blocks.DIORITE);
        STONE.add(Blocks.GRANITE);
        STONE.add(Blocks.CALCITE);
        STONE.add(Blocks.DRIPSTONE_BLOCK);
        STONE.add(Blocks.NETHERRACK);
        STONE.add(Blocks.BASALT);
        STONE.add(Blocks.BLACKSTONE);
    }

    private final BoolSetting digDown = add(new BoolSetting("Dig Down", true));
    private final NumberSetting digDepth = add(new NumberSetting("Max Dig Depth", 32.0, 4.0, 128.0, 1.0, "m"));

    private int startY = Integer.MIN_VALUE;

    public CobblestoneMiner() {
        super("CobblestoneMiner", "Walks to stone, mines it and collects the cobblestone.");
    }

    @Override
    public void onEnable() {
        super.onEnable();
        startY = mc().player == null ? Integer.MIN_VALUE : mc().player.blockPosition().getY();
    }

    @Override
    protected boolean isTargetBlock(BlockPos pos) {
        if (!mc().level.isLoaded(pos)) {
            return false;
        }
        BlockState state = mc().level.getBlockState(pos);
        return STONE.contains(state.getBlock());
    }

    @Override
    protected boolean isTargetBase(BlockPos pos) {
        // Every stone block is fair game; there is no trunk to work down from.
        return true;
    }

    @Override
    protected boolean isWantedStack(ItemStack stack) {
        return stack.is(Items.COBBLESTONE) || stack.is(Items.COBBLED_DEEPSLATE)
                || stack.is(Items.STONE) || stack.is(Items.TUFF);
    }

    @Override
    public void onTick() {
        super.onTick();
        if (!isEnabled() || !digDown.get()) {
            return;
        }
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().player.isDeadOrDying() || Freecam.isActive() || getTarget() != null) {
            return;
        }
        if (startY != Integer.MIN_VALUE && mc().player.blockPosition().getY() <= startY - digDepth.getInt()) {
            return;
        }

        // No stone in scan range: dig the shaft straight down and let the scan try again.
        BlockPos below = mc().player.blockPosition().below();
        if (!mc().level.isLoaded(below) || !canDig(below)) {
            return;
        }
        if (inReach(below)) {
            mineBlock(below);
        }
    }

    /** Solid, dry and breakable: safe to open a shaft through. */
    private boolean canDig(BlockPos pos) {
        BlockState state = mc().level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity()) {
            return false;
        }
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getDestroySpeed(mc().level, pos) < 0f) {
            return false;
        }
        return !state.getCollisionShape(mc().level, pos).isEmpty();
    }
}
