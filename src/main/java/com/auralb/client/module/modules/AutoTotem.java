package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class AutoTotem extends Module {
    public static AutoTotem instance;

    public AutoTotem() {
        super("AutoTotem", "Keeps a totem in the offhand.", Category.PLAYER);
        instance = this;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) return;
        Inventory inv = mc().player.getInventory();
        ItemStack offhand = inv.getItem(40);
        if (!offhand.isEmpty() && offhand.is(Items.TOTEM_OF_UNDYING)) return;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(Items.TOTEM_OF_UNDYING)) {
                ItemStack old = offhand.copy();
                inv.setItem(i, old);
                inv.setItem(40, s.copy());
                s.setCount(0);
                return;
            }
        }
    }
}
