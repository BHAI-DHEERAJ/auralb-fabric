package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Counts growth in a chunk.
 *
 * <p>Every block counted here only advances while its chunk is being ticked, and a chunk is only
 * ticked while a player is close to it. That is the whole idea behind the sus-chunk family: growth
 * stages are a clock that keeps running only where someone has been standing.</p>
 *
 * <p>Two numbers come back per chunk — how many growth blocks exist, and how many of them reached
 * full growth. A chunk with growth but none of it grown has not been ticked for long enough to
 * matter. A chunk with fully grown bamboo or a full honey nest has been ticking, which means a
 * player has been there, even if they are not there now.</p>
 *
 * <p>Amethyst is handled by block type rather than an age property: a cluster is the last stage of
 * the bud chain, so a cluster means the geode has been growing.</p>
 */
public final class GrowthScan {

    public record Result(int growth, int grown) {
        /** True when enough growth reached full stage to call the chunk visited. */
        public boolean visited(int threshold) {
            return grown >= threshold;
        }
    }

    private GrowthScan() {
    }

    /** Walks one chunk and counts growth. Bounded by the section count, nothing else. */
    public static Result scan(LevelChunk chunk) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return new Result(0, 0);
        }
        int growth = 0;
        int grown = 0;

        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (section == null || section.hasOnlyAir()) {
                continue;
            }
            if (!section.getStates().maybeHas(GrowthScan::tracked)) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!tracked(state)) {
                            continue;
                        }
                        growth++;
                        if (fullyGrown(state)) {
                            grown++;
                        }
                    }
                }
            }
        }
        return new Result(growth, grown);
    }

    /** Palette pre-filter: does this state belong to the growth set at all. */
    public static boolean tracked(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.KELP || block == Blocks.KELP_PLANT
                || block == Blocks.BAMBOO || block == Blocks.VINE
                || block == Blocks.COCOA || block == Blocks.BEE_NEST
                || block == Blocks.AMETHYST_CLUSTER
                || block == Blocks.LARGE_AMETHYST_BUD
                || block == Blocks.MEDIUM_AMETHYST_BUD
                || block == Blocks.SMALL_AMETHYST_BUD
                || block == Blocks.BUDDING_AMETHYST;
    }

    /** True when the block has reached the last stage it can reach on its own. */
    public static boolean fullyGrown(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.AMETHYST_CLUSTER || block == Blocks.BUDDING_AMETHYST) {
            return true;
        }
        if (state.hasProperty(BlockStateProperties.AGE_2)) {
            return state.getValue(BlockStateProperties.AGE_2) >= 2;
        }
        if (state.hasProperty(BlockStateProperties.AGE_15)) {
            return state.getValue(BlockStateProperties.AGE_15) >= 15;
        }
        if (state.hasProperty(BlockStateProperties.AGE_25)) {
            return state.getValue(BlockStateProperties.AGE_25) >= 25;
        }
        if (state.hasProperty(BlockStateProperties.AGE_5)) {
            return state.getValue(BlockStateProperties.AGE_5) >= 5;
        }
        return false;
    }

    /** Convenience: the chunk a block position belongs to. */
    public static LevelChunk chunkAt(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        return mc.level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
}
