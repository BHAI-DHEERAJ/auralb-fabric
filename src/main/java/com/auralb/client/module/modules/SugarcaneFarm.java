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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * Random-teleport sugar cane farm.
 *
 * <p>The loop is: send the server's RTP command, wait until the player actually moves, scan the
 * area around the landing spot for sugar cane, walk to each plant with the Baritone walker, break
 * the bottom block so the whole column drops, pick the drops up, then start over. When the scan
 * finds nothing it teleports again, which is what makes it cover more of the world over time.
 *
 * <p>The scan is incremental so a radius of 64 blocks does not freeze the game, and a trunk of
 * cane is only taken from its lowest block, because that is the block that drops the whole plant.
 */
public class SugarcaneFarm extends Module {

    private enum State {
        RTP, SCAN, PATH, MINE, COLLECT
    }

    private static final double REACH = 4.4;

    private final ModeSetting command = add(new ModeSetting("RTP Command", "/rtp overworld",
            "/rtp overworld", "/rtp", "/rtp world", "/wild"));
    private final NumberSetting range = add(new NumberSetting("Scan Range", 48.0, 16.0, 96.0, 1.0, "m"));
    private final NumberSetting rtpTimeout = add(new NumberSetting("RTP Timeout", 10.0, 2.0, 60.0, 1.0, "s"));
    private final BoolSetting loop = add(new BoolSetting("Loop RTP", true));
    private final BoolSetting collect = add(new BoolSetting("Collect Drops", true));
    private final BoolSetting highlight = add(new BoolSetting("Highlight", true));

    private final Set<BlockPos> ignored = new HashSet<>();

    private State state = State.RTP;
    private int stateTicks;
    private int warmup;

    private Vec3 rtpStart;
    private boolean rtpSent;
    private int rtpTicks;
    private int noLanding;

    private Iterator<BlockPos> scan;
    private BlockPos scanBest;
    private double scanBestDistance = Double.MAX_VALUE;
    private BlockPos target;
    private BlockPos minedPos;

    private double lastDistance = Double.MAX_VALUE;
    private int stuckTicks;

    public SugarcaneFarm() {
        super("SugarcaneFarm", "Teleports with /rtp, finds sugar cane, mines it, picks it up, repeats.",
                Category.WORLD);
    }

    @Override
    public void onEnable() {
        reset();
        state = State.RTP;
    }

    @Override
    public void onDisable() {
        reset();
        if (mc().gameMode != null) {
            mc().gameMode.stopDestroyBlock();
        }
    }

    private void reset() {
        state = State.RTP;
        stateTicks = 0;
        warmup = 0;
        rtpStart = null;
        rtpSent = false;
        rtpTicks = 0;
        noLanding = 0;
        scan = null;
        scanBest = null;
        scanBestDistance = Double.MAX_VALUE;
        target = null;
        minedPos = null;
        lastDistance = Double.MAX_VALUE;
        stuckTicks = 0;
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
            case RTP -> tickRtp();
            case SCAN -> tickScan();
            case PATH -> tickPath();
            case MINE -> tickMine();
            case COLLECT -> tickCollect();
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (!highlight.get() || mc().level == null) {
            return;
        }
        if (target != null) {
            frame.box(new AABB(target).inflate(0.03), 0x3354E38B, 0xFF54E38B, 1.6f, true);
        }
    }

    // ---------------------------------------------------------------- teleport

    private void tickRtp() {
        if (!rtpSent) {
            rtpStart = mc().player.position();
            rtpTicks = 0;
            rtpSent = true;
            stopWalking();
            String name = command.get();
            if (name.startsWith("/")) {
                name = name.substring(1);
            }
            if (mc().getConnection() != null) {
                mc().getConnection().sendCommand(name);
            }
            CommandManager.reply("RTP: /" + name);
            return;
        }

        rtpTicks++;
        // A teleport moves the player much further than one step.
        if (mc().player.position().distanceToSqr(rtpStart) > 1024.0) {
            noLanding = 0;
            CommandManager.reply("Landed, looking for sugar cane");
            enterScan(20);
            return;
        }
        if (rtpTicks > rtpTimeout.get() * 20) {
            noLanding++;
            if (noLanding >= 3) {
                CommandManager.reply("RTP does not move you: check the command or turn Loop RTP off");
                setEnabled(false);
                return;
            }
            CommandManager.reply("No teleport, scanning here");
            enterScan(0);
        }
    }

    private void enterScan(int waitTicks) {
        state = State.SCAN;
        stateTicks = 0;
        warmup = waitTicks;
        scan = null;
        scanBest = null;
        scanBestDistance = Double.MAX_VALUE;
        rtpSent = false;
        rtpTicks = 0;
        target = null;
        minedPos = null;
        stuckTicks = 0;
        lastDistance = Double.MAX_VALUE;
    }

