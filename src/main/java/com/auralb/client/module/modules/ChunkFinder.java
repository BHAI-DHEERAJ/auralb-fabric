package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

public class ChunkFinder extends Module {

    public final NumberSetting range = add(new NumberSetting("Range", 64.0, 16.0, 128.0, 8.0, "m"));
    public final BoolSetting showAmethyst = add(new BoolSetting("Amethyst", true));
    public final BoolSetting showMined = add(new BoolSetting("Mined Amethyst", true));
    public final BoolSetting showTunnels = add(new BoolSetting("Tunnels", true));
    public final BoolSetting showKelp = add(new BoolSetting("Kelp", true));
    public final ModeSetting boxMode = add(new ModeSetting("Box Mode", "Both", "Fill", "Outline", "Both"));
    public final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", 45.0, 0.0, 255.0, 5.0));
    public final NumberSetting outlineAlpha = add(new NumberSetting("Outline Alpha", 180.0, 0.0, 255.0, 5.0));
    public final NumberSetting minTunnelLen = add(new NumberSetting("Min Tunnel Length", 6.0, 3.0, 20.0, 1.0));
    public final NumberSetting minKelpHeight = add(new NumberSetting("Min Kelp Height", 8.0, 2.0, 32.0, 1.0));
    public final NumberSetting minedThreshold = add(new NumberSetting("Mined Threshold", 3.0, 0.0, 8.0, 1.0));
    public final NumberSetting rescanInterval = add(new NumberSetting("Rescan Interval", 300.0, 0.0, 600.0, 15.0));
    public final ColorSetting amethystColor = add(new ColorSetting("Amethyst Color", 0xFF800080));
    public final ColorSetting minedColor = add(new ColorSetting("Mined Color", 0xFFFF0000));
    public final ColorSetting tunnelColor = add(new ColorSetting("Tunnel Color", 0xFFFFFF00));
    public final ColorSetting kelpColor = add(new ColorSetting("Kelp Color", 0xFF00FF00));

    private static final int CHUNKS_PER_TICK = 2;
    private static final int RESCAN_COOLDOWN_TICKS = 40;
    private static final int MIN_ROCK_RUN = 10;
    private static final int MAX_ISOLATED_CELLS = 8;
    private static final int MAX_VISIBLE_CHUNKS = 2;
    private static final int MAX_ISOLATED_GRAVEL = 4;
    private static final int TUNNEL_SAMPLES = 8;
    private static final int TUNNEL_MIN_MISMATCH = 3;

    private static final Set<Block> NEVER_RUN = Set.of(
            Blocks.BEDROCK, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN,
            Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.TUFF,
            Blocks.REINFORCED_DEEPSLATE, Blocks.POINTED_DRIPSTONE,
            Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER,
            Blocks.LARGE_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.SMALL_AMETHYST_BUD,
            Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG, Blocks.JUNGLE_LOG,
            Blocks.ACACIA_LOG, Blocks.DARK_OAK_LOG, Blocks.MANGROVE_LOG, Blocks.CHERRY_LOG,
            Blocks.CRIMSON_STEM, Blocks.WARPED_STEM,
            Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES, Blocks.JUNGLE_LEAVES,
            Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.MANGROVE_LEAVES, Blocks.CHERRY_LEAVES,
            Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES,
            Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE,
            Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE,
            Blocks.DEEPSLATE_COAL_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.DEEPSLATE_COPPER_ORE,
            Blocks.DEEPSLATE_GOLD_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
            Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
            Blocks.NETHER_QUARTZ_ORE, Blocks.NETHER_GOLD_ORE);

    private static final Set<Block> ROCK = Set.of(
            Blocks.STONE, Blocks.DEEPSLATE, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK,
            Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
            Blocks.END_STONE, Blocks.NETHERRACK, Blocks.BLACKSTONE);

    private static final Set<Block> NATURAL_NON_ROCK = Set.of(
            Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.GRASS_BLOCK,
            Blocks.PODZOL, Blocks.MYCELIUM, Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL,
            Blocks.CLAY, Blocks.MOSS_BLOCK, Blocks.SCULK, Blocks.MUD, Blocks.PACKED_MUD,
            Blocks.SNOW_BLOCK, Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.MAGMA_BLOCK,
            Blocks.GLOWSTONE, Blocks.SOUL_SAND, Blocks.SOUL_SOIL);

