package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Range;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds nether chunk sections that are hiding ancient debris.
 *
 * <p>The nether is solid rock at debris depth. A section in that band that arrives as nothing but
 * air was not really empty when it was generated — a server running anti-xray sends a placeholder
 * palette and only replaces the blocks you would have seen. Those placeholders are the tell, and
 * they are exactly where an ore is sitting.</p>
 *
 * <p>The module boxes the whole 16×16 section rather than guessing a block, because the point of the
 * placeholder is that the real block was never sent. Sections are cached for twenty ticks and capped
 * so a long flight through the nether cannot build an unbounded list.</p>
 */
public class NetheriteFinder extends Module {

    private static final int MAX_SECTIONS = 256;

    /** Ancient debris only generates between these heights; nothing above or below is worth a box. */
    private static final int MIN_Y = 8;
    private static final int MAX_Y = 22;

    private final BoolSetting infiniteRange = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting range = add(new NumberSetting("Range", 128.0, 32.0, 2048.0, 16.0, "m"));
    private final BoolSetting tracers = add(new BoolSetting("Chunk Tracers", true));
    private final BoolSetting onlyNether = add(new BoolSetting("Only In Nether", true));
    private final ColorSetting nearColor = add(new ColorSetting("Near Color", 0xFF4FC3F7));
    private final ColorSetting farColor = add(new ColorSetting("Far Color", 0xFF2F6B8F));
    private final NumberSetting fadeDistance = add(new NumberSetting("Fade Distance", 192.0, 32.0, 2048.0, 16.0, "m"));

    private final List<BlockPos> sections = new ArrayList<>();

    private int scanTicks;

    public NetheriteFinder() {
        super("NetheriteFinder", "Boxes nether chunk sections hiding ancient debris.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        sections.clear();
        scanTicks = 0;
    }

    @Override
    public void onDisable() {
        sections.clear();
    }

    @Override
    public void onTick() {
        if (mc().level == null || mc().player == null) {
            sections.clear();
            return;
        }
        if (onlyNether.get() && mc().level.dimension() != Level.NETHER) {
            sections.clear();
            return;
        }
        if (--scanTicks > 0) {
            return;
        }
        scanTicks = 20;
        scan();
    }

    private void scan() {
        sections.clear();
        double max = Range.max(infiniteRange.get(), range.get());
        int radius = Range.chunkRadius(infiniteRange.get(), range.get());
        int centreX = mc().player.chunkPosition().x();
        int centreZ = mc().player.chunkPosition().z();

        for (int dx = -radius; dx <= radius && sections.size() < MAX_SECTIONS; dx++) {
            for (int dz = -radius; dz <= radius && sections.size() < MAX_SECTIONS; dz++) {
                LevelChunk chunk = mc().level.getChunk(centreX + dx, centreZ + dz);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] all = chunk.getSections();
                for (int index = 0; index < all.length; index++) {
                    LevelChunkSection section = all[index];
                    if (section == null) {
                        continue;
                    }
                    int baseY = mc().level.getSectionYFromSectionIndex(index) * 16;
                    if (baseY + 15 < MIN_Y || baseY > MAX_Y) {
                        continue;
                    }
                    if (!section.hasOnlyAir()) {
                        continue;
                    }
                    BlockPos corner = new BlockPos(chunk.getPos().getMinBlockX(), baseY,
                            chunk.getPos().getMinBlockZ());
                    if (mc().player.position().distanceToSqr(Vec3.atCenterOf(corner)) > max * max) {
                        continue;
                    }
                    sections.add(corner);
                    if (sections.size() >= MAX_SECTIONS) {
                        return;
                    }
                }
            }
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (sections.isEmpty() || mc().player == null) {
            return;
        }
        Vec3 start = frame.camera();
        double fade = Math.max(1.0, fadeDistance.get());

        for (BlockPos corner : sections) {
            AABB box = new AABB(corner.getX(), corner.getY(), corner.getZ(),
                    corner.getX() + 16.0, corner.getY() + 16.0, corner.getZ() + 16.0);
            double distance = start.distanceTo(box.getCenter());
            int colour = distance >= fade ? farColor.getArgb() : nearColor.getArgb();

            frame.outline(box, colour, 1.4f, true);
            if (tracers.get()) {
                frame.line(start, box.getCenter(), colour, 1.0f, true);
            }
        }
    }

    /** Number of suspicious sections currently boxed, for a HUD readout later. */
    public int count() {
        return sections.size();
    }
}
