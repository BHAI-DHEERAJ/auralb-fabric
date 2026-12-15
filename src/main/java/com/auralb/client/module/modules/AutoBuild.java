package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class AutoBuild extends Module {

    private final NumberSetting sizeX = add(new NumberSetting("Size X", 8.0, 1.0, 64.0, 1.0, "blocks"));
    private final NumberSetting sizeY = add(new NumberSetting("Size Y", 1.0, 1.0, 64.0, 1.0, "blocks"));
    private final NumberSetting sizeZ = add(new NumberSetting("Size Z", 8.0, 1.0, 64.0, 1.0, "blocks"));
    private final NumberSetting yStart = add(new NumberSetting("Y Start", 0.0, -64.0, 320.0, 1.0, "Y"));
    private final NumberSetting perTick = add(new NumberSetting("Blocks Per Tick", 4.0, 1.0, 16.0, 1.0, "n"));

    private int cursor;

    public AutoBuild() {
        super("AutoBuild", "Fast fills a box region with your held block.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        cursor = 0;
        if (mc().player == null) {
            setEnabled(false);
            return;
        }
        ItemStack held = mc().player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!(held.getItem() instanceof BlockItem)) {
            CommandManager.reply("AutoBuild: hold a block");
            setEnabled(false);
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        ItemStack held = mc().player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!(held.getItem() instanceof BlockItem)) {
            return;
        }

        int sx = (int) Math.round(sizeX.get());
        int sy = (int) Math.round(sizeY.get());
        int sz = (int) Math.round(sizeZ.get());
        int y0 = (int) Math.round(yStart.get());
        int n = (int) Math.round(perTick.get());

        BlockPos center = mc().player.blockPosition();
        int total = sx * sy * sz;
        if (total <= 0) return;

        for (int placed = 0; placed < n; placed++) {
            boolean did = false;
            for (int tries = 0; tries < total; tries++) {
                int idx = (cursor + tries) % total;
                int x = idx % sx - sx / 2;
                int rem = idx / sx;
                int y = rem % sy;
                int z = rem / sy - sz / 2;
                BlockPos pos = new BlockPos(center.getX() + x, y0 + y, center.getZ() + z);

                if (!mc().level.isLoaded(pos) || !mc().level.getBlockState(pos).isAir()) {
                    continue;
                }

                Direction[] dirs = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
                for (Direction dir : dirs) {
                    BlockPos neighbor = pos.relative(dir.getOpposite());
                    if (!mc().level.isLoaded(neighbor)) continue;
                    if (mc().level.getBlockState(neighbor).isAir()) continue;
                    Vec3 hitVec = Vec3.atCenterOf(neighbor).add(dir.getStepX() * 0.5, dir.getStepY() * 0.5, dir.getStepZ() * 0.5);
                    BlockHitResult hit = new BlockHitResult(hitVec, dir, neighbor, false);
                    InteractionResult result = mc().gameMode.useItemOn(mc().player, InteractionHand.MAIN_HAND, hit);
                    if (result.consumesAction()) {
                        cursor = (idx + 1) % total;
                        did = true;
                        break;
                    }
                }
                if (did) break;
            }
            if (!did) break;
        }
    }
}
