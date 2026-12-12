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
 *
 * <p>{@link #find} only walks through air. {@link #findDig} additionally treats breakable blocks in
 * the feet and head cells as passable and charges them their mining time, so the resulting path is
 * a tunnel the player has to dig; unbreakable or too-hard blocks stay walls.</p>
 */
public final class Pathfinder {

    private static final int[][] HORIZONTAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private Pathfinder() {
    }

    public static List<BlockPos> find(Level level, BlockPos start, BlockPos goal, int maxNodes, double maxDistance) {
        return search(level, start, goal, maxNodes, maxDistance, false, 0f);
    }

    /** Same search, but allowed to dig through blocks whose hardness is at most {@code maxHardness}. */
    public static List<BlockPos> findDig(Level level, BlockPos start, BlockPos goal, int maxNodes,
                                         double maxDistance, float maxHardness) {
        return search(level, start, goal, maxNodes, maxDistance, true, maxHardness);
    }

    private static List<BlockPos> search(Level level, BlockPos start, BlockPos goal, int maxNodes,
                                         double maxDistance, boolean dig, float maxHardness) {
        if (level == null) {
            return List.of();
        }
        BlockPos from = start.immutable();
        BlockPos to = goal.immutable();
        if (from.equals(to)) {
            return List.of(to);
        }
        if (enterCost(level, to, dig, maxHardness) < 0) {
            to = highestWalkableNear(level, to, dig, maxHardness);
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
                relax(level, pos.offset(offset[0], 0, offset[1]), pos, base, 1.0, to, maxSqr,
                        dig, maxHardness, cost, cameFrom, open, visited);
            }
            relax(level, pos.offset(0, 1, 0), pos, base, 2.0, to, maxSqr,
                    dig, maxHardness, cost, cameFrom, open, visited);
            for (int drop = 1; drop <= 3; drop++) {
                relax(level, pos.offset(0, -drop, 0), pos, base, 1.0 + drop * 0.2, to, maxSqr,
                        dig, maxHardness, cost, cameFrom, open, visited);
            }
        }
        return List.of();
    }

    private static void relax(Level level, BlockPos candidate, BlockPos from, double base, double moveCost,
                              BlockPos goal, double maxSqr, boolean dig, float maxHardness,
                              Map<BlockPos, Double> cost, Map<BlockPos, BlockPos> cameFrom,
                              PriorityQueue<Node> open, Set<BlockPos> visited) {
        if (visited.contains(candidate)) {
            return;
        }
        double mining = enterCost(level, candidate, dig, maxHardness);
        if (mining < 0) {
            return;
        }
        if (candidate.distToCenterSqr(goal.getX() + 0.5, goal.getY() + 0.5, goal.getZ() + 0.5) > maxSqr) {
            return;
        }
        double newCost = base + moveCost + mining;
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
        return enterCost(level, pos, false, 0f) >= 0;
    }

    /**
     * Cost of occupying {@code pos}, or -1 when the cell cannot be used. Air is free; with digging
     * enabled a breakable feet/head block costs its mining time; water, lava and unbreakable blocks
     * are always refused. The block below must be solid, since the player stands on it.
     */
    private static double enterCost(Level level, BlockPos pos, boolean dig, float maxHardness) {
        double cost = 0.0;
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos cell = pos.above(dy);
            BlockState state = level.getBlockState(cell);
            if (state.isAir()) {
                continue;
            }
            if (!dig) {
                return -1;
            }
            if (!state.getFluidState().isEmpty()) {
                return -1;
            }
            float hardness = state.getDestroySpeed(level, cell);
            if (hardness < 0f || hardness > maxHardness) {
                return -1;
            }
            cost += 2.0 + hardness;
        }
        BlockState below = level.getBlockState(pos.below());
        if (below.isAir() || !below.getFluidState().isEmpty()) {
            return -1;
        }
        return cost;
    }

    private static BlockPos highestWalkableNear(Level level, BlockPos pos, boolean dig, float maxHardness) {
        for (int dy = 0; dy <= 4; dy++) {
            BlockPos up = pos.above(dy);
            if (enterCost(level, up, dig, maxHardness) >= 0) {
                return up;
            }
        }
        for (int dy = 1; dy <= 6; dy++) {
            BlockPos down = pos.below(dy);
            if (enterCost(level, down, dig, maxHardness) >= 0) {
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
