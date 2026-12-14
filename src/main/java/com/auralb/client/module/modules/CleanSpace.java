package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.RotationUtil;
import com.auralb.client.util.ToolUtil;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Clears the blocks around the player.
 *
 * <p>Every few ticks the area is scanned and sorted by distance. The nearest block inside the
 * player's reach is mined, then the next one, so the player can walk around and the space fills
 * in behind them. The preview draws an outline on every block that is still waiting to be broken.
 */
public class CleanSpace extends Module {

    /** Vanilla destroy reach, measured from the eye to the block centre. */
    private static final double REACH = 4.5;

    private static final int PREVIEW_LIMIT = 1400;

    private final NumberSetting range = add(new NumberSetting("Range", 4.0, 1.0, 8.0, 0.5, "m"));
    private final NumberSetting up = add(new NumberSetting("Up", 2.0, 0.0, 8.0, 1.0, "m"));
    private final NumberSetting down = add(new NumberSetting("Down", 1.0, 0.0, 8.0, 1.0, "m"));
    private final ModeSetting filter = add(new ModeSetting("Filter", "All",
            "All", "Plants", "Leaves", "Logs"));
    private final BoolSetting preview = add(new BoolSetting("Preview", true));
    private final BoolSetting autoTool = add(new BoolSetting("Auto Tool", true));
    private final BoolSetting rotate = add(new BoolSetting("Rotate", true));
    private final BoolSetting swing = add(new BoolSetting("Swing", true));
    private final NumberSetting delay = add(new NumberSetting("Delay", 0.0, 0.0, 200.0, 5.0, "ms"));

    private final List<BlockPos> queue = new ArrayList<>();

    private BlockPos scanCenter;
    private int scanTicks;
    private BlockPos target;
    private long nextBreak;

    public CleanSpace() {
        super("CleanSpace", "Breaks the blocks around you and previews the ones still to break.",
                Category.WORLD);
    }

    @Override
    public void onEnable() {
        queue.clear();
        target = null;
        scanCenter = null;
        scanTicks = 0;
        nextBreak = 0;
    }

    @Override
    public void onDisable() {
        queue.clear();
        target = null;
        scanCenter = null;
        nextBreak = 0;
        if (mc().gameMode != null) {
            mc().gameMode.stopDestroyBlock();
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().gui.screen() != null || mc().player.isDeadOrDying() || Freecam.isActive()) {
            stop();
            return;
        }

        refreshQueue();

        target = nextTarget();
        if (target == null) {
            mc().gameMode.stopDestroyBlock();
            return;
        }

        BlockState state = mc().level.getBlockState(target);
        Vec3 eye = mc().player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(target);
        if (rotate.get()) {
            RotationUtil.rotateTowards(RotationUtil.anglesTo(center), 30f);
        }

        long now = System.currentTimeMillis();
        if (now < nextBreak) {
            return;
        }
        nextBreak = now + delay.getLong();

        if (autoTool.get()) {
            ToolUtil.equipBestTool(mc(), state);
        }
        mc().gameMode.continueDestroyBlock(target, ToolUtil.faceToward(eye, center));
        if (swing.get()) {
            mc().player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (!preview.get() || mc().level == null || queue.isEmpty()) {
            return;
        }
        int drawn = 0;
        for (BlockPos pos : queue) {
            if (drawn++ >= PREVIEW_LIMIT) {
                break;
            }
            BlockState state = mc().level.getBlockState(pos);
            if (!isCandidate(state, pos)) {
                continue;
            }
            float[] color = previewColor(state);
            int red = (int) (color[0] * 255);
            int green = (int) (color[1] * 255);
            int blue = (int) (color[2] * 255);
            int fill = 0x30 << 24 | red << 16 | green << 8 | blue;
            int outline = 0xFF << 24 | red << 16 | green << 8 | blue;
            frame.box(new AABB(pos).deflate(0.02), fill, outline, 1.2f, true);
        }
    }

    // ---------------------------------------------------------------- scanning

    private void refreshQueue() {
        BlockPos now = mc().player.blockPosition();
        scanTicks++;
        boolean moved = scanCenter == null || scanCenter.distSqr(now) > 4.0;
        if (!moved && scanTicks < 20) {
            return;
        }
        scanCenter = now.immutable();
        scanTicks = 0;
        buildQueue(now);
    }

    private void buildQueue(BlockPos center) {
        queue.clear();
        int r = (int) Math.ceil(range.get());
        int top = (int) Math.ceil(up.get());
        int bottom = (int) Math.ceil(down.get());

        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-r, -bottom, -r), center.offset(r, top, r))) {
            BlockPos immutable = pos.immutable();
            if (!mc().level.isLoaded(immutable)) {
                continue;
            }
            if (!insideArea(immutable, center)) {
                continue;
            }
            if (!isCandidate(mc().level.getBlockState(immutable), immutable)) {
                continue;
            }
            queue.add(immutable);
        }

        final BlockPos player = center;
        queue.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(player)));
    }

    private boolean insideArea(BlockPos pos, BlockPos center) {
        int dx = pos.getX() - center.getX();
        int dz = pos.getZ() - center.getZ();
        if (dx * dx + dz * dz > range.get() * range.get()) {
            return false;
        }
        int dy = pos.getY() - center.getY();
        return dy <= up.get() && dy >= -down.get();
    }

    private boolean isCandidate(BlockState state, BlockPos pos) {
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getDestroySpeed(mc().level, pos) < 0.0f) {
            return false;
        }
        return allowed(state);
    }

    private boolean allowed(BlockState state) {
        if (filter.is("All")) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (filter.is("Leaves")) {
            return path.endsWith("_leaves");
        }
        if (filter.is("Logs")) {
            return state.is(BlockTags.LOGS, s -> true)
                    || path.endsWith("_log") || path.endsWith("_wood")
                    || path.endsWith("_stem") || path.endsWith("_hyphae");
        }
        return state.is(BlockTags.REPLACEABLE_BY_TREES, s -> true)
                || path.endsWith("_sapling")
                || path.endsWith("_flower")
                || path.endsWith("_fern")
                || path.endsWith("_bush")
                || path.endsWith("_vine")
                || path.endsWith("_leaves")
                || path.contains("grass")
                || path.equals("snow")
                || path.startsWith("tall_");
    }

    // ---------------------------------------------------------------- breaking

    private BlockPos nextTarget() {
        if (mc().player == null) {
            return null;
        }
        Vec3 eye = mc().player.getEyePosition();
        for (BlockPos pos : queue) {
            BlockState state = mc().level.getBlockState(pos);
            if (!isCandidate(state, pos)) {
                continue;
            }
            if (eye.distanceTo(Vec3.atCenterOf(pos)) > REACH) {
                continue;
            }
            return pos;
        }
        return null;
    }

    private void stop() {
        target = null;
        queue.clear();
        scanCenter = null;
        if (mc().gameMode != null) {
            mc().gameMode.stopDestroyBlock();
        }
    }

    private float[] previewColor(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().toLowerCase(Locale.ROOT);
        if (path.contains("leaves")) {
            return new float[]{0.42f, 0.95f, 0.49f};
        }
        if (path.contains("log") || path.contains("wood") || path.contains("stem")) {
            return new float[]{0.86f, 0.68f, 0.42f};
        }
        if (path.contains("grass") || path.contains("fern") || path.contains("flower")
                || path.contains("bush")) {
            return new float[]{0.55f, 0.86f, 0.36f};
        }
        return new float[]{0.80f, 0.84f, 0.90f};
    }
}
