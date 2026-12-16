package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.component.SwingAnimation;

public class SpearFly extends Module {

    private static final int MIN_DURABILITY = 50;

    private final NumberSetting delay = add(new NumberSetting("Delay", 6.0, 1.0, 20.0, 1.0, "ticks"));
    private final NumberSetting minHunger =
            add(new NumberSetting("Min Hunger", 6.0, 0.0, 20.0, 1.0, "food"));

    private int cooldown;

    public SpearFly() {
        super("SpearFly", "Attribute-swaps to a lunging spear, lunges, and swaps back.", Category.MOVEMENT);
    }

    @Override
    public void onEnable() {
        cooldown = 0;
        if (findSpearSlot() == -1) {
            CommandManager.reply("SpearFly: no spear with Lunge in hotbar");
            setEnabled(false);
            return;
        }
        if (hungerTooLow()) {
            CommandManager.reply("SpearFly: hunger too low");
            setEnabled(false);
        }
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }

        if (hungerTooLow()) {
            setEnabled(false);
            CommandManager.reply("SpearFly: hunger too low");
            return;
        }

        int spearSlot = findSpearSlot();
        if (spearSlot == -1) {
            setEnabled(false);
            CommandManager.reply("SpearFly: no spear with Lunge in hotbar");
            return;
        }

        ItemStack spear = mc().player.getInventory().getItem(spearSlot);
        int remaining = spear.getMaxDamage() - spear.getDamageValue();
        if (remaining <= MIN_DURABILITY) {
            setEnabled(false);
            CommandManager.reply("SpearFly: repair it");
            return;
        }

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        Inventory inv = mc().player.getInventory();
        int previousSlot = inv.getSelectedSlot();

        // Attribute swap: change slot and attack in the same tick.
        inv.setSelectedSlot(spearSlot);

        SwingAnimation swing = spear.getAttackAnimation();
        PiercingWeapon piercing = spear.get(DataComponents.PIERCING_WEAPON);
        if (swing != null && piercing != null) {
            mc().gameMode.piercingAttack(swing, piercing);
        }

        // Swap back immediately.
        inv.setSelectedSlot(previousSlot);

        cooldown = (int) Math.round(delay.get());
    }

    private boolean hungerTooLow() {
        return mc().player != null
                && mc().player.getFoodData().getFoodLevel() <= (int) minHunger.get();
    }

    private int findSpearSlot() {
        if (mc().player == null) {
            return -1;
        }
        Inventory inv = mc().player.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack != null && !stack.isEmpty()
                    && stack.get(DataComponents.PIERCING_WEAPON) != null) {
                return i;
            }
        }
        return -1;
    }
}
