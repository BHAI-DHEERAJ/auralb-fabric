package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class ToolUtil {

    private ToolUtil() {
    }

    /** Selects the fastest hotbar tool for {@code state}. Safe to call every tick. */
    public static void equipBestTool(Minecraft mc, BlockState state) {
        if (mc.player == null) {
            return;
        }
        int current = mc.player.getInventory().getSelectedSlot();
        int best = current;
        float bestSpeed = speed(mc, current, state);
        for (int slot = 0; slot < 9; slot++) {
            float speed = speed(mc, slot, state);
            if (speed > bestSpeed + 0.001f) {
                bestSpeed = speed;
                best = slot;
            }
        }
        if (best != current) {
            mc.player.getInventory().setSelectedSlot(best);
            if (mc.getConnection() != null) {
                mc.getConnection().send(new ServerboundSetCarriedItemPacket(best));
            }
        }
    }

    /** Selects a hotbar slot and tells the server about it. */
    public static void selectSlot(Minecraft mc, int slot) {
        if (mc.player == null || slot < 0 || slot > 8) {
            return;
        }
        if (mc.player.getInventory().getSelectedSlot() == slot) {
            return;
        }
        mc.player.getInventory().setSelectedSlot(slot);
        if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
        }
    }

    /** Face of the block that points at the eye, used for mining packets. */
    public static Direction faceToward(net.minecraft.world.phys.Vec3 eye,
                                       net.minecraft.world.phys.Vec3 center) {
        double dx = center.x - eye.x;
        double dy = center.y - eye.y;
        double dz = center.z - eye.z;
        double ax = Math.abs(dx);
        double ay = Math.abs(dy);
        double az = Math.abs(dz);
        if (ax >= ay && ax >= az) {
            return dx > 0 ? Direction.WEST : Direction.EAST;
        }
        if (az >= ay) {
            return dz > 0 ? Direction.NORTH : Direction.SOUTH;
        }
        return dy > 0 ? Direction.DOWN : Direction.UP;
    }

    private static float speed(Minecraft mc, int slot, BlockState state) {
        ItemStack stack = mc.player.getInventory().getItem(slot);
        if (stack.isEmpty()) {
            return 1.0f;
        }
        return Math.min(100f, Math.max(1.0f, stack.getDestroySpeed(state)));
    }
}
