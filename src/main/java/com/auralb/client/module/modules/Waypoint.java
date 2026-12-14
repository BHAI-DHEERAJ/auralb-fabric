package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.WorldRender;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Saves named positions and draws a box, a beam and a label on each one.
 *
 * <p>Waypoints are set with dot commands: {@code .waypoint 100 64 -20 home},
 * {@code .waypoint home 100 64 -20} or {@code .waypoint 100 64 -20}. Only waypoints of the
 * current dimension are drawn. The list is saved with the rest of the config.</p>
 */
public class Waypoint extends Module {

    /** One saved position. */
    public static final class Entry {

        public final String name;
        public final int x;
        public final int y;
        public final int z;
        public final String dimension;

        public Entry(String name, int x, int y, int z, String dimension) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dimension = dimension;
        }
    }

    private static final int MAX_WAYPOINTS = 256;

    private final List<Entry> entries = new ArrayList<>();

    private final BoolSetting alwaysDraw = add(new BoolSetting("Always Draw", true));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFF5CE1E6));
    private final BoolSetting fill = add(new BoolSetting("Fill", true));
    private final BoolSetting outline = add(new BoolSetting("Outline", true));
    private final BoolSetting beam = add(new BoolSetting("Beam", true));
    private final NumberSetting beamHeight = add(new NumberSetting("Beam Height", 24.0, 1.0, 128.0, 1.0, "m"));
    private final BoolSetting label = add(new BoolSetting("Label", true));
    private final BoolSetting showDistance = add(new BoolSetting("Show Distance", true));
    private final BoolSetting tracer = add(new BoolSetting("Tracer", false));
    private final NumberSetting width = add(new NumberSetting("Outline Width", 1.6, 0.5, 4.0, 0.1));
    private final BoolSetting throughWalls = add(new BoolSetting("Through Walls", true));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 0.0, 0.0, 4096.0, 16.0, "m"));

    public Waypoint() {
        super("Waypoint", "Saved positions with a box, a beam and a name.", Category.WORLD);
    }

    public List<Entry> entries() {
        return entries;
    }

    /** Adds a waypoint, or moves the waypoint with the same name. */
    public Entry set(String name, int x, int y, int z) {
        String dimension = mc().level == null ? "" : mc().level.dimension().identifier().toString();
        Entry entry = new Entry(name, x, y, z, dimension);
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).name.equalsIgnoreCase(name)) {
                entries.set(i, entry);
                return entry;
            }
        }
        if (entries.size() >= MAX_WAYPOINTS) {
            entries.remove(0);
        }
        entries.add(entry);
        return entry;
    }

    public Entry get(String name) {
        for (Entry entry : entries) {
            if (entry.name.equalsIgnoreCase(name)) {
                return entry;
            }
        }
        return null;
    }

    public boolean remove(String name) {
        return entries.removeIf(entry -> entry.name.equalsIgnoreCase(name));
    }

    public void clear() {
        entries.clear();
    }

    /** Waypoints stay on screen even when the module is switched off. */
    @Override
    public boolean rendersAlways() {
        return alwaysDraw.get() && !entries.isEmpty();
    }

    /** Saves a waypoint at the player's own position. */
    public Entry setHere(String name) {
        if (mc().player == null) {
            return null;
        }
        String label = name == null || name.isBlank()
                ? "Waypoint " + (entries.size() + 1)
                : name;
        return set(label, mc().player.getBlockX(), mc().player.getBlockY(), mc().player.getBlockZ());
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (mc().level == null || mc().player == null || entries.isEmpty()) {
            return;
        }
        String dimension = mc().level.dimension().identifier().toString();
        Vec3 center = mc().player.position().add(0, 1.62, 0);
        float tint = width.getFloat();

        for (Entry entry : entries) {
            if (!entry.dimension.isEmpty() && !dimension.equals(entry.dimension)) {
                continue;
            }
            Vec3 middle = new Vec3(entry.x + 0.5, entry.y + 0.5, entry.z + 0.5);
            double distance = center.distanceTo(middle);
            if (maxDistance.get() > 0 && distance > maxDistance.get()) {
                continue;
            }

            int rgb = color.getRgb();
            int stroke = 0xFF000000 | rgb;
            int soft = ColorUtil.withAlpha(rgb, 70);

            AABB box = new AABB(entry.x, entry.y, entry.z, entry.x + 1, entry.y + 1, entry.z + 1);
            if (fill.get()) {
                frame.fill(box, soft, throughWalls.get());
            }
            if (outline.get()) {
                frame.outline(box, stroke, tint, throughWalls.get());
            }
            if (beam.get()) {
                frame.line(new Vec3(entry.x + 0.5, entry.y + 1.0, entry.z + 0.5),
                        new Vec3(entry.x + 0.5, entry.y + 1.0 + beamHeight.get(), entry.z + 0.5),
                        stroke, 1.4f, throughWalls.get());
            }
            if (tracer.get()) {
                Vec3 look = Vec3.directionFromRotation(mc().player.getXRot(), mc().player.getYRot());
                frame.tracer(frame.camera().add(look.scale(0.8)), middle, stroke, tint,
                        throughWalls.get());
            }
            if (label.get()) {
                double top = beam.get() ? entry.y + 1.0 + beamHeight.get() : entry.y + 1.0;
                String sub = showDistance.get()
                        ? String.format(Locale.ROOT, "%d m  %d %d %d", (int) Math.round(distance),
                        entry.x, entry.y, entry.z)
                        : String.format(Locale.ROOT, "%d %d %d", entry.x, entry.y, entry.z);
                frame.panelLabelClamped(new Vec3(entry.x + 0.5, top + 0.4, entry.z + 0.5),
                        entry.name, sub, rgb, 1.0f);
            }
        }
    }

    @Override
    public JsonObject saveExtra() {
        if (entries.isEmpty()) {
            return null;
        }
        JsonObject object = new JsonObject();
        JsonArray array = new JsonArray();
        for (Entry entry : entries) {
            JsonObject item = new JsonObject();
            item.addProperty("name", entry.name);
            item.addProperty("x", entry.x);
            item.addProperty("y", entry.y);
            item.addProperty("z", entry.z);
            item.addProperty("dimension", entry.dimension);
            array.add(item);
        }
        object.add("waypoints", array);
        return object;
    }

    @Override
    public void loadExtra(JsonObject object) {
        entries.clear();
        if (object == null || !object.has("waypoints")) {
            return;
        }
        JsonArray array = object.getAsJsonArray("waypoints");
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject item = element.getAsJsonObject();
            String name = item.has("name") ? item.get("name").getAsString() : "Waypoint";
            int x = item.has("x") ? item.get("x").getAsInt() : 0;
            int y = item.has("y") ? item.get("y").getAsInt() : 64;
            int z = item.has("z") ? item.get("z").getAsInt() : 0;
            String dimension = item.has("dimension") ? item.get("dimension").getAsString() : "";
            entries.add(new Entry(name, x, y, z, dimension));
        }
    }
}