    private static final Set<Block> ROCK_RING_NEUTRAL = Set.of(
            Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE,
            Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE,
            Blocks.DEEPSLATE_COAL_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.DEEPSLATE_COPPER_ORE,
            Blocks.DEEPSLATE_GOLD_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
            Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
            Blocks.NETHER_QUARTZ_ORE, Blocks.NETHER_GOLD_ORE,
            Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.TUFF,
            Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE,
            Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.SCULK_CATALYST, Blocks.SCULK_SHRIEKER, Blocks.SCULK_SENSOR,
            Blocks.MOSS_BLOCK, Blocks.CLAY, Blocks.MUD, Blocks.PACKED_MUD,
            Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.GRASS_BLOCK,
            Blocks.PODZOL, Blocks.MYCELIUM, Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL,
            Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
            Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW,
            Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER,
            Blocks.LARGE_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.SMALL_AMETHYST_BUD,
            Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.REINFORCED_DEEPSLATE,
            Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.MAGMA_BLOCK, Blocks.GLOWSTONE,
            Blocks.NETHERRACK, Blocks.BLACKSTONE, Blocks.SOUL_SAND, Blocks.SOUL_SOIL,
            Blocks.END_STONE);

    private final Map<Long, List<Finding>> chunkFindings = new HashMap<>();
    private final Queue<Long> scanQueue = new ConcurrentLinkedQueue<>();
    private final Set<Long> queuedChunks = new HashSet<>();
    private final Set<Long> scannedChunks = new HashSet<>();
    private final Map<Long, Integer> lastScanTick = new HashMap<>();
    private int tickCounter;
    private int tick;
    private String lastSettings = "";

