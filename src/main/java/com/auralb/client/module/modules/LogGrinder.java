package com.auralb.client.module.modules;

import com.auralb.client.util.Breaker;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.MoveOverride;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;

/**
 * Baritone-lite wood farm: finds logs, walks to them on a searched route, and chops them
 * left to right until the module is switched off.
 *
 * <p>Pathing is an A* over block positions restricted to ground the player can legally stand
 * on. A node only exists where there is a solid floor, two blocks of headroom, and no lava,
 * fire, cactus, powder snow or (optionally) water in the column. Falls are capped, so the bot
 * never drops into a cave it cannot climb back out of. Diagonals are allowed only when both
 * orthogonals are clear, which keeps it off block corners.
 *
 * <p>Chop order: nearest log first, then the next one, re-searching after every tree.
 */
public class LogGrinder extends Module {

    private static final Set<net.minecraft.world.level.block.Block> HAZARDS = new HashSet<>();

    static {
        HAZARDS.add(Blocks.LAVA);
        HAZARDS.add(Blocks.FIRE);
        HAZARDS.add(Blocks.SOUL_FIRE);
        HAZARDS.add(Blocks.MAGMA_BLOCK);
        HAZARDS.add(Blocks.CACTUS);
        HAZARDS.add(Blocks.SWEET_BERRY_BUSH);
        HAZARDS.add(Blocks.POWDER_SNOW);
        HAZARDS.add(Blocks.CAMPFIRE);
        HAZARDS.add(Blocks.SOUL_CAMPFIRE);
    }

    private final NumberSetting scanRadius = add(new NumberSetting("Scan Radius", 32.0, 8.0, 96.0, 1.0, "m"));
    private final NumberSetting maxFall = add(new NumberSetting("Max Fall", 2.0, 0.0, 4.0, 1.0));
    private final NumberSetting nodeBudget = add(new NumberSetting("Search Budget", 6000.0, 500.0, 20000.0, 500.0));
    private final BoolSetting diagonal = add(new BoolSetting("Diagonal Shortcut", true));
    private final BoolSetting sprint = add(new BoolSetting("Sprint", true));
    private final BoolSetting avoidWater = add(new BoolSetting("Avoid Water", true));
    private final BoolSetting autoEquip = add(new BoolSetting("Auto Equip Axe", true));
    private final BoolSetting stopWhenDone = add(new BoolSetting("Stop When Done", false));
    private final BoolSetting showPath = add(new BoolSetting("Show Path", true));
    private final BoolSetting showTarget = add(new BoolSetting("Show Target", true));
    private final NumberSetting aimSpeed = add(new NumberSetting("Aim Speed", 6.0, 1.0, 20.0, 1.0));
    private final ColorSetting pathColor = add(new ColorSetting("Path Color", 0xFF54E38B));
    private final ColorSetting targetColor = add(new ColorSetting("Target Color", 0xFFFFB454));
    private final BoolSetting pickUp = add(new BoolSetting("Pick Up Drops", true));
    private final BoolSetting onlyWood = add(new BoolSetting("Filter Drops", true));
    private final NumberSetting pickUpRange = add(new NumberSetting("Pickup Range", 14.0, 2.0, 48.0, 1.0, "m"));
    private final NumberSetting scanInterval = add(new NumberSetting("Scan Interval", 10.0, 1.0, 60.0, 1.0, "ticks"));

    private final List<BlockPos> path = new ArrayList<>();
    private BlockPos pathGoal;
    private ItemEntity drop;
    private final Set<UUID> ignoredDrops = new HashSet<>();
    private final Set<BlockPos> ignoredLogs = new HashSet<>();
    private int dropTicks;
    private double lastDropDistance = Double.MAX_VALUE;
    private int pathIndex;
    private BlockPos target;
    private BlockPos obstacle;

    private int repathCooldown;
    private int scanCooldown;
    private int stuckTicks;
    private int noMoveTicks;
    private double lastX = Double.NaN;
    private double lastZ = Double.NaN;
    private double lastDistance = Double.MAX_VALUE;
    private int breakCooldown;
    private boolean destroying;

