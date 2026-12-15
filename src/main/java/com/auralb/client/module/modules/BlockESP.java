package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.Entities;
import com.auralb.client.util.WorldRender;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Highlights configured blocks and storage minecarts.
 *
 * <p>Every tracked block owns its own ESP/tracer colours, opacities and toggles. Chunks are scanned
 * with their palette ({@code maybeHas}) first, so only sections that actually contain a tracked
 * block are walked block by block.</p>
 */
public class BlockESP extends Module {

    private static final int MAX_BOXES = 12000;

    /** One tracked block (or minecart) with its own independent settings. */
    public static final class Entry {

        public final String name;
        public final Block block;
        public final Predicate<Entity> entityMatcher;
        public final int defaultColor;

        public boolean enabled = true;
        public int espColor;
        public int tracerColor;
        public double fillOpacity = 0.22;
        public double strokeOpacity = 0.95;
        public double thickness = 1.6;
        public boolean fill = true;
        public boolean outline = true;
        public boolean tracer = true;
        public boolean expanded;

        Entry(String name, Block block, Predicate<Entity> entityMatcher, int color) {
            this.name = name;
            this.block = block;
            this.entityMatcher = entityMatcher;
            this.defaultColor = color;
            this.espColor = color;
            this.tracerColor = color;
        }

        public void reset() {
            enabled = true;
            espColor = defaultColor;
            tracerColor = defaultColor;
            fillOpacity = 0.22;
            strokeOpacity = 0.95;
            thickness = 1.6;
            fill = true;
            outline = true;
            tracer = true;
        }

        public String key() {
            return name;
        }

        JsonObject toJson() {
            JsonObject object = new JsonObject();
            object.addProperty("enabled", enabled);
            object.addProperty("espColor", espColor);
            object.addProperty("tracerColor", tracerColor);
            object.addProperty("fillOpacity", fillOpacity);
            object.addProperty("strokeOpacity", strokeOpacity);
            object.addProperty("thickness", thickness);
            object.addProperty("fill", fill);
            object.addProperty("outline", outline);
            object.addProperty("tracer", tracer);
            return object;
        }

        void fromJson(JsonObject object) {
            if (object.has("enabled")) {
                enabled = object.get("enabled").getAsBoolean();
            }
            if (object.has("espColor")) {
                espColor = object.get("espColor").getAsInt();
            }
            if (object.has("tracerColor")) {
                tracerColor = object.get("tracerColor").getAsInt();
            }
            if (object.has("fillOpacity")) {
                fillOpacity = clamp01(object.get("fillOpacity").getAsDouble());
            }
            if (object.has("strokeOpacity")) {
                strokeOpacity = clamp01(object.get("strokeOpacity").getAsDouble());
            }
            if (object.has("thickness")) {
                thickness = Math.max(0.5, Math.min(4.0, object.get("thickness").getAsDouble()));
            }
            if (object.has("fill")) {
                fill = object.get("fill").getAsBoolean();
            }
            if (object.has("outline")) {
                outline = object.get("outline").getAsBoolean();
            }
            if (object.has("tracer")) {
                tracer = object.get("tracer").getAsBoolean();
            }
        }

        private static double clamp01(double value) {
            return Math.max(0.0, Math.min(1.0, value));
        }
    }

