package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Auto tool that only ever touches the hotbar.
 *
 * <p>Two rules keep it looking like a player. It only swaps while you are actually mining — the
 * crosshair has to be on a block and the use key held — and it only ever selects a slot the player
 * could reach with the number keys. Nothing is moved through the inventory, no item is swapped
 * between hands, and the original slot comes back a moment after you stop mining.</p>
 *
 * <p>The slot is chosen by how long the block would take with each tool, which is the same number
 * vanilla uses for the break animation, so the "best" tool here is the fastest one, not the one with
 * the highest tier.</p>
 */
public class LegitAutoTool extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 4.5, 1.0, 6.0, 0.1, "m"));
    private final BoolSetting switchBack = add(new BoolSetting("Switch Back", true));
    private final NumberSetting delay = add(new NumberSetting("Delay", 250.0, 0.0, 3000.0, 50.0, "ms"));
    private final BoolSetting onlyWhileMining = add(new BoolSetting("Only While Mining", true));

    private int previousSlot = -1;
    private long releasedAt;

    public LegitAutoTool() {
        super("LegitAutoTool", "Auto tool that only uses hotbar slots, and only while you mine.",
                Category.WORLD);
    }

    @Override
    public void onDisable() {
        restore();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().player.isDeadOrDying() || Freecam.isActive()) {
            return;
        }
        if (onlyWhileMining.get() && !mc().options.keyAttack.isDown()) {
            maybeRestore();
            return;
        }

        HitResult hit = mc().hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            maybeRestore();
            return;
        }
        BlockState state = mc().level.getBlockState(blockHit.getBlockPos());
        if (state.isAir() || state.getDestroySpeed(mc().level, blockHit.getBlockPos()) < 0.0f) {
            maybeRestore();
            return;
        }

        int best = bestSlot(state);
        if (best < 0) {
            return;
        }
        int current = mc().player.getInventory().getSelectedSlot();
        if (best == current) {
            return;
        }
        if (previousSlot == -1) {
            previousSlot = current;
        }
        mc().player.getInventory().setSelectedSlot(best);
        releasedAt = System.currentTimeMillis();
    }

    /** Slot with the shortest break time, or -1 when the hand is already the best choice. */
    private int bestSlot(BlockState state) {
        Inventory inventory = mc().player.getInventory();
        int best = inventory.getSelectedSlot();
        float bestSpeed = state.getDestroySpeed(mc().level, mc().player.blockPosition());
        float currentSpeed = speed(inventory.getItem(inventory.getSelectedSlot()), state);

        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            float speed = speed(stack, state);
            if (speed > currentSpeed) {
                currentSpeed = speed;
                best = slot;
                bestSpeed = speed;
            }
        }
        return bestSpeed > 0.0f ? best : -1;
    }

    private float speed(ItemStack stack, BlockState state) {
        if (stack.isEmpty()) {
            return 1.0f;
        }
        return stack.getDestroySpeed(state);
    }

    private void maybeRestore() {
        if (previousSlot == -1 || !switchBack.get()) {
            return;
        }
        if (System.currentTimeMillis() - releasedAt < delay.get()) {
            return;
        }
        restore();
    }

    private void restore() {
        if (previousSlot == -1 || mc().player == null) {
            previousSlot = -1;
            return;
        }
        mc().player.getInventory().setSelectedSlot(previousSlot);
        previousSlot = -1;
    }
}
