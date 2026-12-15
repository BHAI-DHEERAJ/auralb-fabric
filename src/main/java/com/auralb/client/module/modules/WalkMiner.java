package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Breaker;
import com.auralb.client.util.MoveOverride;
import com.auralb.client.util.ToolUtil;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * AFK tunnel bore: walks a straight line and mines the column in front of the feet.
 *
 * <p>The tunnel is the cell directly ahead, one to three blocks tall, so the bot never has to look
 * up or down while it works. Lava is the only thing that stops the line, and it does not stop it
 * for long. When a lava source, flow or magma block shows up ahead — or directly under the floor of
 * the tunnel, which would open the bore into a pool — the module runs a three-phase bypass:
 *
 * <pre>
 *   ----______----
 *       out  fwd  back
 * </pre>
 *
 * <ol>
 *   <li><b>Out</b> — cut sideways, perpendicular to the heading, for {@code Detour Length} blocks.</li>
 *   <li><b>Forward</b> — keep cutting along the original heading for {@code Detour Forward} blocks,
 *       which is what actually clears the hazard rather than brushing past it.</li>
 *   <li><b>Back</b> — cut the same distance back the other way, re-entering the original tunnel
 *       line, and resume the heading.</li>
 * </ol>
 *
 * <p>The heading never changes through a detour, so the bore never wanders off line: it jogs around
 * the lava and returns to the same wall. The module only parks itself when both sidestep lanes are
 * hazard or unbreakable, because there is then nowhere safe to jog to.
 *
 * <p>Movement and breaking go through the same helpers the other walkers use: {@link MoveOverride}
 * for input (a held key state is cleared by the keyboard handler every tick) and {@link Breaker} for
 * the swing, so the packets the server sees are the ones a player sends.
 */
public class WalkMiner extends Module {

    private final ModeSetting directionMode = add(new ModeSetting("Direction", "Facing",
            "Facing", "North", "South", "East", "West"));
    private final NumberSetting height = add(new NumberSetting("Tunnel Height", 2.0, 1.0, 3.0, 1.0));
    private final BoolSetting sprint = add(new BoolSetting("Sprint", true));
    private final BoolSetting autoTool = add(new BoolSetting("Auto Tool", true));
    private final NumberSetting aimSpeed = add(new NumberSetting("Aim Speed", 12.0, 2.0, 30.0, 1.0));

    private final BoolSetting avoidLava = add(new BoolSetting("Avoid Lava", true));
    private final NumberSetting lookAhead = add(new NumberSetting("Lava Look Ahead", 2.0, 1.0, 6.0, 1.0, "m"));
    private final NumberSetting detourLength = add(new NumberSetting("Detour Length", 3.0, 1.0, 8.0, 1.0, "m"));
    private final NumberSetting detourForward = add(new NumberSetting("Detour Forward", 4.0, 1.0, 12.0, 1.0, "m"));

    private final BoolSetting showTarget = add(new BoolSetting("Show Target", true));
    private final ColorSetting targetColor = add(new ColorSetting("Target Color", 0xFF4FC3F7));

    /** Bypass phase. NONE is the straight tunnel; the other three are the jog around a hazard. */
    private enum Phase {
        NONE,
        OUT,
        FORWARD,
        BACK
    }

    /** The direction the tunnel is being cut in; a detour never changes it. */
    private Direction heading;

    /** Perpendicular direction of the active jog, null when the bore is running straight. */
    private Direction detour;

    private Phase phase = Phase.NONE;
    private int phaseLeft;
    private int idleTicks;

    public WalkMiner() {
        super("WalkMiner", "AFK tunnel bore: mines the column ahead, jogs around lava, keeps the line.",
                Category.WORLD);
    }

    @Override
    public void onEnable() {
        heading = resolveHeading();
        detour = null;
        phase = Phase.NONE;
        phaseLeft = 0;
        idleTicks = 0;
        Breaker.clear();
    }

    @Override
    public void onDisable() {
        MoveOverride.clear();
        Breaker.clear();
        detour = null;
        phase = Phase.NONE;
        phaseLeft = 0;
        heading = null;
    }

    private Direction resolveHeading() {
        return switch (directionMode.get()) {
            case "North" -> Direction.NORTH;
            case "South" -> Direction.SOUTH;
            case "East" -> Direction.EAST;
            case "West" -> Direction.WEST;
            default -> mc().player == null
                    ? Direction.SOUTH
                    : Direction.fromYRot(mc().player.getYRot());
        };
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().player.isDeadOrDying() || Freecam.isActive()) {
            release();
            return;
        }
        if (heading == null) {
            heading = resolveHeading();
        }

        if (phase != Phase.NONE) {
            tickDetour();
            return;
        }

        BlockPos feet = mc().player.blockPosition();
        if (avoidLava.get() && lavaAhead(feet)) {
            startDetour();
            return;
        }

