package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.MoveOverride;
import com.auralb.client.util.Pathfinder;
import com.auralb.client.util.ToolUtil;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Walks to a goal block using a small A* grid search.
 *
 * <p>Set a goal with {@code .go <x> <y> <z>}; the module switches on and steers the player along the
 * path. With {@code Mine} on the path may tunnel through breakable blocks: the walker stops, faces
 * the block in its way and keeps destroying it with the best hotbar tool until it is gone.</p>
 */
public class Baritone extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 64.0, 8.0, 160.0, 1.0, "m"));
    private final NumberSetting arrival = add(new NumberSetting("Arrival Radius", 1.6, 0.5, 5.0, 0.1, "m"));
    private final BoolSetting jump = add(new BoolSetting("Auto Jump", true));
    private final BoolSetting sprint = add(new BoolSetting("Sprint", true));
    private final NumberSetting repath = add(new NumberSetting("Repath", 4.0, 1.0, 40.0, 1.0, "s"));
    private final BoolSetting mine = add(new BoolSetting("Mine", true));
    private final NumberSetting mineReach = add(new NumberSetting("Mine Reach", 4.4, 2.0, 5.5, 0.1, "m"));
    private final NumberSetting maxHardness = add(new NumberSetting("Max Hardness", 30.0, 0.5, 100.0, 0.5));
    private final BoolSetting autoTool = add(new BoolSetting("Auto Tool", true));
    private final BoolSetting highlight = add(new BoolSetting("Highlight", true));
    private final BoolSetting showPath = add(new BoolSetting("Show Path", true));
    private final ColorSetting pathColor = add(new ColorSetting("Path Color", 0xFF57E0FF));

    private final List<BlockPos> path = new ArrayList<>();
    private int index;
    private int repathTicks;
    private int stuckTicks;
    private Vec3 lastPosition = Vec3.ZERO;
    private BlockPos goal;
    private BlockPos mineTarget;

    public Baritone() {
        super("Baritone", "Walks and mines to a coordinate set with .go x y z.", Category.WORLD);
    }

    public BlockPos getGoal() {
        return goal;
    }

    public void setGoal(BlockPos newGoal) {
        this.goal = newGoal == null ? null : newGoal.immutable();
        path.clear();
        index = 0;
        repathTicks = 0;
        stuckTicks = 0;
        lastPosition = Vec3.ZERO;
        if (newGoal != null && !isEnabled()) {
            setEnabled(true);
        }
    }

    public void stopWalking() {
        goal = null;
        path.clear();
        index = 0;
        stopMining();
        MoveOverride.clear();
        if (isEnabled()) {
            setEnabled(false);
        }
    }

    @Override
    public void onEnable() {
        path.clear();
        index = 0;
        repathTicks = 0;
        stuckTicks = 0;
    }

    @Override
    public void onDisable() {
        path.clear();
        index = 0;
        stopMining();
        MoveOverride.clear();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().gui.screen() != null || mc().player.isDeadOrDying()) {
            MoveOverride.clear();
            return;
        }
        if (goal == null) {
            stopMining();
            MoveOverride.clear();
            return;
        }
        if (goal.closerToCenterThan(mc().player.position(), arrival.get())) {
            MoveOverride.clear();
            stopMining();
            CommandManager.reply("Reached " + goal.toShortString());
            goal = null;
            setEnabled(false);
            return;
        }

        if (path.isEmpty() || index >= path.size() || repathTicks-- <= 0) {
            recalculate();
        }
        if (path.isEmpty() || index >= path.size()) {
            return;
        }

        BlockPos waypoint = path.get(index);
        Vec3 target = Vec3.atBottomCenterOf(waypoint);
        double dx = target.x - mc().player.getX();
        double dz = target.z - mc().player.getZ();
        if (dx * dx + dz * dz < 0.45 && Math.abs(target.y - mc().player.getY()) < 1.4) {
            index++;
            if (index >= path.size()) {
                recalculate();
            }
            return;
        }

        BlockPos blocking = findBlockingCell();
        if (blocking != null) {
            mineCell(blocking);
            return;
        }
        stopMining();

        lookAt(target);
        boolean needsJump = jump.get() && (waypoint.getY() > mc().player.getY() + 0.35
                || mc().player.horizontalCollision);
        MoveOverride.forward(needsJump, sprint.get());

        if (mc().player.position().distanceToSqr(lastPosition) < 0.0025) {
            stuckTicks++;
            if (stuckTicks > 30) {
                path.clear();
                index = 0;
                stuckTicks = 0;
                repathTicks = 0;
                if (jump.get()) {
                    mc().player.jumpFromGround();
                }
            }
        } else {
            stuckTicks = 0;
        }
        lastPosition = mc().player.position();
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (showPath.get() && !path.isEmpty() && mc().player != null) {
            int color = pathColor.getArgb();
            Vec3 from = mc().player.position().add(0, 0.4, 0);
            for (int i = Math.max(0, index); i < path.size(); i++) {
                Vec3 to = Vec3.atBottomCenterOf(path.get(i)).add(0, 0.35, 0);
                frame.line(from, to, color, 2.2f, true);
                from = to;
            }
            if (goal != null) {
                frame.outline(new AABB(goal).inflate(0.04), color, 1.8f, true);
            }
        }
        if (!highlight.get() || mineTarget == null || mc().level == null) {
            return;
        }
        BlockState state = mc().level.getBlockState(mineTarget);
        if (state.isAir()) {
            return;
        }
        frame.box(state.getShape(mc().level, mineTarget).bounds().move(mineTarget),
                0x33FFC14D, 0xCCFFC14D, 1.5f, true);
    }

    /** First feet/head cell on the next few waypoints that is in the way and inside mining reach. */
    private BlockPos findBlockingCell() {
        if (!mine.get()) {
            return null;
        }
        Vec3 eye = mc().player.getEyePosition();
        double reach = mineReach.get();
        int limit = Math.min(path.size() - 1, index + 3);
        for (int i = index; i <= limit; i++) {
            BlockPos waypoint = path.get(i);
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos cell = waypoint.above(dy);
                BlockState state = mc().level.getBlockState(cell);
                if (state.isAir() || !state.getFluidState().isEmpty()) {
                    continue;
                }
                if (!breakable(state, cell)) {
                    continue;
                }
                if (eye.distanceToSqr(Vec3.atCenterOf(cell)) > reach * reach) {
                    continue;
                }
                return cell;
            }
        }
        return null;
    }

    private void mineCell(BlockPos cell) {
        BlockState state = mc().level.getBlockState(cell);
        if (state.isAir()) {
            mineTarget = null;
            return;
        }
        // Mining wins over walking so the player does not slide off the block mid-swing.
        MoveOverride.clear();
        stuckTicks = 0;
        mineTarget = cell;

        Vec3 center = Vec3.atCenterOf(cell);
        lookAt(center);
        if (autoTool.get()) {
            ToolUtil.equipBestTool(mc(), state);
        }
        mc().gameMode.continueDestroyBlock(cell, faceToward(eye(), center));
        mc().player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
    }

    private void stopMining() {
        if (mineTarget != null) {
            mineTarget = null;
            if (mc().gameMode != null) {
                mc().gameMode.stopDestroyBlock();
            }
        }
    }

    private boolean breakable(BlockState state, BlockPos pos) {
        float hardness = state.getDestroySpeed(mc().level, pos);
        return hardness >= 0f && hardness <= maxHardness.get();
    }

    private Vec3 eye() {
        return mc().player.getEyePosition();
    }

    private static Direction faceToward(Vec3 eye, Vec3 center) {
        double dx = center.x - eye.x;
        double dy = center.y - eye.y;
        double dz = center.z - eye.z;
        double ax = Math.abs(dx);
        double ay = Math.abs(dy);
        double az = Math.abs(dz);
        if (ax >= ay && ax >= az) {
            return dx > 0 ? Direction.WEST : Direction.EAST;
        }
        if (az >= ay) {
            return dz > 0 ? Direction.NORTH : Direction.SOUTH;
        }
        return dy > 0 ? Direction.DOWN : Direction.UP;
    }

    private void recalculate() {
        path.clear();
        index = 0;
        if (mc().player == null || mc().level == null || goal == null) {
            return;
        }
        BlockPos start = mc().player.blockPosition();
        List<BlockPos> found = mine.get()
                ? Pathfinder.findDig(mc().level, start, goal, 6000, range.get(), maxHardness.getFloat())
                : Pathfinder.find(mc().level, start, goal, 6000, range.get());
        if (found.isEmpty()) {
            CommandManager.reply("No path to " + goal.toShortString());
            goal = null;
            setEnabled(false);
            return;
        }
        path.addAll(found);
        index = Math.min(1, path.size() - 1);
        repathTicks = Math.max(20, (int) (repath.get() * 20.0));
    }

    private void lookAt(Vec3 target) {
        Vec3 eye = mc().player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horizontal)));
        mc().player.setYRot(yaw);
        mc().player.setXRot(pitch);
        mc().player.setYHeadRot(yaw);
    }
}
