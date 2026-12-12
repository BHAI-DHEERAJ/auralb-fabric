package com.auralb.client.util;

import net.minecraft.client.Minecraft;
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

    private static float speed(Minecraft mc, int slot, BlockState state) {
        ItemStack stack = mc.player.getInventory().getItem(slot);
        if (stack.isEmpty()) {
            return 1.0f;
        }
        return Math.min(100f, Math.max(1.0f, stack.getDestroySpeed(state)));
    }
}
