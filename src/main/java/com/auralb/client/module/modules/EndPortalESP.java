package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.Range;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Stronghold finder: boxes the end portal blocks and every frame around them.
 *
 * <p>Frames are split by state, because an empty frame and a frame holding an eye are different
 * information when you are looking for a portal to fill. Each cluster also reports how many eyes
 * are already placed, so a half-finished portal reads at a glance.</p>
 *
 * <p>Scanning follows the shape the other block modules use: the chunk palette is tested with
 * {@code maybeHas} before any block is read, results are cached for ten ticks and re-scanned early
 * when the player has moved more than eight blocks. Portal blocks and frames are small, bounded sets,
 * so the cap here is far below anything that could stall a frame.</p>
 */
public class EndPortalESP extends Module {

    private static final int MAX_BOXES = 4096;

    /** How far a frame may sit from a cluster centre before it starts a new cluster. */
    private static final double CLUSTER_RADIUS_SQR = 8.0 * 8.0;

    /** A full ring is twelve frames; the label reports against that constant. */
    private static final int FRAMES_PER_PORTAL = 12;

    private enum Kind {
        FRAME_EMPTY,
        FRAME_EYE,
        PORTAL
    }

    private record Found(AABB box, Kind kind) {
    }

    private static final class Cluster {
        double x;
        double y;
        double z;
        int frames;
        int eyes;

        void add(double px, double py, double pz, boolean eye) {
            x += px;
            y += py;
            z += pz;
            frames++;
            if (eye) {
                eyes++;
            }
        }

        double centerX() {
            return x / Math.max(1, frames);
        }

        double centerY() {
            return y / Math.max(1, frames);
        }

        double centerZ() {
            return z / Math.max(1, frames);
        }
    }