    public LogGrinder() {
        this("LogGrinder", "Baritone-style tree farm: paths to logs and chops them until stopped.");
    }

    /** Lets a sibling module reuse the pathing and chopping loop with its own block type. */
    protected LogGrinder(String name, String description) {
        super(name, description, Category.WORLD);
    }

    @Override
    public void onEnable() {
        reset();
    }

    @Override
    public void onDisable() {
        reset();
        releaseKeys();
        Breaker.clear();
    }

    private void reset() {
        clearPath();
        drop = null;
        dropTicks = 0;
        lastDropDistance = Double.MAX_VALUE;
        ignoredDrops.clear();
        ignoredLogs.clear();
        target = null;
        obstacle = null;
        repathCooldown = 0;
        scanCooldown = 0;
        stuckTicks = 0;
        lastDistance = Double.MAX_VALUE;
        breakCooldown = 0;
        destroying = false;
    }

    /**
     * Stops the walk. Movement goes through {@link MoveOverride} because the key states are reset by
     * the keyboard handler every tick, so holding {@code keyUp} down here did nothing.
     */
    private void releaseKeys() {
        MoveOverride.clear();
        noMoveTicks = 0;
        lastX = Double.NaN;
        lastZ = Double.NaN;
    }

    private void clearPath() {
        path.clear();
        pathIndex = 0;
        pathGoal = null;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        // Deliberately runs with a GUI open: the bot keeps working while ESC is up.
        if (mc().player.isDeadOrDying() || Freecam.isActive()) {
            releaseKeys();
            return;
        }

        equipAxe();

        // Target lost (broken, unloaded, or turned into something else) -> drop the route.
        if (target != null && !isTargetBlock(target)) {
            target = null;
            clearPath();
            repathCooldown = 0;
        }

        // 1. Whatever trunk is already in reach gets swung at first; drops keep on the ground.
        if (target != null && inReach(target)) {
            releaseKeys();
            clearPath();
            mineBlock(target);
            return;
        }

        // 2. Sweep up the logs already on the floor before walking to the next tree.
        if (pickUp.get() && collectDrops()) {
            return;
        }

        // 3. Pick the next tree.
        if (target == null) {
            if (scanCooldown > 0) {
                scanCooldown--;
                releaseKeys();
                return;
            }
            target = findNearestLog();
            scanCooldown = (int) Math.max(1, scanInterval.get());
            if (target == null) {
                releaseKeys();
                if (stopWhenDone.get()) {
                    setEnabled(false);
                }
                return;
            }
            clearPath();
            repathCooldown = 0;
        }

        if (inReach(target)) {
            releaseKeys();
            clearPath();
            mineBlock(target);
            return;
        }

        // Out of reach: walk the route, or build one.
        if (obstacle != null && !canBreakObstacle(obstacle)) {
            obstacle = null;
        }
        if (obstacle != null && inReach(obstacle)) {
            releaseKeys();
            mineBlock(obstacle);
            return;
        }

        if (repathCooldown > 0) {
            repathCooldown--;
            return;
        }
        if (path.isEmpty()) {
            if (!target.equals(pathGoal)) {
                buildPath(target);
                return;
            }
            // Already on the closest walkable node, but the trunk is still out of reach.
            // Edge straight at it; a tree that never comes closer is dropped.
            stuckTicks++;
            if (stuckTicks > 40) {
                ignoreTarget();
                return;
            }
            lookAt(Vec3.atCenterOf(target), aimSpeed.getFloat());
            steerTo(Vec3.atCenterOf(target), false);
            pushIfStuck(Vec3.atCenterOf(target));
            return;
        }
        if (pathIndex >= path.size() || !target.equals(pathGoal)) {
            clearPath();
            buildPath(target);
            return;
        }

        walk();
    }

    /** Forgets the current trunk so the scan looks somewhere else. */
    private void ignoreTarget() {
        if (target != null) {
            ignoredLogs.add(target.immutable());
            if (ignoredLogs.size() > 512) {
                ignoredLogs.clear();
            }
        }
        target = null;
        clearPath();
        stuckTicks = 0;
        repathCooldown = 10;
        releaseKeys();
    }

    // ---------------------------------------------------------------- pickup

