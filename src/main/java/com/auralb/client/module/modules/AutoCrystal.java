package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Entities;
import com.auralb.client.util.RotationUtil;
import com.auralb.client.util.ToolUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fast end-crystal combat.
 *
 * <p>Switches hotbar slots for crystals, obsidian and a sword. It breaks crystals near the target,
 * places a crystal on an existing obsidian/bedrock block, or places obsidian first when there is no
 * base. Crystal attacks use the attack packet directly so they do not reset the sword attack
 * cooldown; the sword then hits the target for normal knockback.</p>
 */
public class AutoCrystal extends Module {

    private record Placement(BlockPos targetPos, BlockPos clickedPos, Direction face, Vec3 hitVec) {
    }

    private final NumberSetting targetRange =
            add(new NumberSetting("Target Range", 12.0, 3.0, 24.0, 0.5, "m"));
    private final NumberSetting placeRange =
            add(new NumberSetting("Place Range", 4.5, 1.0, 6.0, 0.1, "m"));
    private final NumberSetting breakRange =
            add(new NumberSetting("Break Range", 5.5, 1.0, 6.0, 0.1, "m"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", true));
    private final BoolSetting autoObsidian = add(new BoolSetting("Auto Obsidian", true));
    private final BoolSetting swordKnock = add(new BoolSetting("Sword Knockback", true));
    private final NumberSetting swordRange =
            add(new NumberSetting("Sword Range", 3.0, 1.0, 6.0, 0.1, "m"));

    public AutoCrystal() {
        super("AutoCrystal", "Fast crystal combat: switch slots, place, aim, break, and sword knockback.",
                Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().player.isDeadOrDying() || mc().player.isSpectator()) {
            return;
        }

        LivingEntity target = findTarget();
        if (target == null) {
            return;
        }

        boolean broke = false;
        EndCrystal crystal = findBreakCrystal(target);
        if (crystal != null) {
            breakCrystal(crystal);
            broke = true;
        }

        if (!tryPlaceCrystal(target) && !broke && autoObsidian.get()) {
            tryPlaceObsidian(target);
        }

        if (swordKnock.get()) {
            trySword(target);
        }
    }

    private LivingEntity findTarget() {
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : Entities.all()) {
            if (!(entity instanceof LivingEntity living) || entity == mc().player) {
                continue;
            }
            if (!living.isAlive() || living.isDeadOrDying()) {
                continue;
            }
            if (living instanceof Player player) {
                if (!players.get() || player.isCreative() || player.isSpectator()) {
                    continue;
                }
            } else {
                if (!mobs.get() || !(entity instanceof Mob)) {
                    continue;
                }
            }
            double distance = mc().player.distanceTo(living);
            if (distance > targetRange.get() || distance >= bestDistance) {
                continue;
            }
            bestDistance = distance;
            best = living;
        }
        return best;
    }

    private EndCrystal findBreakCrystal(LivingEntity target) {
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        Vec3 eyes = mc().player.getEyePosition();
        double maxEye = breakRange.get();
        EndCrystal best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : Entities.all()) {
            if (!(entity instanceof EndCrystal crystal) || !crystal.isAlive() || crystal.isRemoved()) {
                continue;
            }
            double eyeDistance = eyes.distanceTo(crystal.getBoundingBox().getCenter());
            if (eyeDistance > maxEye) {
                continue;
            }
            double distance = crystal.position().distanceTo(targetCenter);
            if (distance > 8.0 || distance >= bestDistance) {
                continue;
            }
            bestDistance = distance;
            best = crystal;
        }
        return best;
    }

    private void breakCrystal(EndCrystal crystal) {
        aim(crystal.getBoundingBox().getCenter());
        // Direct packet avoids resetting the local sword attack cooldown.
        if (mc().getConnection() != null) {
            mc().getConnection().send(new ServerboundAttackPacket(crystal.getId()));
        }
        swing();
    }

