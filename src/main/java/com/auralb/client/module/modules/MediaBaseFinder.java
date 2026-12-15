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
 * Points at the chunk a base is most likely in.
 *
 * <p>It clusters the activity log into groups: a player mining a tunnel leaves a long thin trail,
 * while a base leaves a dense knot of changes in one place over time. Groups with enough hits inside
 * a tight radius are reported with distance and compass direction from you, so after a teleport you
 * can pick a heading instead of wandering.</p>
 *
 * <p>The clustering is greedy and bounded — each chunk joins the first group whose centre is within
 * the group radius, otherwise it starts one — so the cost stays linear in the number of chunks
 * logged.</p>
 */
public class MediaBaseFinder extends Module {

    private static final double GROUP_RADIUS = 48.0;

    private final NumberSetting range = add(new NumberSetting("Range", 512.0, 32.0, 4096.0, 32.0, "m"));
    private final NumberSetting minHits = add(new NumberSetting("Min Changes", 4.0, 1.0, 100.0, 1.0));
    private final NumberSetting maxGroups = add(new NumberSetting("Max Groups", 8.0, 1.0, 32.0, 1.0));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));
    private final BoolSetting direction = add(new BoolSetting("Direction", true));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFFFFD60A));

    private static final class Group {
        double x;
        double z;
        int chunks;
        long hits;

        void add(double x, double z, long hits) {
            this.x += x;
            this.z += z;
            this.chunks++;
            this.hits += hits;
        }

        double centreX() {
            return x / Math.max(1, chunks);
        }

        double centreZ() {
            return z / Math.max(1, chunks);
        }
    }

    private final List<Group> groups = new ArrayList<>();

    public MediaBaseFinder() {
        super("MediaBaseFinder", "Groups recorded chunk activity and points at the likely base.",
                Category.RENDER);
    }

    @Override
    public void onEnable() {
        groups.clear();
    }

    @Override
    public void onDisable() {
        groups.clear();
    }

    @Override
    public void onTick() {
        if (mc().player == null) {
            groups.clear();
            return;
        }
        groups.clear();
        double max = range.get();
        double maxSqr = max * max;
        Vec3 eye = mc().player.position();
        int limit = maxGroups.getInt();

        for (ChunkActivity.Entry entry : ChunkActivity.entries()) {
            double x = (entry.chunkX() << 4) + 8.0;
            double z = (entry.chunkZ() << 4) + 8.0;
            if (eye.distanceToSqr(x, eye.y, z) > maxSqr) {
                continue;
            }
            Group target = null;
            for (Group group : groups) {
                double dx = group.centreX() - x;
                double dz = group.centreZ() - z;
                if (dx * dx + dz * dz <= GROUP_RADIUS * GROUP_RADIUS) {
                    target = group;
                    break;
                }
            }
            if (target == null) {
                if (groups.size() >= limit) {
                    continue;
                }
                target = new Group();
                groups.add(target);
            }
            target.add(x, z, entry.hits());
        }

        groups.removeIf(group -> group.hits < minHits.get());
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (groups.isEmpty()) {
            return;
        }
        Vec3 start = frame.camera();
        int colour = color.getArgb();

        for (Group group : groups) {
            Vec3 centre = new Vec3(group.centreX(), mc().player.getY(), group.centreZ());
            AABB box = new AABB(centre.x - 8.0, centre.y - 32.0, centre.z - 8.0,
                    centre.x + 8.0, centre.y + 32.0, centre.z + 8.0);

            frame.outline(box, colour, 1.6f, true);
            if (tracers.get()) {
                frame.line(start, centre, colour, 1.2f, true);
            }
            int metres = (int) Math.round(start.distanceTo(centre));
            String text = group.hits + " changes, " + metres + "m";
            if (direction.get()) {
                text = text + " " + compass(start, centre);
            }
            frame.label(centre.add(0, 34.0, 0), text, colour, 1.0f, true);
        }
    }

    /** Eight-point compass bearing from the camera to the group. */
    private static String compass(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double degrees = Math.toDegrees(Math.atan2(-dx, dz));
        String[] points = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int index = (int) Math.round(degrees / 45.0) & 7;
        return points[index];
    }
}