    /**
     * Walks the player onto dropped logs so the server hands them over.
     *
     * <p>Pickup is server-side: the client cannot pull an item into the inventory, it can only
     * put the player's hitbox on top of it. So this paths to the drop's block and stops when the
     * player is standing in it — the next movement tick collects it and the drop disappears,
     * which is what clears the objective here.
     *
     * @return true when the tick was spent on a drop, false when there is nothing worth grabbing
     */
    private boolean collectDrops() {
        if (drop != null && (drop.isRemoved() || !drop.isAlive() || !isWantedDrop(drop))) {
            drop = null;
            dropTicks = 0;
        }
        if (drop == null) {
            drop = findNearestDrop();
            dropTicks = 0;
            stuckTicks = 0;
            lastDropDistance = Double.MAX_VALUE;
        }
        if (drop == null) {
            return false;
        }

        Vec3 dropPos = drop.position();
        Vec3 feet = mc().player.position();
        double horizontal = Math.hypot(dropPos.x - feet.x, dropPos.z - feet.z);
        double vertical = Math.abs(dropPos.y - feet.y);

        // Close enough for the server to hand it over: stand still and wait for it to vanish.
        if (horizontal <= 1.0 && vertical <= 1.8) {
            releaseKeys();
            dropTicks++;
            if (dropTicks > 30) {
                forgetDrop();
            }
            return true;
        }
        dropTicks = 0;

        // No progress towards the drop for three seconds means it is walled off.
        if (horizontal >= lastDropDistance - 0.02) {
            stuckTicks++;
            if (stuckTicks > 60) {
                forgetDrop();
                return false;
            }
        } else {
            stuckTicks = 0;
            lastDropDistance = horizontal;
        }

        // Short and open: walk straight at it. The A* route for a drop next to the player
        // is often a single node, which used to look like "no path" and dropped the item.
        if (horizontal <= 8.0 && openWayTo(drop.blockPosition())) {
            clearPath();
            lookAt(dropPos.add(0, 0.2, 0), aimSpeed.getFloat());
            steerTo(dropPos, true);
            return true;
        }

        BlockPos goal = drop.blockPosition();
        if (path.isEmpty() || pathIndex >= path.size() || !goal.equals(pathGoal)) {
            clearPath();
            buildPath(goal);
            if (!goal.equals(pathGoal)) {
                forgetDrop();
                return false;
            }
            if (path.isEmpty()) {
                lookAt(dropPos, aimSpeed.getFloat());
                steerTo(dropPos, false);
            }
            return true;
        }

        walk();
        return true;
    }

    private void forgetDrop() {
        if (drop != null) {
            ignoredDrops.add(drop.getUUID());
            if (ignoredDrops.size() > 64) {
                ignoredDrops.clear();
            }
        }
        drop = null;
        dropTicks = 0;
        lastDropDistance = Double.MAX_VALUE;
        stuckTicks = 0;
        clearPath();
        repathCooldown = 10;
        releaseKeys();
    }

