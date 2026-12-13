package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.command.CommandManager;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

/**
 * Finds the nearest ore of one kind, walks and mines to it with the Baritone walker, picks the
 * drops up, then looks for the next one.
 *
 * <p>The scan is incremental: a slice of the search box is checked every tick, so a radius of 48
 * blocks does not stall the game. The walker does the travelling and the digging; this module
 * only starts the goal, mines the last block from close range, and waits for the drops.
 */
public class AutoOre extends Module {

    private enum State {
        SCAN, PATH, MINE, COLLECT
    }

    private final ModeSetting ore = add(new ModeSetting("Ore", "Diamond",
            "Diamond", "Emerald", "Gold", "Iron", "Redstone", "Lapis", "Coal", "Copper",
            "Quartz", "Ancient Debris", "Any Ore"));
    private final NumberSetting range = add(new NumberSetting("Range", 48.0, 8.0, 96.0, 1.0, "m"));
    private final BoolSetting collect = add(new BoolSetting("Collect Drops", true));
    private final BoolSetting autoTool = add(new BoolSetting("Auto Tool", true));
    private final BoolSetting highlight = add(new BoolSetting("Highlight", true));

    private final Set<BlockPos> ignored = new HashSet<>();

    private State state = State.SCAN;
    private Iterator<BlockPos> scan;
    private BlockPos scanBest;
    private double scanBestDistance = Double.MAX_VALUE;
    private BlockPos target;
    private int stateTicks;

    public AutoOre() {
        super("AutoOre", "Mines the nearest chosen ore, collects it, then finds the next.",
                Category.WORLD);
    }

    @Override
    public void onEnable() {
        reset();
    }

    @Override
    public void onDisable() {
        reset();
        if (mc().gameMode != null) {
            mc().gameMode.stopDestroyBlock();
        }
    }

    private void reset() {
        state = State.SCAN;
        scan = null;
        scanBest = null;
        scanBestDistance = Double.MAX_VALUE;
        target = null;
        stateTicks = 0;
        ignored.clear();
        Baritone baritone = baritone();
        if (baritone != null) {
            baritone.setGoal(null);
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().gui.screen() != null || mc().player.isDeadOrDying() || Freecam.isActive()) {
            if (mc().gameMode != null) {
                mc().gameMode.stopDestroyBlock();
            }
            return;
        }
        stateTicks++;
        switch (state) {
            case SCAN -> tickScan();
            case PATH -> tickPath();
            case MINE -> tickMine();
            case COLLECT -> tickCollect();
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (!highlight.get() || target == null || mc().level == null) {
            return;
        }
        BlockState state = mc().level.getBlockState(target);
        if (state.isAir()) {
            return;
        }
        frame.outline(state.getShape(mc().level, target).bounds().move(target), 0xFF57E0FF, 2.0f, true);
    }

    // ---------------------------------------------------------------- search

    private void tickScan() {
        if (scan == null) {
            int r = range.getInt();
            BlockPos center = mc().player.blockPosition();
            scan = BlockPos.betweenClosed(
                    center.offset(-r, -32, -r), center.offset(r, 24, r)).iterator();
            scanBest = null;
            scanBestDistance = Double.MAX_VALUE;
        }

        int budget = 8192;
        while (budget-- > 0 && scan.hasNext()) {
            BlockPos pos = scan.next();
            if (!mc().level.isLoaded(pos)) {
                continue;
            }
            BlockPos immutable = pos.immutable();
            if (ignored.contains(immutable)) {
                continue;
            }
            if (!isTarget(mc().level.getBlockState(immutable))) {
                continue;
            }
            double distance = immutable.distSqr(mc().player.blockPosition());
            if (distance < scanBestDistance) {
                scanBestDistance = distance;
                scanBest = immutable;
            }
        }

        if (scan.hasNext()) {
            return;
        }

        scan = null;
        BlockPos best = scanBest;
        scanBest = null;
        if (best == null) {
            CommandManager.reply("No " + ore.get() + " within " + range.getInt() + " blocks");
            setEnabled(false);
            return;
        }
        target = best;
        state = State.PATH;
        stateTicks = 0;
    }

    private boolean isTarget(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        if (ore.is("Any Ore")) {
            return state.is(BlockTags.ORES, s -> true);
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (ore.is("Ancient Debris")) {
            return path.equals("ancient_debris");
        }
        String name = ore.get().toLowerCase(Locale.ROOT).replace(' ', '_') + "_ore";
        return path.equals(name)
                || path.equals("deepslate_" + name)
                || path.equals("nether_" + name);
    }

    // ---------------------------------------------------------------- travel

    private void tickPath() {
        if (target == null || mc().level.getBlockState(target).isAir()) {
            startCollecting();
            return;
        }
        Baritone baritone = baritone();
        double distance = mc().player.getEyePosition().distanceTo(Vec3.atCenterOf(target));
        if (distance <= 4.2) {
            if (baritone != null) {
                baritone.setGoal(null);
            }
            state = State.MINE;
            stateTicks = 0;
            return;
        }
        if (baritone == null) {
            state = State.MINE;
            return;
        }
        if (!target.equals(baritone.getGoal())) {
            baritone.setGoal(target);
        }
        if (stateTicks > 30 * 20) {
            // No progress in half a minute: forget this block and look again.
            ignored.add(target.immutable());
            target = null;
            state = State.SCAN;
            stateTicks = 0;
            scan = null;
            baritone.setGoal(null);
        }
    }

    // ---------------------------------------------------------------- mining

    private void tickMine() {
        if (target == null) {
            state = State.SCAN;
            return;
        }
        BlockState blockState = mc().level.getBlockState(target);
        if (blockState.isAir()) {
            startCollecting();
            return;
        }
        Vec3 eye = mc().player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(target);
        if (eye.distanceTo(center) > 5.0) {
            state = State.PATH;
            stateTicks = 0;
            return;
        }

        RotationUtil.rotateTowards(RotationUtil.anglesTo(center), 30f);
        if (autoTool.get()) {
            ToolUtil.equipBestTool(mc(), blockState);
        }
        mc().gameMode.continueDestroyBlock(target, ToolUtil.faceToward(eye, center));
        mc().player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
    }

    // ---------------------------------------------------------------- pickup

    private void startCollecting() {
        BlockPos mined = target;
        if (!collect.get() || mined == null) {
            finishTarget();
            return;
        }
        state = State.COLLECT;
        stateTicks = 0;
        Baritone baritone = baritone();
        if (baritone != null) {
            // Walk onto the drop spot so the server hands the items over.
            baritone.setGoal(mined);
        }
    }

    private void tickCollect() {
        if (stateTicks > 20 * 12 || !hasDropsNear()) {
            finishTarget();
        }
    }

    private boolean hasDropsNear() {
        if (target == null || mc().level == null) {
            return false;
        }
        AABB box = new AABB(target).inflate(8.0);
        return !mc().level.getEntitiesOfClass(ItemEntity.class, box).isEmpty();
    }

    private void finishTarget() {
        if (target != null) {
            ignored.add(target.immutable());
        }
        Baritone baritone = baritone();
        if (baritone != null) {
            baritone.setGoal(null);
        }
        target = null;
        state = State.SCAN;
        stateTicks = 0;
        scan = null;
        if (ignored.size() > 4096) {
            ignored.clear();
        }
    }

    private Baritone baritone() {
        AuraLB client = AuraLB.get();
        if (client == null) {
            return null;
        }
        return client.getModuleManager().get(Baritone.class);
    }
}