    private final BoolSetting infiniteRange = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 128.0, 16.0, 2048.0, 1.0, "m"));
    private final BoolSetting throughWalls = add(new BoolSetting("Through Walls", true));

    private final BoolSetting frames = add(new BoolSetting("Frames", true));
    private final BoolSetting portals = add(new BoolSetting("Portal Blocks", true));
    private final BoolSetting eyeLabel = add(new BoolSetting("Eye Count", true));

    private final BoolSetting fill = add(new BoolSetting("Fill", true));
    private final BoolSetting outline = add(new BoolSetting("Outline", true));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));
    private final NumberSetting tracerWidth = add(new NumberSetting("Tracer Width", 1.2, 0.5, 3.0, 0.1));

    private final ColorSetting emptyColor = add(new ColorSetting("Empty Frame", 0xFFFF3B30));
    private final ColorSetting eyeColor = add(new ColorSetting("Frame With Eye", 0xFF34C759));
    private final ColorSetting portalColor = add(new ColorSetting("Portal Block", 0xFFAF52DE));

    private final List<Found> found = new ArrayList<>();
    private final List<Cluster> clusters = new ArrayList<>();

    private int scanTicks;
    private Vec3 lastScanPos;

    public EndPortalESP() {
        super("EndPortalESP", "Boxes end portal blocks and frames, with an eye count per portal.",
                Category.RENDER);
    }

    @Override
    public void onEnable() {
        found.clear();
        clusters.clear();
        scanTicks = 0;
        lastScanPos = null;
    }

    @Override
    public void onDisable() {
        found.clear();
        clusters.clear();
    }

    @Override
    public void onTick() {
        if (mc().level == null || mc().player == null) {
            found.clear();
            clusters.clear();
            return;
        }
        boolean moved = lastScanPos == null || lastScanPos.distanceToSqr(mc().player.position()) > 64.0;
        if (--scanTicks > 0 && !moved && !found.isEmpty()) {
            return;
        }
        scan();
        scanTicks = 10;
        lastScanPos = mc().player.position();
    }

    private void scan() {
        found.clear();
        clusters.clear();
        if (mc().level == null || mc().player == null) {
            return;
        }

        double max = Range.max(infiniteRange.get(), maxDistance.get());
        double maxSqr = max * max;
        Vec3 origin = mc().player.position();

        int radius = Range.chunkRadius(infiniteRange.get(), maxDistance.get());
        int centerX = mc().player.chunkPosition().x();
        int centerZ = mc().player.chunkPosition().z();

        for (int dx = -radius; dx <= radius && found.size() < MAX_BOXES; dx++) {
            for (int dz = -radius; dz <= radius && found.size() < MAX_BOXES; dz++) {
                LevelChunk chunk = mc().level.getChunk(centerX + dx, centerZ + dz);
                if (chunk == null) {
                    continue;
                }
                scanChunk(chunk, origin, maxSqr);
            }
        }
    }

    private void scanChunk(LevelChunk chunk, Vec3 origin, double maxSqr) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (section == null || section.hasOnlyAir()) {
                continue;
            }
            if (!section.getStates().maybeHas(this::tracked)) {
                continue;
            }
            int baseY = mc().level.getSectionYFromSectionIndex(index) * 16;
            int baseX = chunk.getPos().getMinBlockX();
            int baseZ = chunk.getPos().getMinBlockZ();
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        Kind kind = kindOf(state);
                        if (kind == null) {
                            continue;
                        }
                        double worldX = baseX + x;
                        double worldY = baseY + y;
                        double worldZ = baseZ + z;
                        if (distanceSqr(origin, worldX, worldY, worldZ) > maxSqr) {
                            continue;
                        }
                        if (found.size() >= MAX_BOXES) {
                            return;
                        }
                        found.add(new Found(new AABB(worldX, worldY, worldZ,
                                worldX + 1.0, worldY + 1.0, worldZ + 1.0), kind));
                        if (kind != Kind.PORTAL) {
                            cluster(kind, worldX, worldY, worldZ);
                        }
                    }
                }
            }
        }
    }

    private Kind kindOf(BlockState state) {
        if (state.getBlock() == Blocks.END_PORTAL) {
            return portals.get() ? Kind.PORTAL : null;
        }
        if (state.getBlock() == Blocks.END_PORTAL_FRAME) {
            if (!frames.get()) {
                return null;
            }
            return state.getValue(EndPortalFrameBlock.HAS_EYE) ? Kind.FRAME_EYE : Kind.FRAME_EMPTY;
        }
        return null;
    }

    /** True when the palette holds anything this module draws; drives the section skip. */
    private boolean tracked(BlockState state) {
        return state.getBlock() == Blocks.END_PORTAL || state.getBlock() == Blocks.END_PORTAL_FRAME;
    }

    private void cluster(Kind kind, double x, double y, double z) {
        for (Cluster cluster : clusters) {
            double dx = cluster.centerX() - x;
            double dy = cluster.centerY() - y;
            double dz = cluster.centerZ() - z;
            if (dx * dx + dy * dy + dz * dz <= CLUSTER_RADIUS_SQR) {
                cluster.add(x, y, z, kind == Kind.FRAME_EYE);
                return;
            }
        }
        Cluster cluster = new Cluster();
        cluster.add(x, y, z, kind == Kind.FRAME_EYE);
        clusters.add(cluster);
    }

    private static double distanceSqr(Vec3 origin, double x, double y, double z) {
        double dx = origin.x - x;
        double dy = origin.y - y;
        double dz = origin.z - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private int colorOf(Kind kind) {
        return switch (kind) {
            case FRAME_EMPTY -> emptyColor.get();
            case FRAME_EYE -> eyeColor.get();
            case PORTAL -> portalColor.get();
        };
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (found.isEmpty()) {
            return;
        }
        boolean xray = throughWalls.get();
        Vec3 camera = frame.camera();
        Vec3 start = camera.add(Vec3.directionFromRotation(mc().player.getXRot(), mc().player.getYRot())
                .scale(0.6));

        for (Found box : found) {
            int color = colorOf(box.kind());
            AABB bounds = box.box().contract(0.01, 0.01, 0.01);

            if (outline.get()) {
                frame.outline(bounds, ColorUtil.withAlpha(color, 0.95f), 1.6f, xray);
            }
            if (fill.get()) {
                frame.fill(bounds, ColorUtil.withAlpha(color, 0.24f), xray);
            }
            if (tracers.get() && start.distanceToSqr(bounds.getCenter()) < 160.0 * 160.0) {
                frame.line(start, bounds.getCenter(), ColorUtil.withAlpha(color, 0.85f),
                        tracerWidth.getFloat(), false);
            }
        }

        if (!eyeLabel.get()) {
            return;
        }
        for (Cluster cluster : clusters) {
            Vec3 at = new Vec3(cluster.centerX() + 0.5, cluster.centerY() + 2.0,
                    cluster.centerZ() + 0.5);
            String text = "Eyes " + cluster.eyes + "/" + FRAMES_PER_PORTAL;
            int color = cluster.eyes >= FRAMES_PER_PORTAL ? 0xFF34C759 : 0xFFFFD60A;
            frame.label(at, text, color, 1.0f, true);
        }
    }

    /** Nearest portal cluster, for anything that wants to walk to one later. */
    public BlockPos nearestPortal() {
        if (clusters.isEmpty() || mc().player == null) {
            return null;
        }
        Cluster best = null;
        double bestDistance = Double.MAX_VALUE;
        Vec3 eye = mc().player.position();
        for (Cluster cluster : clusters) {
            double dx = cluster.centerX() - eye.x;
            double dy = cluster.centerY() - eye.y;
            double dz = cluster.centerZ() - eye.z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = cluster;
            }
        }
        if (best == null) {
            return null;
        }
        return BlockPos.containing(best.centerX(), best.centerY(), best.centerZ());
    }
}
