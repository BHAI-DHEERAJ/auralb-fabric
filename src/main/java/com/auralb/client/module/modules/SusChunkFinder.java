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
 * Finds chunks that have been ticking, which means someone has been standing near them.
 *
 * <p>Growth is the clock. Bamboo, kelp, cocoa, vines and amethyst only advance while their chunk is
 * ticking, and chunks only tick around players. A chunk deep in the wilderness with fully grown
 * bamboo, a full honey nest or a finished amethyst cluster has been simulated, so a player has been
 * within range — recently enough that the growth completed.</p>
 *
 * <p>Only loaded chunks are scanned: nothing about a chunk can be read before the server sends it,
 * so {@code Infinite Range} means everything in render distance rather than the whole map. Scans run
 * on a timer and are capped, so flying across the map does not stall the client.</p>
 */
public class SusChunkFinder extends Module {

    private final BoolSetting infiniteRange = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting range = add(new NumberSetting("Range", 128.0, 16.0, 2048.0, 16.0, "m"));
    private final NumberSetting threshold = add(new NumberSetting("Min Grown", 3.0, 1.0, 50.0, 1.0));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));
    private final BoolSetting labels = add(new BoolSetting("Labels", true));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFFFFB020));

    private record Sus(int chunkX, int chunkZ, int grown) {
    }

    private final List<Sus> found = new ArrayList<>();

    private int scanTicks;

    public SusChunkFinder() {
        super("SusChunkFinder", "Finds ticking chunks from grown bamboo, kelp, cocoa and amethyst.",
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
                if (!result.visited(threshold.getInt())) {
                    continue;
                }
                found.add(new Sus(centreX + dx, centreZ + dz, result.grown()));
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
        for (Sus sus : found) {
            double x0 = sus.chunkX() << 4;
            double z0 = sus.chunkZ() << 4;
            AABB box = new AABB(x0, mc().player.getY() - 32.0, z0,
                    x0 + 16.0, mc().player.getY() + 32.0, z0 + 16.0);

            frame.outline(box, colour, 1.4f, true);
            if (tracers.get()) {
                frame.line(start, new Vec3(x0 + 8.0, box.getCenter().y, z0 + 8.0), colour, 1.0f, true);
            }
            if (labels.get()) {
                frame.label(new Vec3(x0 + 8.0, mc().player.getY() + 34.0, z0 + 8.0),
                        sus.grown() + " grown", colour, 1.0f, true);
            }
        }
    }
}