    private boolean tryPlaceCrystal(LivingEntity target) {
        int slot = findSlot(Items.END_CRYSTAL);
        if (slot < 0) {
            return false;
        }
        Placement best = null;
        double bestScore = Double.MAX_VALUE;
        BlockPos center = target.blockPosition();
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        Vec3 eyes = mc().player.getEyePosition();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos base = center.offset(dx, dy, dz);
                    if (!mc().level.isLoaded(base)) {
                        continue;
                    }
                    BlockState state = mc().level.getBlockState(base);
                    if (state.getBlock() != Blocks.OBSIDIAN && state.getBlock() != Blocks.BEDROCK) {
                        continue;
                    }
                    BlockPos spawn = base.above();
                    if (!mc().level.isLoaded(spawn) || !mc().level.getBlockState(spawn).isAir()) {
                        continue;
                    }
                    if (hasCrystalAt(spawn)) {
                        continue;
                    }
                    Vec3 hitVec = Vec3.atCenterOf(base).add(0, 0.5, 0);
                    if (eyes.distanceTo(hitVec) > placeRange.get()) {
                        continue;
                    }
                    if (!faceVisible(base, Direction.UP, hitVec)) {
                        continue;
                    }
                    double score = Vec3.atCenterOf(spawn).distanceTo(targetCenter);
                    if (score > 8.0 || score >= bestScore) {
                        continue;
                    }
                    bestScore = score;
                    best = new Placement(spawn, base, Direction.UP, hitVec);
                }
            }
        }

        if (best == null) {
            return false;
        }
        ToolUtil.selectSlot(mc(), slot);
        aim(best.hitVec());
        return useOn(best);
    }

    private boolean tryPlaceObsidian(LivingEntity target) {
        if (findSlot(Items.END_CRYSTAL) < 0) {
            return false;
        }
        int slot = findSlot(Items.OBSIDIAN);
        if (slot < 0) {
            return false;
        }
        Placement best = null;
        double bestScore = Double.MAX_VALUE;
        BlockPos center = target.blockPosition();
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        Vec3 eyes = mc().player.getEyePosition();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!mc().level.isLoaded(pos)) {
                        continue;
                    }
                    BlockState state = mc().level.getBlockState(pos);
                    if (!state.isAir() && !state.canBeReplaced()) {
                        continue;
                    }
                    BlockPos spawn = pos.above();
                    if (!mc().level.isLoaded(spawn) || !mc().level.getBlockState(spawn).isAir()) {
                        continue;
                    }
                    if (occupied(pos)) {
                        continue;
                    }
                    Placement place = findPlacement(pos, eyes);
                    if (place == null) {
                        continue;
                    }
                    double score = Vec3.atCenterOf(spawn).distanceTo(targetCenter);
                    if (score >= bestScore) {
                        continue;
                    }
                    bestScore = score;
                    best = place;
                }
            }
        }

        if (best == null) {
            return false;
        }
        ToolUtil.selectSlot(mc(), slot);
        aim(best.hitVec());
        return useOn(best);
    }

    private Placement findPlacement(BlockPos pos, Vec3 eyes) {
        Direction[] faces = {Direction.UP, Direction.NORTH, Direction.SOUTH,
                Direction.EAST, Direction.WEST, Direction.DOWN};
        for (Direction face : faces) {
            BlockPos neighbor = pos.relative(face.getOpposite());
            if (!mc().level.isLoaded(neighbor)) {
                continue;
            }
            BlockState support = mc().level.getBlockState(neighbor);
            if (support.isAir() || !support.isSolid()) {
                continue;
            }
            Vec3 hitVec = Vec3.atCenterOf(neighbor)
                    .add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            if (eyes.distanceTo(hitVec) > placeRange.get()) {
                continue;
            }
            if (!faceVisible(neighbor, face, hitVec)) {
                continue;
            }
            return new Placement(pos, neighbor, face, hitVec);
        }
        return null;
    }

    private boolean useOn(Placement place) {
        BlockHitResult hit = new BlockHitResult(place.hitVec(), place.face(), place.clickedPos(), false);
        InteractionResult result = mc().gameMode.useItemOn(
                mc().player, InteractionHand.MAIN_HAND, hit);
        return result.consumesAction();
    }

    private void trySword(LivingEntity target) {
        int slot = findSwordSlot();
        if (slot < 0 || mc().player.distanceTo(target) > swordRange.get()) {
            return;
        }
        if (mc().player.getAttackStrengthScale(0.5f) < 0.95f) {
            return;
        }
        ItemStack sword = mc().player.getInventory().getItem(slot);
        if (sword.isEmpty() || mc().player.cannotAttackWithItem(sword, 0)) {
            return;
        }
        ToolUtil.selectSlot(mc(), slot);
        aim(target.getBoundingBox().getCenter());
        mc().gameMode.attack(mc().player, target);
        swing();
    }

    private int findSlot(Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (mc().player.getInventory().getItem(slot).getItem() == item) {
                return slot;
            }
        }
        return -1;
    }

    private int findSwordSlot() {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc().player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.is(holder -> holder.is(ItemTags.SWORDS))) {
                return slot;
            }
        }
        return -1;
    }

    private boolean hasCrystalAt(BlockPos pos) {
        for (Entity entity : Entities.all()) {
            if (entity instanceof EndCrystal crystal && crystal.isAlive()
                    && crystal.blockPosition().equals(pos)) {
                return true;
            }
        }
        return false;
    }

    private boolean occupied(BlockPos pos) {
        AABB box = new AABB(pos);
        for (Entity entity : Entities.all()) {
            if (entity.isAlive() && !entity.isRemoved() && entity.getBoundingBox().intersects(box)) {
                return true;
            }
        }
        return false;
    }

    private boolean faceVisible(BlockPos clicked, Direction face, Vec3 hitVec) {
        ClipContext context = new ClipContext(mc().player.getEyePosition(), hitVec,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc().player);
        HitResult trace = mc().level.clip(context);
        return trace.getType() == HitResult.Type.BLOCK
                && trace instanceof BlockHitResult blockHit
                && blockHit.getBlockPos().equals(clicked)
                && blockHit.getDirection() == face;
    }

    private void aim(Vec3 point) {
        float[] angles = RotationUtil.anglesTo(point);
        mc().player.setYRot(angles[0]);
        mc().player.setXRot(Math.max(-90f, Math.min(90f, angles[1])));
    }

    private void swing() {
        SwingAnimation animation = mc().player
                .getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation();
        if (animation != null) {
            mc().player.swing(InteractionHand.MAIN_HAND, animation, true);
        }
    }
}