    private record Found(AABB box, Entry entry) {
    }

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 96.0, 16.0, 2048.0, 1.0, "m"));
    private final BoolSetting renderDistance = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting tracerWidth = add(new NumberSetting("Tracer Width", 1.2, 0.5, 3.0, 0.1));
    private final BoolSetting throughWalls = add(new BoolSetting("Through Walls", true));
    private final BoolSetting globalFill = add(new BoolSetting("Fill", true));
    private final BoolSetting globalOutline = add(new BoolSetting("Outline", true));
    private final BoolSetting globalTracers = add(new BoolSetting("Tracers", true));

    private final List<Entry> entries = new ArrayList<>();
    private final List<Found> found = new ArrayList<>();

    private int scanTicks;
    private Vec3 lastScanPos;

    public BlockESP() {
        super("BlockESP", "Per-block ESP boxes and tracers with individual colours and opacities.", Category.RENDER);
        registerDefaults();
    }

    private void registerDefaults() {
        // Every entry keeps its own colour, opacities, thickness and toggles.
        add("Redstone Block", Blocks.REDSTONE_BLOCK, 0xFFFF2400);
        add("Redstone Repeater", Blocks.REPEATER, 0xFFFFD700);
        add("Redstone Comparator", Blocks.COMPARATOR, 0xFF32CD32);
        add("Observer", Blocks.OBSERVER, 0xFF4169E1);
        add("Piston", Blocks.PISTON, 0xFF8B4513);
        add("Sticky Piston", Blocks.STICKY_PISTON, 0xFF50C878);
        add("Slime Block", Blocks.SLIME_BLOCK, 0xFF7FFF00);
        add("Honey Block", Blocks.HONEY_BLOCK, 0xFFE6A817);
        add("Target Block", Blocks.TARGET, 0xFFFF69B4);
        add("Trapped Chest", Blocks.TRAPPED_CHEST, 0xFF40E0D0);
        add("Daylight Detector", Blocks.DAYLIGHT_DETECTOR, 0xFFFFDB58);
        add("Lightning Rod", Blocks.LIGHTNING_ROD.weathering().unaffected(), 0xFF4B0082);
        add("Redstone Lamp", Blocks.REDSTONE_LAMP, 0xFFFFFDD0);
        add("Note Block", Blocks.NOTE_BLOCK, 0xFFFF00FF);
        add("Calibrated Sculk Sensor", Blocks.CALIBRATED_SCULK_SENSOR, 0xFF7FFFD4);
        add("Crafter", Blocks.CRAFTER, 0xFFF28500);
        add("Chest", Blocks.CHEST, 0xFF7B3F00);
        add("Barrel", Blocks.BARREL, 0xFFCD7F32);
        add("Ender Chest", Blocks.ENDER_CHEST, 0xFF9966CC);
        add("Shulker Box", Blocks.SHULKER_BOX, 0xFFFF00FF);
        add("Hopper", Blocks.HOPPER, 0xFF2A3439);
        add("Dropper", Blocks.DROPPER, 0xFF8A9A5B);
        add("Dispenser", Blocks.DISPENSER, 0xFF007FFF);

        entries.add(new Entry("Hopper Minecart", null, MinecartHopper.class::isInstance, 0xFF0047AB));
        entries.add(new Entry("Chest Minecart", null, MinecartChest.class::isInstance, 0xFFF4C430));
        entries.add(new Entry("Furnace Minecart", null, MinecartFurnace.class::isInstance, 0xFF800020));
    }

    private void add(String name, Block block, int color) {
        entries.add(new Entry(name, block, null, color));
    }

    public List<Entry> getEntries() {
        return entries;
    }

    public Entry entry(String name) {
        for (Entry entry : entries) {
            if (entry.name.equals(name)) {
                return entry;
            }
        }
        return null;
    }

    public void enableAll(boolean state) {
        for (Entry entry : entries) {
            entry.enabled = state;
        }
        com.auralb.client.AuraLB.markDirty();
    }

    public void resetAll() {
        for (Entry entry : entries) {
            entry.reset();
        }
        com.auralb.client.AuraLB.markDirty();
    }

    @Override
    public void onEnable() {
        found.clear();
        scanTicks = 0;
        lastScanPos = null;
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
        if (mc().level == null || mc().player == null) {
            return;
        }
        double max = com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get());
        double maxSqr = max * max;
        Vec3 eye = mc().player.position();

        int radius = com.auralb.client.util.Range.chunkRadius(renderDistance.get(), maxDistance.get());
        int centerX = mc().player.chunkPosition().x();
        int centerZ = mc().player.chunkPosition().z();

        for (int dx = -radius; dx <= radius && found.size() < MAX_BOXES; dx++) {
            for (int dz = -radius; dz <= radius && found.size() < MAX_BOXES; dz++) {
                LevelChunk chunk = mc().level.getChunk(centerX + dx, centerZ + dz);
                if (chunk == null) {
                    continue;
                }
                scanChunk(chunk, eye, maxSqr);
            }
        }

        for (Entity entity : Entities.all()) {
            if (found.size() >= MAX_BOXES) {
                break;
            }
            if (!entity.isAlive() || entity == mc().player) {
                continue;
            }
            for (Entry entry : entries) {
                if (entry.entityMatcher == null || !entry.enabled || !entry.entityMatcher.test(entity)) {
                    continue;
                }
                if (entity.position().distanceToSqr(eye) > maxSqr) {
                    continue;
                }
                found.add(new Found(entity.getBoundingBox().inflate(0.05), entry));
                break;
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
            if (!section.getStates().maybeHas(this::trackedBlock)) {
                continue;
            }
            int baseY = mc().level.getSectionYFromSectionIndex(index) * 16;
            int baseX = chunk.getPos().getMinBlockX();
            int baseZ = chunk.getPos().getMinBlockZ();
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        Entry entry = entry(state.getBlock());
                        if (entry == null || !entry.enabled) {
                            continue;
                        }
                        double worldX = baseX + x;
                        double worldZ = baseZ + z;
                        if (distanceSqr(origin, worldX, baseY + y, worldZ) > maxSqr) {
                            continue;
                        }
                        if (found.size() >= MAX_BOXES) {
                            return;
                        }
                        found.add(new Found(new AABB(worldX, baseY + y, worldZ,
                                worldX + 1.0, baseY + y + 1.0, worldZ + 1.0), entry));
                    }
                }
            }
        }
    }

    private static double distanceSqr(Vec3 origin, double x, double y, double z) {
        double dx = origin.x - x;
        double dy = origin.y - y;
        double dz = origin.z - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private boolean trackedBlock(BlockState state) {
        return entry(state.getBlock()) != null;
    }

    private Entry entry(Block block) {
        for (Entry entry : entries) {
            if (entry.block == block) {
                return entry;
            }
        }
        return null;
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (found.isEmpty()) {
            return;
        }
        boolean xray = throughWalls.get();
        double tracerRange = com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get());
        Vec3 camera = frame.camera();
        Vec3 start = camera.add(Vec3.directionFromRotation(mc().player.getXRot(), mc().player.getYRot()).scale(0.6));

        for (Found box : found) {
            Entry entry = box.entry();
            AABB bounds = box.box().contract(0.01, 0.01, 0.01);
            if (entry.outline && globalOutline.get()) {
                frame.outline(bounds, ColorUtil.withAlpha(entry.espColor, (float) entry.strokeOpacity),
                        (float) entry.thickness, xray);
            }
            if (entry.fill && globalFill.get()) {
                frame.fill(bounds, ColorUtil.withAlpha(entry.espColor, (float) entry.fillOpacity), xray);
            }
            if (entry.tracer && globalTracers.get()
                    && start.distanceToSqr(bounds.getCenter()) <= tracerRange * tracerRange) {
                frame.line(start, bounds.getCenter(),
                        ColorUtil.withAlpha(entry.tracerColor, (float) entry.strokeOpacity),
                        tracerWidth.getFloat(), false);
            }
        }
    }

    @Override
    public JsonObject saveExtra() {
        JsonObject object = new JsonObject();
        JsonArray array = new JsonArray();
        for (Entry entry : entries) {
            JsonObject value = entry.toJson();
            value.addProperty("name", entry.name);
            array.add(value);
        }
        object.add("blocks", array);
        return object;
    }

    @Override
    public void loadExtra(JsonObject object) {
        if (object == null || !object.has("blocks")) {
            return;
        }
        for (JsonElement element : object.getAsJsonArray("blocks")) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject value = element.getAsJsonObject();
            if (!value.has("name")) {
                continue;
            }
            Entry entry = entry(value.get("name").getAsString());
            if (entry != null) {
                entry.fromJson(value);
            }
        }
    }
}
