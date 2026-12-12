package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.MoveOverride;
import com.auralb.client.util.Pathfinder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Walks to a goal block using a small A* grid search.
 *
 * <p>Set a goal with {@code .go <x> <y> <z>}; the module switches on and steers the player along the
 * path. It only walks and jumps, it does not mine, build or swim.</p>
 */
public class Baritone extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 64.0, 8.0, 160.0, 1.0, "m"));
    private final NumberSetting arrival = add(new NumberSetting("Arrival Radius", 1.6, 0.5, 5.0, 0.1, "m"));
    private final BoolSetting jump = add(new BoolSetting("Auto Jump", true));
    private final BoolSetting sprint = add(new BoolSetting("Sprint", true));
    private final NumberSetting repath = add(new NumberSetting("Repath", 4.0, 1.0, 40.0, 1.0, "s"));

    private final List<BlockPos> path = new ArrayList<>();
    private int index;
    private int repathTicks;
    private int stuckTicks;
    private Vec3 lastPosition = Vec3.ZERO;
    private BlockPos goal;

    public Baritone() {
        super("Baritone", "Walks to a coordinate set with .go x y z.", Category.WORLD);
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
        MoveOverride.clear();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (goal == null) {
            MoveOverride.clear();
            return;
        }
        if (goal.closerToCenterThan(mc().player.position(), arrival.get())) {
            MoveOverride.clear();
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

    private void recalculate() {
        path.clear();
        index = 0;
        if (mc().player == null || mc().level == null || goal == null) {
            return;
        }
        BlockPos start = mc().player.blockPosition();
        List<BlockPos> found = Pathfinder.find(mc().level, start, goal, 6000, range.get());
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