        BlockPos front = feet.relative(heading);
        int status = columnStatus(front);
        if (status == BLOCKED) {
            startDetour();
            return;
        }
        if (status == MINE) {
            mineColumn(front);
            return;
        }

        walkInto(front);
    }

    // ---------------------------------------------------------------- tunnel

    private static final int CLEAR = 0;
    private static final int MINE = 1;
    private static final int BLOCKED = 2;

    /**
     * What the next cell is: clear, mineable, or blocked.
     *
     * <p>Blocked covers everything the bore must not chew through: lava, fire, magma, unbreakable
     * blocks, and unloaded cells. A cell is only "mineable" when every solid block in it has a real
     * destroy speed, so obsidian slows the bot but never stops it.
     */
    private int columnStatus(BlockPos base) {
        boolean solid = false;
        for (int y = 0; y < height.getInt(); y++) {
            BlockPos pos = base.above(y);
            if (!mc().level.isLoaded(pos)) {
                return BLOCKED;
            }
            BlockState state = mc().level.getBlockState(pos);
            if (hazard(state)) {
                return BLOCKED;
            }
            if (state.getCollisionShape(mc().level, pos).isEmpty()) {
                continue;
            }
            if (state.getDestroySpeed(mc().level, pos) < 0.0f) {
                return BLOCKED;
            }
            solid = true;
        }
        return solid ? MINE : CLEAR;
    }

    /** Mines the lowest solid block of the cell, one per tick, then lets the next tick continue. */
    private void mineColumn(BlockPos base) {
        releaseWalking();
        for (int y = 0; y < height.getInt(); y++) {
            BlockPos pos = base.above(y);
            BlockState state = mc().level.getBlockState(pos);
            if (state.getCollisionShape(mc().level, pos).isEmpty()) {
                continue;
            }
            if (!inReach(pos)) {
                walkInto(base);
                return;
            }
            if (autoTool.get()) {
                ToolUtil.equipBestTool(mc(), state);
            }
            Vec3 center = Vec3.atCenterOf(pos);
            lookAt(center, aimSpeed.getFloat());
            Breaker.attack(pos, ToolUtil.faceToward(mc().player.getEyePosition(), center));
            return;
        }
    }

    private boolean inReach(BlockPos pos) {
        Vec3 eye = mc().player.getEyePosition();
        double distance = eye.distanceTo(Vec3.atCenterOf(pos));
        return distance <= 4.4 && distance > 0.4;
    }

    // ---------------------------------------------------------------- lava

    /** True when lava sits anywhere in the tunnel line ahead, or in the floor under it. */
    private boolean lavaAhead(BlockPos feet) {
        int ahead = lookAhead.getInt();
        for (int i = 1; i <= ahead; i++) {
            BlockPos cell = feet.relative(heading, i);
            if (!mc().level.isLoaded(cell)) {
                continue;
            }
            for (int y = 0; y < height.getInt(); y++) {
                if (hazard(mc().level.getBlockState(cell.above(y)))) {
                    return true;
                }
            }
            // Lava under the floor would open the bore straight into a pool.
            if (hazard(mc().level.getBlockState(cell.below()))) {
                return true;
            }
        }
        return false;
    }

    private boolean hazard(BlockState state) {
        if (state.getBlock() == Blocks.LAVA || state.getBlock() == Blocks.MAGMA_BLOCK
                || state.getBlock() == Blocks.FIRE || state.getBlock() == Blocks.SOUL_FIRE) {
            return true;
        }
        return !state.getFluidState().isEmpty() && state.getFluidState().is(FluidTags.LAVA);
    }

    // ---------------------------------------------------------------- detour
    //
    //   ----______----
    //      out|fwd|back
    //
    // Out cuts sideways clear of the pool, forward carries the bore past it, back returns to the
    // original line. The heading is never changed, so the tunnel wall stays where the player left it.

    /**
     * Starts a jog. The lane on either side is probed first; if both sides lead into lava or bedrock
     * the bore stops rather than digging into the hazard, because there is nowhere safe to jog to.
     */
    private void startDetour() {
        releaseWalking();
        Direction clockwise = heading.getClockWise();
        Direction counter = heading.getCounterClockWise();
        Direction choice = null;
        if (laneOpen(clockwise)) {
            choice = clockwise;
        } else if (laneOpen(counter)) {
            choice = counter;
        }
        if (choice == null) {
            // Both lanes are blocked: park the module instead of eating a lava bath.
            setEnabled(false);
            return;
        }
        detour = choice;
        phase = Phase.OUT;
        phaseLeft = Math.max(1, detourLength.getInt());
        idleTicks = 0;
    }

    /** True when the whole sidestep length is walkable with no hazard in the way. */
    private boolean laneOpen(Direction side) {
        BlockPos feet = mc().player.blockPosition();
        for (int i = 1; i <= Math.max(1, detourLength.getInt()); i++) {
            BlockPos cell = feet.relative(side, i);
            if (columnStatus(cell) == BLOCKED) {
                return false;
            }
            if (hazard(mc().level.getBlockState(cell.below()))) {
                return false;
            }
        }
        return true;
    }

    /** Direction of travel for the current phase; BACK is the only one that reverses. */
    private Direction stepDirection() {
        if (detour == null) {
            return heading;
        }
        return switch (phase) {
            case OUT -> detour;
            case FORWARD -> heading;
            case BACK -> detour.getOpposite();
            case NONE -> heading;
        };
    }

    private void tickDetour() {
        Direction step = stepDirection();
        BlockPos feet = mc().player.blockPosition();
        BlockPos target = feet.relative(step);
        int status = columnStatus(target);

        if (status == BLOCKED) {
            // A hazard appeared mid-jog. Only the out phase has the other side to try; once the bore
            // is committed to the forward or back leg, backing out would cut through what it dodged.
            if (phase == Phase.OUT && detour != null) {
                Direction other = detour.getOpposite();
                if (laneOpen(other)) {
                    detour = other;
                    return;
                }
            }
            setEnabled(false);
            return;
        }

        if (status == MINE) {
            mineColumn(target);
            return;
        }

        walkInto(target);

        // Arrival is a distance test, not a block-position flip: the player crosses into the cell
        // before it reads as their block position, and a hard block must not look like a stall.
        Vec3 centre = Vec3.atCenterOf(target);
        double dx = mc().player.getX() - centre.x;
        double dz = mc().player.getZ() - centre.z;
        if (dx * dx + dz * dz > 0.36) {
            if (++idleTicks > 80) {
                setEnabled(false);
            }
            return;
        }

        idleTicks = 0;
        if (--phaseLeft > 0) {
            return;
        }
        advancePhase();
    }

    private void advancePhase() {
        switch (phase) {
            case OUT -> {
                phase = Phase.FORWARD;
                phaseLeft = Math.max(1, detourForward.getInt());
            }
            case FORWARD -> {
                phase = Phase.BACK;
                phaseLeft = Math.max(1, detourLength.getInt());
            }
            case BACK -> {
                phase = Phase.NONE;
                phaseLeft = 0;
                detour = null;
                releaseWalking();
            }
            case NONE -> phaseLeft = 0;
        }
    }

    // ---------------------------------------------------------------- movement

    private void walkInto(BlockPos cell) {
        if (mc().player == null) {
            return;
        }
        Vec3 target = Vec3.atBottomCenterOf(cell).add(0, 1.2, 0);
        lookAt(target, aimSpeed.getFloat());
        MoveOverride.forward(false, sprint.get());
    }

    private void releaseWalking() {
        MoveOverride.clear();
    }

    private void release() {
        releaseWalking();
        Breaker.clear();
    }

    private void lookAt(Vec3 point, float speed) {
        if (mc().player == null) {
            return;
        }
        Vec3 eye = mc().player.getEyePosition();
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;

        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90f;
        float targetPitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0 / Math.PI));

        float step = Math.max(1f, speed);
        float yaw = mc().player.getYRot()
                + Mth.clamp(Mth.wrapDegrees(targetYaw - mc().player.getYRot()), -step, step);
        float pitch = Mth.clamp(mc().player.getXRot()
                + Mth.clamp(targetPitch - mc().player.getXRot(), -step, step), -90f, 90f);

        mc().player.setYRot(Mth.wrapDegrees(yaw));
        mc().player.setXRot(pitch);
    }

    // ---------------------------------------------------------------- render

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (!showTarget.get() || mc().player == null || mc().level == null) {
            return;
        }
        Direction direction = phase == Phase.NONE ? heading : stepDirection();
        if (direction == null) {
            return;
        }
        BlockPos base = mc().player.blockPosition().relative(direction);
        int color = targetColor.getArgb();

        // Straight ahead is the tunnel; during a jog the whole bypass is drawn so the path reads.
        if (phase == Phase.NONE) {
            drawColumn(frame, base, color);
        } else {
            BlockPos cell = mc().player.blockPosition();
            drawColumn(frame, cell.relative(direction), color);
            BlockPos out = cell.relative(detour, detourLength.getInt());
            for (int i = 1; i <= detourLength.getInt(); i++) {
                drawColumn(frame, cell.relative(detour, i), color);
            }
            BlockPos forwardOrigin = out;
            for (int i = 1; i <= detourForward.getInt(); i++) {
                drawColumn(frame, forwardOrigin.relative(heading, i), color);
            }
        }
    }

    private void drawColumn(WorldRender.Frame frame, BlockPos base, int color) {
        for (int y = 0; y < height.getInt(); y++) {
            AABB box = new AABB(base.getX(), base.getY() + y, base.getZ(),
                    base.getX() + 1.0, base.getY() + y + 1.0, base.getZ() + 1.0).inflate(0.01);
            frame.outline(box, color, 1.6f, true);
        }
    }
}