    // ---------------------------------------------------------------- search

    private void tickScan() {
        if (warmup > 0) {
            warmup--;
            return;
        }
        if (scan == null) {
            int r = range.getInt();
            BlockPos center = mc().player.blockPosition();
            scan = BlockPos.betweenClosed(
                    center.offset(-r, -16, -r), center.offset(r, 32, r)).iterator();
            scanBest = null;
            scanBestDistance = Double.MAX_VALUE;
        }

        int budget = 12000;
        while (budget-- > 0 && scan.hasNext()) {
            BlockPos pos = scan.next();
            if (!mc().level.isLoaded(pos)) {
                continue;
            }
            BlockPos immutable = pos.immutable();
            if (ignored.contains(immutable)) {
                continue;
            }
            if (!isCaneBottom(immutable)) {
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
            nothingLeft();
            return;
        }
        target = best;
        state = State.PATH;
        stateTicks = 0;
        stuckTicks = 0;
        lastDistance = Double.MAX_VALUE;
    }

    private void nothingLeft() {
        stopWalking();
        if (loop.get()) {
            state = State.RTP;
            stateTicks = 0;
            rtpSent = false;
            return;
        }
        CommandManager.reply("No sugar cane within " + range.getInt() + " blocks");
        setEnabled(false);
    }

    private boolean isCaneBottom(BlockPos pos) {
        if (!mc().level.isLoaded(pos)) {
            return false;
        }
        BlockState state = mc().level.getBlockState(pos);
        if (!state.is(Blocks.SUGAR_CANE)) {
            return false;
        }
        return !mc().level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE);
    }

    // ---------------------------------------------------------------- travel

    private void tickPath() {
        if (target == null) {
            enterScan(0);
            return;
        }
        if (!isCaneBottom(target) && !mc().level.getBlockState(target).is(Blocks.SUGAR_CANE)) {
            // Someone broke it first, or it is gone from view.
            ignoreTarget();
            return;
        }

        Baritone baritone = baritone();
        Vec3 center = Vec3.atCenterOf(target);
        double distance = mc().player.getEyePosition().distanceTo(center);
        if (distance <= REACH) {
            stopWalking();
            state = State.MINE;
            stateTicks = 0;
            return;
        }

        if (baritone != null && !target.equals(baritone.getGoal())) {
            baritone.setGoal(target);
        }

        // No progress for two seconds means this plant is not reachable: skip it.
        if (distance >= lastDistance - 0.05) {
            stuckTicks++;
            if (stuckTicks > 40) {
                ignoreTarget();
                return;
            }
        } else {
            stuckTicks = 0;
            lastDistance = distance;
        }

        if (stateTicks > 20 * 60) {
            ignoreTarget();
        }
    }

    // ---------------------------------------------------------------- mining

    private void tickMine() {
        if (target == null) {
            enterScan(0);
            return;
        }
        BlockState blockState = mc().level.getBlockState(target);
        if (!blockState.is(Blocks.SUGAR_CANE)) {
            startCollecting();
            return;
        }
        Vec3 eye = mc().player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(target);
        if (eye.distanceTo(center) > REACH) {
            state = State.PATH;
            stateTicks = 0;
            return;
        }

        RotationUtil.rotateTowards(RotationUtil.anglesTo(center), 30f);
        mc().gameMode.continueDestroyBlock(target, ToolUtil.faceToward(eye, center));
        mc().player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
    }

    // ---------------------------------------------------------------- pickup

    private void startCollecting() {
        minedPos = target;
        target = null;
        stopWalking();
        if (mc().gameMode != null) {
            mc().gameMode.stopDestroyBlock();
        }
        if (!collect.get() || minedPos == null) {
            enterScan(0);
            return;
        }
        state = State.COLLECT;
        stateTicks = 0;
        Baritone baritone = baritone();
        if (baritone != null) {
            baritone.setGoal(minedPos);
        }
    }

    private void tickCollect() {
        if (stateTicks > 20 * 15 || !hasDropsNear()) {
            stopWalking();
            enterScan(0);
        }
    }

    private boolean hasDropsNear() {
        if (minedPos == null || mc().level == null) {
            return false;
        }
        AABB box = new AABB(minedPos).inflate(8.0);
        return !mc().level.getEntitiesOfClass(ItemEntity.class, box).isEmpty();
    }

    // ---------------------------------------------------------------- helpers

    private void ignoreTarget() {
        if (target != null) {
            ignored.add(target.immutable());
            if (ignored.size() > 4096) {
                ignored.clear();
            }
        }
        target = null;
        stopWalking();
        enterScan(0);
    }

    private void stopWalking() {
        Baritone baritone = baritone();
        if (baritone != null) {
            baritone.setGoal(null);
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
