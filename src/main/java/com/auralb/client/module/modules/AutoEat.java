package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class AutoEat extends Module {
    public static AutoEat instance;

    private final NumberSetting threshold = add(new NumberSetting("Threshold", 14.0, 1.0, 20.0, 1.0));

    private boolean eating;
    private int previousSlot = -1;

    public AutoEat() {
        super("AutoEat", "Eats when food is low, then returns to the old slot.", Category.WORLD);
        instance = this;
    }

    @Override
    public void onDisable() {
        if (eating && previousSlot >= 0 && mc().player != null) {
            mc().player.getInventory().setSelectedSlot(previousSlot);
        }
        eating = false;
        previousSlot = -1;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) return;
        Inventory inv = mc().player.getInventory();
        if (eating) {
            if (!mc().player.isUsingItem()) {
                if (previousSlot >= 0) inv.setSelectedSlot(previousSlot);
                eating = false;
                previousSlot = -1;
            }
            return;
        }
        if (mc().player.getFoodData().getFoodLevel() >= threshold.get()) return;
        int foodSlot = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.get(DataComponents.FOOD) != null) {
                foodSlot = i;
                break;
            }
        }
        if (foodSlot < 0) return;
        previousSlot = inv.getSelectedSlot();
        inv.setSelectedSlot(foodSlot);
        mc().player.startUsingItem(InteractionHand.MAIN_HAND);
        eating = true;
    }
}