    /** True when a straight line to {@code goal} stays on walkable ground (no wall, no gap). */
    private boolean openWayTo(BlockPos goal) {
        if (mc().player == null || mc().level == null) {
            return false;
        }
        Vec3 from = mc().player.position();
        Vec3 to = Vec3.atCenterOf(goal);
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        int steps = (int) Math.ceil(Math.sqrt(dx * dx + dz * dz) / 0.4);
        if (steps <= 0) {
            return true;
        }
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            BlockPos pos = BlockPos.containing(from.x + dx * t, from.y, from.z + dz * t);
            if (!canStand(pos) && !canStand(pos.above()) && !canStand(pos.below())) {
                return false;
            }
        }
        return true;
    }

    private ItemEntity findNearestDrop() {
        if (mc().player == null || mc().level == null) {
            return null;
        }
        double range = pickUpRange.get();
        AABB box = mc().player.getBoundingBox().inflate(range);
        List<ItemEntity> candidates = mc().level.getEntitiesOfClass(ItemEntity.class, box, this::isWantedDrop);

        ItemEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ItemEntity candidate : candidates) {
            if (ignoredDrops.contains(candidate.getUUID())) {
                continue;
            }
            double distance = mc().player.distanceToSqr(candidate);
            if (distance > range * range) {
                continue;
            }
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private boolean isWantedDrop(ItemEntity entity) {
        if (entity == null || entity.isRemoved() || !entity.isAlive()) {
            return false;
        }
        ItemStack stack = entity.getItem();
        if (stack.isEmpty()) {
            return false;
        }
        if (!onlyWood.get()) {
            return true;
        }
        return isWantedStack(stack);
    }


    // ---------------------------------------------------------------- inventory

    private void equipAxe() {
        if (!autoEquip.get()) {
            return;
        }
        if (isAxe(mc().player.getInventory().getSelectedItem())) {
            return;
        }
        var inventory = mc().player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            if (isAxe(inventory.getItem(slot))) {
                inventory.setSelectedSlot(slot);
                return;
            }
        }
    }

    private boolean isAxe(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.endsWith("_axe");
    }

    // ---------------------------------------------------------------- scanning

    private BlockPos findNearestLog() {
        if (mc().player == null) {
            return null;
        }
        double radius = scanRadius.get();
        BlockPos origin = mc().player.blockPosition();
        int r = (int) Math.ceil(radius);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;

        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-r, -6, -r), origin.offset(r, 8, r))) {
            if (!mc().level.isLoaded(pos) || !isTargetBlock(pos)) {
                continue;
            }
            BlockPos immutablePos = pos.immutable();
            if (ignoredLogs.contains(immutablePos)) {
                continue;
            }
            double distance = Math.sqrt(immutablePos.distSqr(origin));
            if (distance > radius) {
                continue;
            }
            // Only the bottom of a trunk: a segment with a log under it waits its turn.
            if (!isTargetBase(immutablePos)) {
                continue;
            }
            double score = distance
                    + Math.max(0, immutablePos.getY() - origin.getY()) * 0.2;
            if (score < bestScore) {
                bestScore = score;
                best = immutablePos;
            }
        }
        return best;
    }

    /** The block type this module walks to and breaks. */
    protected boolean isTargetBlock(BlockPos pos) {
        if (!mc().level.isLoaded(pos)) {
            return false;
        }
        BlockState state = mc().level.getBlockState(pos);
        return state.is(BlockTags.LOGS, s -> true);
    }

    /** False when another target block sits below this one, so the trunk is chopped from its base. */
    protected boolean isTargetBase(BlockPos pos) {
        return !isTargetBlock(pos.below());
    }

    /** Drop filter when {@code Filter Drops} is on. */
    protected boolean isWantedStack(ItemStack stack) {
        return stack.is(holder -> holder.is(ItemTags.LOGS));
    }

    private boolean canBreakObstacle(BlockPos pos) {
        if (!mc().level.isLoaded(pos)) {
            return false;
        }
        BlockState state = mc().level.getBlockState(pos);
        return state.is(BlockTags.LEAVES, s -> true);
    }

    // ---------------------------------------------------------------- pathing

    /**
     * A* from the player's feet to a walkable block next to the target trunk.
     * Everything lives on block coordinates; a node is a position the player can stand in.
     */
    private void buildPath(BlockPos goal) {
        if (repathCooldown > 0) {
            return;
        }
        repathCooldown = 6;
        pathGoal = goal;

        BlockPos start = mc().player.blockPosition();
        if (!canStand(start)) {
            start = findNearbyStand(start);
            if (start == null) {
                return;
            }
        }

        List<BlockPos> goals = new ArrayList<>();
        for (BlockPos candidate : neighbours(goal, 2)) {
            if (canStand(candidate) && reaches(candidate, goal)) {
                goals.add(candidate);
            }
        }
        if (goals.isEmpty()) {
            // Wide tree or a log in the air: look one block further out before giving up.
            for (BlockPos candidate : neighbours(goal, 3)) {
                if (canStand(candidate) && reaches(candidate, goal)) {
                    goals.add(candidate);
                }
            }
        }
        if (goals.isEmpty()) {
            return;
        }

        int budget = nodeBudget.getInt();
        Map<BlockPos, Node> known = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(n -> n.f));
        Set<BlockPos> closed = new HashSet<>();

        Node root = new Node(start, 0.0, heuristic(start, goals));
        known.put(start, root);
        open.add(root);

        Node best = null;
        double bestH = Double.MAX_VALUE;
        int expanded = 0;

        while (!open.isEmpty() && expanded < budget) {
            Node current = open.poll();
            if (!closed.add(current.pos)) {
                continue;
            }
            expanded++;

            double h = heuristic(current.pos, goals);
            if (h < bestH) {
                bestH = h;
                best = current;
            }
            if (h < 1.01) {
                best = current;
                break;
            }

            for (BlockPos next : moves(current.pos)) {
                if (!closed.contains(next)) {
                    double cost = moveCost(current.pos, next);
                    double g = current.g + cost;
                    Node existing = known.get(next);
                    if (existing == null || g < existing.g) {
                        Node node = new Node(next, g, g + heuristic(next, goals) * 1.05);
                        node.parent = current;
                        known.put(next, node);
                        open.add(node);
                    }
                }
            }
        }

        if (best == null) {
            return;
        }

        List<BlockPos> reversed = new ArrayList<>();
        for (Node node = best; node != null && node.pos != start; node = node.parent) {
            reversed.add(node.pos);
        }
        Collections.reverse(reversed);

        path.clear();
        path.addAll(reversed);
        pathIndex = 0;
        pathGoal = goal;
        stuckTicks = 0;
        lastDistance = Double.MAX_VALUE;
    }

    /** True when a player standing on {@code node} can reach the block at {@code block}. */
    private boolean reaches(BlockPos node, BlockPos block) {
        double eyeY = node.getY() + 1.62;
        double dx = block.getX() - node.getX();
        double dy = block.getY() + 0.5 - eyeY;
        double dz = block.getZ() - node.getZ();
        return dx * dx + dy * dy + dz * dz <= 4.2 * 4.2;
    }

    private static final class Node {
        final BlockPos pos;
        final double g;
        final double f;
        Node parent;

        Node(BlockPos pos, double g, double f) {
            this.pos = pos;
            this.g = g;
            this.f = f;
        }
    }

    private double heuristic(BlockPos from, List<BlockPos> goals) {
        double best = Double.MAX_VALUE;
        for (BlockPos goal : goals) {
            double dx = from.getX() - goal.getX();
            double dz = from.getZ() - goal.getZ();
            double dy = (from.getY() - goal.getY()) * 1.4;
            best = Math.min(best, Math.sqrt(dx * dx + dz * dz + dy * dy));
        }
        return best;
    }

    private List<BlockPos> moves(BlockPos from) {
        List<BlockPos> out = new ArrayList<>(16);
        int[][] dirs = diagonal.get()
                ? new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}
                : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        for (int[] dir : dirs) {
            int dx = dir[0];
            int dz = dir[1];
            boolean isDiagonal = dx != 0 && dz != 0;

            if (isDiagonal) {
                // No corner cutting: both orthogonal neighbours must be standable.
                if (!canStand(from.offset(dx, 0, 0)) && !canStand(from.offset(dx, 1, 0))) {
                    continue;
                }
                if (!canStand(from.offset(0, 0, dz)) && !canStand(from.offset(0, 1, dz))) {
                    continue;
                }
            }

            BlockPos flat = from.offset(dx, 0, dz);
            if (canStand(flat)) {
                out.add(flat);
                continue;
            }
            BlockPos up = from.offset(dx, 1, dz);
            if (canStand(up) && canPass(from.offset(0, 2, 0)) && canPass(up.above())) {
                out.add(up);
                continue;
            }
            out.addAll(drop(from, dx, dz));
        }
        return out;
    }

    private List<BlockPos> drop(BlockPos from, int dx, int dz) {
        int limit = maxFall.getInt();
        for (int depth = 1; depth <= limit; depth++) {
            BlockPos landing = from.offset(dx, -depth, dz);
            if (!mc().level.isLoaded(landing)) {
                return List.of();
            }
            if (canStand(landing)) {
                return List.of(landing);
            }
            if (!canPass(landing)) {
                return List.of();
            }
        }
        return List.of();
    }

    private double moveCost(BlockPos from, BlockPos to) {
        boolean isDiagonal = from.getX() != to.getX() && from.getZ() != to.getZ();
        double cost = isDiagonal ? 1.414 : 1.0;
        int dy = to.getY() - from.getY();
        if (dy > 0) {
            cost += 0.8 * dy;
        } else if (dy < 0) {
            cost += 0.35 * -dy;
        }
        return cost;
    }

    /** A position the player can occupy: solid floor, headroom, no hazard. */
    private boolean canStand(BlockPos pos) {
        if (!mc().level.isLoaded(pos)) {
            return false;
        }
        BlockState floor = mc().level.getBlockState(pos.below());
        if (isHazard(floor) || floor.getCollisionShape(mc().level, pos.below()).isEmpty()) {
            return false;
        }
        return canPass(pos) && canPass(pos.above());
    }

    private boolean canPass(BlockPos pos) {
        if (!mc().level.isLoaded(pos)) {
            return false;
        }
        BlockState state = mc().level.getBlockState(pos);
        if (isHazard(state)) {
            return false;
        }
        return state.getCollisionShape(mc().level, pos).isEmpty();
    }

    private boolean isHazard(BlockState state) {
        if (HAZARDS.contains(state.getBlock())) {
            return true;
        }
        if (state.getFluidState().isEmpty()) {
            return false;
        }
        if (avoidWater.get()) {
            return true;
        }
        return state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
    }

    private BlockPos findNearbyStand(BlockPos origin) {
        for (int dy = 0; dy >= -3; dy--) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (canStand(candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private List<BlockPos> neighbours(BlockPos center, int radius) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) == 0) {
                        continue;
                    }
                    out.add(center.offset(dx, dy, dz));
                }
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- movement

    private void walk() {
        if (mc().player == null) {
            return;
        }
        BlockPos node = path.get(Math.min(pathIndex, path.size() - 1));
        Vec3 center = Vec3.atBottomCenterOf(node);

        double distance = mc().player.position().distanceTo(center);
        if (distance < 1.15) {
            pathIndex++;
            if (pathIndex >= path.size()) {
                clearPath();
                repathCooldown = 4;
                releaseKeys();
            }
            return;
        }

        // Stuck detection: no progress for a second means the route is stale.
        if (distance >= lastDistance - 0.02) {
            stuckTicks++;
        } else {
            stuckTicks = 0;
            lastDistance = distance;
        }
        if (stuckTicks > 30) {
            stuckTicks = 0;
            lastDistance = Double.MAX_VALUE;
            clearPath();
            repathCooldown = 10;
            releaseKeys();
            return;
        }

        lookAt(center.add(0, 0.6, 0), aimSpeed.getFloat());
        steerTo(center, sprint.get());
        pushIfStuck(center);
    }

    /**
     * Last resort when the input routes produce no motion at all (hook missing, keys swallowed by
     * a screen): push the body toward the node directly. Stops as soon as the player moves.
     */
    private void pushIfStuck(Vec3 point) {
        if (mc().player == null) {
            return;
        }
        double moved = Double.isNaN(lastX) ? 1.0
                : Math.abs(mc().player.getX() - lastX) + Math.abs(mc().player.getZ() - lastZ);
        lastX = mc().player.getX();
        lastZ = mc().player.getZ();
        if (moved > 0.02) {
            noMoveTicks = 0;
            return;
        }
        if (++noMoveTicks < 10) {
            return;
        }

        Vec3 flat = new Vec3(point.x - mc().player.getX(), 0, point.z - mc().player.getZ());
        if (flat.lengthSqr() < 1.0E-4) {
            return;
        }
        Vec3 step = flat.normalize().scale(0.215);
        double y = point.y > mc().player.getY() + 0.5 && mc().player.onGround()
                ? 0.42
                : mc().player.getDeltaMovement().y;
        mc().player.setDeltaMovement(step.x, y, step.z);
    }

    /** Applies walk input through {@link MoveOverride}, which is not reset by the keyboard. */
    private void steerTo(Vec3 point, boolean sprint) {
        if (mc().player == null) {
            return;
        }
        boolean jump = point.y > mc().player.getY() + 0.5
                || (mc().player.horizontalCollision && mc().player.onGround());
        boolean run = sprint && mc().player.position().distanceTo(point) > 2.5;
        MoveOverride.forward(jump, run);
    }

    // ---------------------------------------------------------------- chopping

    protected void mineBlock(BlockPos pos) {
        if (mc().player == null || mc().gameMode == null) {
            return;
        }
        if (breakCooldown > 0) {
            breakCooldown--;
            return;
        }
        if (!inReach(pos)) {
            return;
        }
        releaseKeys();

        Vec3 center = Vec3.atCenterOf(pos);
        lookAt(center, aimSpeed.getFloat() * 2f);

        Direction face = faceFor(pos);
        destroying = true;
        Breaker.attack(pos, face);

        if (isTargetBlock(pos) || canBreakObstacle(pos)) {
            // Still there: keep swinging next tick.
            return;
        }

        destroying = false;
        breakCooldown = 2;
        if (pos.equals(target)) {
            target = null;
            clearPath();
            repathCooldown = 0;
        }
        if (pos.equals(obstacle)) {
            obstacle = null;
        }
    }

    private Direction faceFor(BlockPos pos) {
        Vec3 eye = mc().player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(pos);
        double dx = center.x - eye.x;
        double dy = center.y - eye.y;
        double dz = center.z - eye.z;
        double ax = Math.abs(dx);
        double ay = Math.abs(dy);
        double az = Math.abs(dz);
        if (ay > ax && ay > az) {
            return dy > 0 ? Direction.DOWN : Direction.UP;
        }
        if (ax > az) {
            return dx > 0 ? Direction.WEST : Direction.EAST;
        }
        return dz > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    protected boolean inReach(BlockPos pos) {
        if (mc().player == null) {
            return false;
        }
        Vec3 eye = mc().player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(pos);
        return eye.distanceTo(center) <= 4.4 && eye.distanceTo(center) > 0.4;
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
        float yaw = mc().player.getYRot() + Mth.clamp(Mth.wrapDegrees(targetYaw - mc().player.getYRot()), -step, step);
        float pitch = Mth.clamp(mc().player.getXRot() + Mth.clamp(targetPitch - mc().player.getXRot(), -step, step), -90f, 90f);

        mc().player.setYRot(Mth.wrapDegrees(yaw));
        mc().player.setXRot(pitch);
    }

    // ---------------------------------------------------------------- render

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (!showPath.get() && !showTarget.get()) {
            return;
        }
        int pathArgb = pathColor.getArgb();
        int targetArgb = targetColor.getArgb();

        if (showPath.get()) {
            int first = Math.max(0, pathIndex);
            Vec3 from = mc().player == null
                    ? Vec3.ZERO
                    : mc().player.position().add(0, 0.4, 0);
            if (!path.isEmpty()) {
                for (int i = first; i < path.size(); i++) {
                    Vec3 to = Vec3.atBottomCenterOf(path.get(i)).add(0, 0.35, 0);
                    frame.line(from, to, pathArgb, 2.2f, true);
                    from = to;
                }
                // Footprint of every node still to visit.
                for (int i = first; i < path.size(); i++) {
                    BlockPos node = path.get(i);
                    AABB box = new AABB(
                            node.getX() + 0.18, node.getY() + 0.02, node.getZ() + 0.18,
                            node.getX() + 0.82, node.getY() + 0.16, node.getZ() + 0.82);
                    frame.fill(box, pathArgb, true);
                }
            } else if (target != null) {
                // Straight approach: no route yet, so show the line the bot will walk.
                frame.line(from, Vec3.atCenterOf(target), pathArgb, 2.0f, true);
            }
        }

        if (showTarget.get() && target != null) {
            AABB box = new AABB(target).inflate(0.03);
            frame.outline(box, targetArgb, 2.0f, true);
        }

        // The drop currently being walked to, so the pickup leg is visible on the path.
        if (showTarget.get() && drop != null && !drop.isRemoved()) {
            frame.outline(drop.getBoundingBox().inflate(0.08), 0xFF6BE0FF, 1.8f, true);
        }
    }

    public BlockPos getTarget() {
        return target;
    }

    public List<BlockPos> getPath() {
        return path;
    }
}