    public ChunkFinder() {
        super("ChunkFinder", "Highlights chunks with amethyst, mined amethyst, tunnels or kelp.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        clear();
    }

    @Override
    public void onDisable() {
        clear();
    }

    @Override
    public void onTick() {
        if (mc().level == null || mc().player == null) {
            return;
        }
        tick++;
        String settings = settingsSnapshot();
        if (!settings.equals(lastSettings)) {
            lastSettings = settings;
            scannedChunks.clear();
        }
        double rescanSeconds = rescanInterval.get();
        if (rescanSeconds > 0.0 && ++tickCounter >= Math.max(20, Math.round(rescanSeconds * 20.0))) {
            tickCounter = 0;
            scannedChunks.clear();
        }

        int radius = Math.max(1, Math.min(8, (int) Math.round(range.get()) / 16));
        int playerChunkX = mc().player.chunkPosition().x;
        int playerChunkZ = mc().player.chunkPosition().z;
        Set<Long> active = new HashSet<>();
        for (int cx = playerChunkX - radius; cx <= playerChunkX + radius; cx++) {
            for (int cz = playerChunkZ - radius; cz <= playerChunkZ + radius; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                active.add(key);
                if (!scannedChunks.contains(key) && queuedChunks.add(key)) {
                    scanQueue.add(key);
                }
            }
        }

        int processed = 0;
        while (!scanQueue.isEmpty() && processed < CHUNKS_PER_TICK) {
            Long key = scanQueue.poll();
            if (key == null) break;
            queuedChunks.remove(key);
            LevelChunk chunk = mc().level.getChunk(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk != null) {
                scanChunk(chunk);
                scannedChunks.add(key);
                lastScanTick.put(key, tick);
                processed++;
            }
        }

        chunkFindings.keySet().removeIf(key -> !active.contains(key) && !scanQueue.contains(key));
    }

    private void scanChunk(LevelChunk chunk) {
        List<Finding> found = new ArrayList<>();
        if (showAmethyst.get() || showMined.get()) {
            scanAmethyst(chunk, found);
        }
        if (showTunnels.get()) {
            scanTunnels(chunk, found);
        }
        if (showKelp.get()) {
            scanKelp(chunk, found);
        }
        long key = chunk.getPos().toLong();
        chunkFindings.remove(key);
        if (!found.isEmpty()) {
            chunkFindings.put(key, found);
        }
    }

    private void scanAmethyst(LevelChunk chunk, List<Finding> found) {
        LevelChunkSection[] sections = chunk.getSections();
        int baseY = mc().level.getMinBuildHeight();
        int startX = chunk.getPos().getMinBlockX();
        int startZ = chunk.getPos().getMinBlockZ();
        int amethystBlocks = 0;
        int clusters = 0;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

        for (int si = 0; si < sections.length; si++) {
            LevelChunkSection section = sections[si];
            if (section == null || section.hasOnlyAir()) continue;
            int sectionBaseY = baseY + si * 16;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = 0; y < 16; y++) {
                        Block block = section.getBlockState(x, y, z).getBlock();
                        if (block == Blocks.AMETHYST_BLOCK || block == Blocks.BUDDING_AMETHYST
                                || block == Blocks.AMETHYST_CLUSTER || block == Blocks.LARGE_AMETHYST_BUD
                                || block == Blocks.MEDIUM_AMETHYST_BUD || block == Blocks.SMALL_AMETHYST_BUD) {
                            if (block == Blocks.AMETHYST_BLOCK || block == Blocks.BUDDING_AMETHYST) {
                                amethystBlocks++;
                            } else {
                                clusters++;
                            }
                            int wx = startX + x;
                            int wy = sectionBaseY + y;
                            int wz = startZ + z;
                            minX = Math.min(minX, wx); maxX = Math.max(maxX, wx);
                            minY = Math.min(minY, wy); maxY = Math.max(maxY, wy);
                            minZ = Math.min(minZ, wz); maxZ = Math.max(maxZ, wz);
                        }
                    }
                }
            }
        }
        if (amethystBlocks + clusters < 1) return;
        if (clusters >= Math.round(minedThreshold.get())) {
            found.add(new Finding(Kind.AMETHYST, minY, maxY, minX, maxX, minZ, maxZ));
        } else {
            found.add(new Finding(Kind.AMETHYST_MINED, minY, maxY, minX, maxX, minZ, maxZ));
        }
    }

    private void scanKelp(LevelChunk chunk, List<Finding> found) {
        int chunkX = chunk.getPos().getMinBlockX();
        int chunkZ = chunk.getPos().getMinBlockZ();
        int minHeight = (int) Math.round(minKelpHeight.get());
        int worldBottom = mc().level.getMinBuildHeight();
        int worldTop = mc().level.getMaxBuildHeight();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = chunkX + lx;
                int z = chunkZ + lz;
                for (int y = worldTop - 1; y >= worldBottom; y--) {
                    Block block = blockAt(chunk, x, y, z);
                    if (block != Blocks.KELP && block != Blocks.KELP_PLANT) continue;
                    int bottom = y;
                    while (bottom > worldBottom) {
                        Block below = blockAt(chunk, x, bottom - 1, z);
                        if (below != Blocks.KELP && below != Blocks.KELP_PLANT) break;
                        bottom--;
                    }
                    boolean fullyGrown = blockAt(chunk, x, y + 1, z) == Blocks.AIR;
                    if (y - bottom + 1 >= minHeight && fullyGrown) {
                        found.add(new Finding(Kind.KELP, y, y, chunkX, chunkX + 15, chunkZ, chunkZ + 15));
                    }
                    y = bottom;
                }
            }
        }
    }

    private void scanTunnels(LevelChunk chunk, List<Finding> found) {
        int chunkX = chunk.getPos().getMinBlockX();
        int chunkZ = chunk.getPos().getMinBlockZ();
        int minRun = (int) Math.round(minTunnelLen.get());
        int worldBottom = mc().level.getMinBuildHeight();
        int worldTop = mc().level.getMaxBuildHeight();
        List<int[]> runs = new ArrayList<>();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = chunkX + lx;
                int z = chunkZ + lz;
                int runStart = -1;
                Block runBlock = null;
                for (int y = worldTop - 1; y >= worldBottom; y--) {
                    Block block = blockAt(chunk, x, y, z);
                    if (block == runBlock) continue;
                    if (runBlock != null && runStart - y >= minRun && isTunnelRun(x, y + 1, runStart, z, runBlock)) {
                        mergeRun(runs, y + 1, runStart);
                    }
                    runBlock = block;
                    runStart = y;
                }
                if (runBlock != null && runStart - worldBottom + 1 >= minRun
                        && isTunnelRun(x, worldBottom, runStart, z, runBlock)) {
                    mergeRun(runs, worldBottom, runStart);
                }
            }
        }
        for (int[] run : runs) {
            found.add(new Finding(Kind.TUNNEL, run[0], run[1], chunkX, chunkX + 15, chunkZ, chunkZ + 15));
        }
    }

    private void mergeRun(List<int[]> runs, int minY, int maxY) {
        for (int[] run : runs) {
            if (Math.max(run[0], minY) <= Math.min(run[1], maxY) + 3) {
                run[0] = Math.min(run[0], minY);
                run[1] = Math.max(run[1], maxY);
                return;
            }
        }
        runs.add(new int[]{minY, maxY});
    }

    private boolean isTunnelRun(int x, int minY, int maxY, int z, Block block) {
        if (block.defaultBlockState().isAir() || block.defaultBlockState().liquid() || NEVER_RUN.contains(block)) {
            return false;
        }
        int runLen = Math.max(1, maxY - minY + 1);
        if (!ROCK.contains(block) && !NATURAL_NON_ROCK.contains(block)) {
            return true;
        }
        if (ROCK.contains(block) && runLen < Math.max((int) Math.round(minTunnelLen.get()), MIN_ROCK_RUN)) {
            return false;
        }
        int step = Math.max(1, (runLen + TUNNEL_SAMPLES - 1) / TUNNEL_SAMPLES);
        int mismatch = 0;
        for (int i = 0; i < TUNNEL_SAMPLES; i++) {
            int y = minY + Math.min(runLen - 1, i * step);
            if (standsOut(x, y, z, block)) mismatch++;
        }
        return mismatch >= TUNNEL_MIN_MISMATCH;
    }

    private boolean standsOut(int x, int y, int z, Block block) {
        if (ROCK.contains(block)) return rockStandsOut(x, y, z, block);
        return isolatedColumn(x, y, z, block);
    }

    private boolean rockStandsOut(int x, int y, int z, Block block) {
        int same = 0, other = 0, solid = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue;
                BlockState state = mc().level.getBlockState(new BlockPos(x + dx, y, z + dz));
                if (state.isAir() || state.liquid()) continue;
                solid++;
                Block nb = state.getBlock();
                if (nb == block) { same++; continue; }
                if (ROCK_RING_NEUTRAL.contains(nb)) continue;
                other++;
            }
        }
        return solid >= 8 && other > same;
    }

    private boolean isolatedColumn(int x, int y, int z, Block block) {
        int solid = 0, same = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue;
                BlockState state = mc().level.getBlockState(new BlockPos(x + dx, y, z + dz));
                if (state.isAir() || state.liquid()) continue;
                solid++;
                if (state.getBlock() == block) same++;
            }
        }
        for (int dy = -1; dy <= 1; dy += 2) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockState state = mc().level.getBlockState(new BlockPos(x + dx, y + dy, z + dz));
                    if (state.getBlock() == block) same++;
                }
            }
        }
        int limit = block == Blocks.GRAVEL ? MAX_ISOLATED_GRAVEL : MAX_ISOLATED_CELLS;
        return solid >= 8 && same <= limit;
    }

    private Block blockAt(LevelChunk chunk, int x, int y, int z) {
        int sectionIndex = (y - mc().level.getMinBuildHeight()) >> 4;
        LevelChunkSection[] sections = chunk.getSections();
        if (sectionIndex < 0 || sectionIndex >= sections.length) return Blocks.AIR;
        LevelChunkSection section = sections[sectionIndex];
        if (section == null || section.hasOnlyAir()) return Blocks.AIR;
        return section.getBlockState(x & 15, y & 15, z & 15).getBlock();
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (mc().level == null || mc().player == null || chunkFindings.isEmpty()) return;
        int fill = clamp255(fillAlpha.get());
        int outline = clamp255(outlineAlpha.get());
        boolean doFill = fill > 0 && (boxMode.is("Fill") || boxMode.is("Both"));
        boolean doOutline = outline > 0 && (boxMode.is("Outline") || boxMode.is("Both"));
        if (!doFill && !doOutline) return;

        double playerX = mc().player.getX();
        double playerZ = mc().player.getZ();
        List<RenderChunk> chunks = new ArrayList<>();
        for (Map.Entry<Long, List<Finding>> entry : chunkFindings.entrySet()) {
            long key = entry.getKey();
            int chunkStartX = ChunkPos.getX(key) << 4;
            int chunkStartZ = ChunkPos.getZ(key) << 4;
            List<Finding> visible = new ArrayList<>();
            int bestPriority = Integer.MAX_VALUE;
            for (Finding f : entry.getValue()) {
                if (isVisible(f.kind)) {
                    visible.add(f);
                    bestPriority = Math.min(bestPriority, priority(f.kind));
                }
            }
            if (visible.isEmpty()) continue;
            double dx = chunkStartX + 8.0 - playerX;
            double dz = chunkStartZ + 8.0 - playerZ;
            chunks.add(new RenderChunk(chunkStartX, chunkStartZ, bestPriority, dx * dx + dz * dz, visible));
        }
        chunks.sort(Comparator.comparingInt((RenderChunk r) -> r.priority).thenComparingDouble(r -> r.distSq));
        int shown = 0;
        for (RenderChunk rc : chunks) {
            if (shown >= MAX_VISIBLE_CHUNKS) break;
            shown++;
            for (Finding f : rc.findings) {
                int color = colorFor(f.kind);
                double layerY = f.minY + (f.maxY - f.minY) / 2.0;
                double minX = rc.chunkStartX + 0.02;
                double minZ = rc.chunkStartZ + 0.02;
                double maxX = rc.chunkStartX + 16 - 0.02;
                double maxZ = rc.chunkStartZ + 16 - 0.02;
                if (doFill) {
                    frame.fill(new AABB(minX, layerY, minZ, maxX, layerY + 1, maxZ), color, false);
                }
                if (doOutline) {
                    frame.outline(new AABB(minX, layerY, minZ, maxX, layerY + 1, maxZ), color, 2.0f, false);
                }
            }
        }
    }

    private int priority(Kind k) {
        return switch (k) {
            case TUNNEL -> 0;
            case KELP -> 1;
            case AMETHYST_MINED -> 2;
            case AMETHYST -> 3;
        };
    }

    private boolean isVisible(Kind k) {
        return switch (k) {
            case AMETHYST -> showAmethyst.get();
            case AMETHYST_MINED -> showMined.get();
            case TUNNEL -> showTunnels.get();
            case KELP -> showKelp.get();
        };
    }

    private int colorFor(Kind k) {
        return switch (k) {
            case AMETHYST -> amethystColor.getArgb();
            case AMETHYST_MINED -> minedColor.getArgb();
            case TUNNEL -> tunnelColor.getArgb();
            case KELP -> kelpColor.getArgb();
        };
    }

    private String settingsSnapshot() {
        return range.get() + "|" + showAmethyst.get() + "|" + showMined.get() + "|" + showTunnels.get() + "|"
                + showKelp.get() + "|" + minTunnelLen.get() + "|" + minKelpHeight.get() + "|" + minedThreshold.get()
                + "|" + rescanInterval.get();
    }

    private int clamp255(double v) {
        return Math.max(0, Math.min(255, (int) Math.round(v)));
    }

    private void clear() {
        chunkFindings.clear();
        scanQueue.clear();
        queuedChunks.clear();
        scannedChunks.clear();
        lastScanTick.clear();
    }

    private enum Kind { AMETHYST, AMETHYST_MINED, TUNNEL, KELP }

    private record Finding(Kind kind, int minY, int maxY, int minX, int maxX, int minZ, int maxZ) {}

    private record RenderChunk(int chunkStartX, int chunkStartZ, int priority, double distSq, List<Finding> findings) {}

    private static class FindingList extends ArrayList<Finding> {}
}