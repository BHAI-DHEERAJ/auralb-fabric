package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Range;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds amethyst geodes.
 *
 * <p>Anti-xray hides ore blocks, but it hides them by replacing a block the client is not supposed
 * to see with a placeholder. Amethyst is special: the whole geode generates together, so finding any
 * part of it — a bud, a finished cluster, budding amethyst — gives away the rest of the structure.
 * The module boxes every piece it finds and labels the chunk, which is enough to work out where the
 * geode centre is and how deep it sits.</p>
 *
 * <p>{@code Hide Buds} drops the small stages and shows only clusters and budding blocks, which is
 * what you actually mine. The palette pre-filter means only sections that contain amethyst are
 * walked at all.</p>
 */
public class AmethystBypass extends Module {

    private static final int MAX_BLOCKS = 2048;

    private record Geode(BlockPos pos, boolean budding) {
    }

    private final BoolSetting infiniteRange = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting range = add(new NumberSetting("Range", 128.0, 16.0, 2048.0, 16.0, "m"));
    private final BoolSetting hideBuds = add(new BoolSetting("Hide Buds", false));
    private final BoolSetting labels = add(new BoolSetting("Chunk Labels", true));
    private final ColorSetting budColor = add(new ColorSetting("Bud Color", 0xFFAF52DE));
    private final ColorSetting buddingColor = add(new ColorSetting("Budding Color", 0xFFFF2D95));

    private final List<Geode> found = new ArrayList<>();

    private int scanTicks;

    public AmethystBypass() {
        super("AmethystBypass", "Boxes amethyst geodes and labels the chunk they sit in.",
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

        for (int dx = -radius; dx <= radius && found.size() < MAX_BLOCKS; dx++) {
            for (int dz = -radius; dz <= radius && found.size() < MAX_BLOCKS; dz++) {
                LevelChunk chunk = mc().level.getChunk(centreX + dx, centreZ + dz);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int index = 0; index < sections.length; index++) {
                    LevelChunkSection section = sections[index];
                    if (section == null || section.hasOnlyAir()) {
                        continue;
                    }
                    if (!section.getStates().maybeHas(AmethystBypass::isAmethyst)) {
                        continue;
                    }
                    int baseY = mc().level.getSectionYFromSectionIndex(index) * 16;
                    int baseX = chunk.getPos().getMinBlockX();
                    int baseZ = chunk.getPos().getMinBlockZ();
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                BlockState state = section.getBlockState(x, y, z);
                                if (!isAmethyst(state)) {
                                    continue;
                                }
                                boolean budding = state.getBlock() == Blocks.BUDDING_AMETHYST;
                                if (!budding && hideBuds.get() && state.getBlock() != Blocks.AMETHYST_CLUSTER) {
                                    continue;
                                }
                                double wx = baseX + x;
                                double wy = baseY + y;
                                double wz = baseZ + z;
                                if (eye.distanceToSqr(wx, wy, wz) > maxSqr) {
                                    continue;
                                }
                                if (found.size() >= MAX_BLOCKS) {
                                    return;
                                }
                                found.add(new Geode(new BlockPos((int) wx, (int) wy, (int) wz), budding));
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isAmethyst(BlockState state) {
        return state.getBlock() == Blocks.BUDDING_AMETHYST
                || state.getBlock() == Blocks.AMETHYST_CLUSTER
                || state.getBlock() == Blocks.LARGE_AMETHYST_BUD
                || state.getBlock() == Blocks.MEDIUM_AMETHYST_BUD
                || state.getBlock() == Blocks.SMALL_AMETHYST_BUD;
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (found.isEmpty()) {
            return;
        }
        Vec3 start = frame.camera();
        for (Geode geode : found) {
            BlockPos pos = geode.pos();
            AABB box = new AABB(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0);
            int colour = geode.budding() ? buddingColor.getArgb() : budColor.getArgb();
            frame.outline(box, colour, 1.4f, true);
            if (labels.get() && geode.budding()) {
                int metres = (int) Math.round(start.distanceTo(box.getCenter()));
                frame.label(new Vec3(pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5),
                        "Budding " + metres + "m", colour, 1.0f, true);
            }
        }
    }
}
