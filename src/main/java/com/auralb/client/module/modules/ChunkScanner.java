package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ChunkActivity;
import com.auralb.client.util.WorldRender;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Marks chunks whose blocks changed while you were not standing in them.
 *
 * <p>The server only sends a block update for a chunk it is ticking, and it only ticks chunks around
 * players. A chunk that changes when nobody is near it — no player, no flowing liquid, no random tick
 * you could have caused — means a player is in there, mining, placing or farming. Every chunk with a
 * recorded change is boxed, and chunks with repeated changes are drawn brighter because a busy chunk
 * is a base rather than a passing player.</p>
 *
 * <p>The log itself comes from the level hook, so this module costs nothing per tick beyond drawing:
 * no chunks are walked, no palette is touched.</p>
 */
public class ChunkScanner extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 256.0, 16.0, 2048.0, 16.0, "m"));
    private final NumberSetting minHits = add(new NumberSetting("Min Hits", 1.0, 1.0, 50.0, 1.0));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));
    private final BoolSetting labels = add(new BoolSetting("Hit Count", true));
    private final ColorSetting quietColor = add(new ColorSetting("Quiet Color", 0xFF4FC3F7));
    private final ColorSetting busyColor = add(new ColorSetting("Busy Color", 0xFFFF3B30));

    private final List<ChunkActivity.Entry> shown = new ArrayList<>();

    public ChunkScanner() {
        super("ChunkScanner", "Boxes chunks that changed blocks while you were away.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        ChunkActivity.clear();
        shown.clear();
    }

    @Override
    public void onDisable() {
        shown.clear();
    }

    @Override
    public void onTick() {
        if (mc().player == null) {
            shown.clear();
            return;
        }
        shown.clear();
        double max = range.get();
        double maxSqr = max * max;
        Vec3 eye = mc().player.position();

        for (ChunkActivity.Entry entry : ChunkActivity.entries()) {
            if (entry.hits() < minHits.get()) {
                continue;
            }
            double x = (entry.chunkX() << 4) + 8.0;
            double z = (entry.chunkZ() << 4) + 8.0;
            double dx = x - eye.x;
            double dz = z - eye.z;
            if (dx * dx + dz * dz > maxSqr) {
                continue;
            }
            shown.add(entry);
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (shown.isEmpty()) {
            return;
        }
        Vec3 start = frame.camera();
        for (ChunkActivity.Entry entry : shown) {
            double x0 = entry.chunkX() << 4;
            double z0 = entry.chunkZ() << 4;
            AABB box = new AABB(x0, mc().player.getY() - 24.0, z0,
                    x0 + 16.0, mc().player.getY() + 24.0, z0 + 16.0);
            int colour = entry.hits() > 3 ? busyColor.getArgb() : quietColor.getArgb();

            frame.outline(box, colour, 1.4f, true);
            if (tracers.get()) {
                frame.line(start, new Vec3(x0 + 8.0, box.getCenter().y, z0 + 8.0), colour, 1.0f, true);
            }
            if (labels.get()) {
                int metres = (int) Math.round(start.distanceTo(box.getCenter()));
                frame.label(new Vec3(x0 + 8.0, mc().player.getY() + 26.0, z0 + 8.0),
                        entry.hits() + " changes, " + metres + "m", colour, 1.0f, true);
            }
        }
    }
}
