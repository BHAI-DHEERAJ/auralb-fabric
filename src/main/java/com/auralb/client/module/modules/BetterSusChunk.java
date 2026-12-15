package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.GrowthScan;
import com.auralb.client.util.Range;
import com.auralb.client.util.WorldRender;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds chunks nobody has been near.
 *
 * <p>The inverse of {@link SusChunkFinder}. A chunk that holds growth blocks which have not grown is
 * a chunk that has not been ticking — bamboo that should have shot up, kelp that should have reached
 * the surface, and none of it happened. Nobody has been close enough to tick it, which is exactly the
 * kind of chunk a stash gets buried in.</p>
 *
 * <p>Chunks with no growth blocks at all are skipped rather than assumed clean: without growth there
 * is no clock, so nothing can be said about them one way or the other.</p>
 */
public class BetterSusChunk extends Module {

    private final BoolSetting infiniteRange = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting range = add(new NumberSetting("Range", 128.0, 16.0, 2048.0, 16.0, "m"));
    private final NumberSetting minGrowth = add(new NumberSetting("Min Growth Blocks", 4.0, 1.0, 40.0, 1.0));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));
    private final BoolSetting labels = add(new BoolSetting("Labels", true));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFF34C759));

    private record Untouched(int chunkX, int chunkZ, int growth) {
    }

    private final List<Untouched> found = new ArrayList<>();

    private int scanTicks;

    public BetterSusChunk() {
        super("BetterSusChunk", "Marks chunks whose natural growth never advanced, so nobody has been near.",
                Category.RENDER);
    }

    @Override
    public void onEnable() {
        found.clear();
        scanTicks = 0;
    }

    @Override
    public void onDisable() {
        found.clear();
    }

    @Override
    public void onTick() {
        if (mc().level == null || mc().player == null) {
            found.clear();
            return;
        }
        if (--scanTicks > 0) {
            return;
        }
        scanTicks = 20;
        scan();
    }

    private void scan() {
        found.clear();
        double max = Range.max(infiniteRange.get(), range.get());
        double maxSqr = max * max;
        int radius = Range.chunkRadius(infiniteRange.get(), range.get());
        int centreX = mc().player.chunkPosition().x();
        int centreZ = mc().player.chunkPosition().z();
        Vec3 eye = mc().player.position();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double x = ((centreX + dx) << 4) + 8.0;
                double z = ((centreZ + dz) << 4) + 8.0;
                if (eye.distanceToSqr(x, eye.y, z) > maxSqr) {
                    continue;
                }
                LevelChunk chunk = mc().level.getChunk(centreX + dx, centreZ + dz);
                if (chunk == null) {
                    continue;
                }
                GrowthScan.Result result = GrowthScan.scan(chunk);
                if (result.growth() < minGrowth.getInt()) {
                    continue;
                }
                if (result.grown() > 0) {
                    continue;
                }
                found.add(new Untouched(centreX + dx, centreZ + dz, result.growth()));
            }
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (found.isEmpty()) {
            return;
        }
        Vec3 start = frame.camera();
        int colour = color.getArgb();
        for (Untouched chunk : found) {
            double x0 = chunk.chunkX() << 4;
            double z0 = chunk.chunkZ() << 4;
            AABB box = new AABB(x0, mc().player.getY() - 32.0, z0,
                    x0 + 16.0, mc().player.getY() + 32.0, z0 + 16.0);

            frame.outline(box, colour, 1.4f, true);
            if (tracers.get()) {
                frame.line(start, new Vec3(x0 + 8.0, box.getCenter().y, z0 + 8.0), colour, 1.0f, true);
            }
            if (labels.get()) {
                frame.label(new Vec3(x0 + 8.0, mc().player.getY() + 34.0, z0 + 8.0),
                        "untouched", colour, 1.0f, true);
            }
        }
    }
}
