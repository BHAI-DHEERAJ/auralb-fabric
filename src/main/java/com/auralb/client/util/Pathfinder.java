package com.auralb.client.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Small grid A* used by the Baritone module.
 *
 * <p>Nodes are walkable standing positions. Moves are the four cardinal directions plus one block
 * up (jump) and up to three blocks down (fall). Water, lava and ladders are not traversed.</p>
 */
public final class Pathfinder {

    private static final int[][] HORIZONTAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private Pathfinder() {
    }

    public static List<BlockPos> find(Level level, BlockPos start, BlockPos goal, int maxNodes, double maxDistance) {
        if (level == null) {
            return List.of();
        }
        BlockPos from = start.immutable();
        BlockPos to = goal.immutable();
        if (from.equals(to)) {
            return List.of(to);
        }
        if (!canStand(level, to)) {
            to = highestWalkableNear(level, to);
            if (to == null) {
                return List.of();
            }
        }
        double maxSqr = maxDistance * maxDistance;

        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        Map<BlockPos, Double> cost = new HashMap<>();
        Set<BlockPos> visited = new HashSet<>();
        PriorityQueue<Node> open = new PriorityQueue<>();

        cost.put(from, 0.0);
        open.add(new Node(from, heuristic(from, to)));

        int expanded = 0;
        while (!open.isEmpty() && expanded < maxNodes) {
            Node current = open.poll();
            BlockPos pos = current.pos;
            if (visited.contains(pos)) {
                continue;
            }
            visited.add(pos);
            expanded++;

            if (pos.equals(to)) {
                return buildPath(cameFrom, pos);
            }
            double base = cost.getOrDefault(pos, Double.MAX_VALUE);

            for (int[] offset : HORIZONTAL) {
                relax(level, pos.offset(offset[0], 0, offset[1]), pos, base + 1.0, to, maxSqr, cost, cameFrom, open, visited);
            }
            relax(level, pos.offset(0, 1, 0), pos, base + 2.0, to, maxSqr, cost, cameFrom, open, visited);
            for (int drop = 1; drop <= 3; drop++) {
                relax(level, pos.offset(0, -drop, 0), pos, base + 1.0 + drop * 0.2, to, maxSqr, cost, cameFrom, open, visited);
            }
        }
        return List.of();
    }

    private static void relax(Level level, BlockPos candidate, BlockPos from, double newCost, BlockPos goal,
                              double maxSqr, Map<BlockPos, Double> cost, Map<BlockPos, BlockPos> cameFrom,
                              PriorityQueue<Node> open, Set<BlockPos> visited) {
        if (visited.contains(candidate) || !canStand(level, candidate)) {
            return;
        }
        if (candidate.distToCenterSqr(goal.getX() + 0.5, goal.getY() + 0.5, goal.getZ() + 0.5) > maxSqr) {
            return;
        }
        Double known = cost.get(candidate);
        if (known != null && known <= newCost) {
            return;
        }
        cost.put(candidate, newCost);
        cameFrom.put(candidate, from);
        open.add(new Node(candidate, newCost + heuristic(candidate, goal)));
    }

    private static double heuristic(BlockPos from, BlockPos to) {
        return Math.abs(from.getX() - to.getX()) + Math.abs(from.getZ() - to.getZ())
                + Math.abs(from.getY() - to.getY()) * 1.5;
    }

    private static List<BlockPos> buildPath(Map<BlockPos, BlockPos> cameFrom, BlockPos end) {
        List<BlockPos> path = new ArrayList<>();
        BlockPos cursor = end;
        path.add(cursor);
        int guard = 0;
        while (cameFrom.containsKey(cursor) && guard++ < 10000) {
            cursor = cameFrom.get(cursor);
            path.add(cursor);
        }
        Collections.reverse(path);
        return path;
    }

    public static boolean canStand(Level level, BlockPos pos) {
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        if (!isFree(feet) || !isFree(head)) {
            return false;
        }
        if (!feet.getFluidState().isEmpty() || !head.getFluidState().isEmpty()) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        return !isFree(below);
    }

    /** Conservative: only air counts as walkable space, so the path never clips through fences. */
    private static boolean isFree(BlockState state) {
        return state.isAir();
    }

    private static BlockPos highestWalkableNear(Level level, BlockPos pos) {
        for (int dy = 0; dy <= 4; dy++) {
            BlockPos up = pos.above(dy);
            if (canStand(level, up)) {
                return up;
            }
        }
        for (int dy = 1; dy <= 6; dy++) {
            BlockPos down = pos.below(dy);
            if (canStand(level, down)) {
                return down;
            }
        }
        return null;
    }

    private record Node(BlockPos pos, double score) implements Comparable<Node> {
        @Override
        public int compareTo(Node other) {
            return Double.compare(score, other.score);
        }
    }
}
