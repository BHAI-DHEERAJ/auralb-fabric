package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Range;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Labels every mob spawner in render distance with the mob it spawns.
 *
 * <p>Spawners do not announce themselves: the block entity data arrives when the chunk does, and the
 * mob only exists as the display entity inside {@code BaseSpawner}. That display entity is asked for
 * its type, which is what the label shows — "Zombie" rather than "Spawner", so you can tell a cave
 * spider farm from a blaze farm before you walk into it.</p>
 *
 * <p>The scan is the same one the block modules use: the chunk palette is tested with
 * {@code maybeHas} so only sections that actually contain a spawner are walked, and the result is
 * cached for twenty ticks.</p>
 */
public class SpawnerNametags extends Module {

    private static final int MAX_SPAWNERS = 512;

    private record Spawner(BlockPos pos, String mob) {
    }

    private final BoolSetting infiniteRange = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting range = add(new NumberSetting("Range", 128.0, 16.0, 2048.0, 8.0, "m"));
    private final BoolSetting labels = add(new BoolSetting("Labels", true));
    private final BoolSetting distance = add(new BoolSetting("Distance", true));
    private final BoolSetting boxes = add(new BoolSetting("Boxes", true));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", false));
    private final ColorSetting boxColor = add(new ColorSetting("Box Color", 0xFF34C759));
    private final ColorSetting tracerColor = add(new ColorSetting("Tracer Color", 0xFF34C759));

    private final List<Spawner> found = new ArrayList<>();

    private int scanTicks;

    public SpawnerNametags() {
        super("SpawnerNametags", "Shows each spawner's mob over the block.", Category.RENDER);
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
        int radius = Range.chunkRadius(infiniteRange.get(), range.get());
        int centreX = mc().player.chunkPosition().x();
        int centreZ = mc().player.chunkPosition().z();

        for (int dx = -radius; dx <= radius && found.size() < MAX_SPAWNERS; dx++) {
            for (int dz = -radius; dz <= radius && found.size() < MAX_SPAWNERS; dz++) {
                LevelChunk chunk = mc().level.getChunk(centreX + dx, centreZ + dz);
                if (chunk == null) {
                    continue;
                }
                scanChunk(chunk, max);
            }
        }
    }

    private void scanChunk(LevelChunk chunk, double max) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (section == null || section.hasOnlyAir()) {
                continue;
            }
            if (!section.getStates().maybeHas(this::isSpawner)) {
                continue;
            }
            int baseY = mc().level.getSectionYFromSectionIndex(index) * 16;
            int baseX = chunk.getPos().getMinBlockX();
            int baseZ = chunk.getPos().getMinBlockZ();
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!isSpawner(state)) {
                            continue;
                        }
                        BlockPos pos = new BlockPos(baseX + x, baseY + y, baseZ + z);
                        if (mc().player.position().distanceToSqr(Vec3.atCenterOf(pos)) > max * max) {
                            continue;
                        }
                        if (found.size() >= MAX_SPAWNERS) {
                            return;
                        }
                        found.add(new Spawner(pos, mobName(pos)));
                    }
                }
            }
        }
    }

    private boolean isSpawner(BlockState state) {
        return state.getBlock() == Blocks.SPAWNER;
    }

    /** The mob the spawner holds, read from the display entity it keeps inside itself. */
    private String mobName(BlockPos pos) {
        if (mc().level == null) {
            return "Spawner";
        }
        BlockEntity entity = mc().level.getBlockEntity(pos);
        if (!(entity instanceof SpawnerBlockEntity spawner)) {
            return "Spawner";
        }
        Entity display = spawner.getSpawner().getOrCreateDisplayEntity(mc().level, pos);
        if (display == null) {
            return "Spawner";
        }
        return display.getType().getDescription().getString();
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (found.isEmpty() || mc().player == null) {
            return;
        }
        Vec3 start = frame.camera();
        for (Spawner spawner : found) {
            BlockPos pos = spawner.pos();
            AABB box = new AABB(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0).inflate(0.02);

            if (boxes.get()) {
                frame.outline(box, boxColor.getArgb(), 1.6f, true);
            }
            if (tracers.get()) {
                frame.line(start, box.getCenter(), tracerColor.getArgb(), 1.2f, true);
            }
            if (!labels.get()) {
                continue;
            }
            String text = spawner.mob();
            if (distance.get()) {
                int metres = (int) Math.round(mc().player.position().distanceTo(box.getCenter()));
                text = text + " " + metres + "m";
            }
            frame.label(new Vec3(pos.getX() + 0.5, pos.getY() + 1.35, pos.getZ() + 0.5),
                    text, boxColor.getArgb(), 1.0f, true);
        }
    }
}
