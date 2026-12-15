package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.component.SwingAnimation;

public class SpearFly extends Module {

    private static final int MIN_DURABILITY = 50;

    public SpearFly() {
        super("SpearFly", "Uses a lunging spear to move; stops before the spear breaks.", Category.MOVEMENT);
    }

    @Override
    public void onEnable() {
        if (!ensureSpear()) {
            CommandManager.reply("SpearFly: hold a spear with Lunge");
            setEnabled(false);
            return;
        }
        checkDurability();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            return;
        }
        if (!ensureSpear()) {
            setEnabled(false);
            CommandManager.reply("SpearFly: no spear found");
            return;
        }
        ItemStack stack = mc().player.getItemInHand(InteractionHand.MAIN_HAND);
        int remaining = stack.getMaxDamage() - stack.getDamageValue();
        if (remaining <= MIN_DURABILITY) {
            setEnabled(false);
            CommandManager.reply("SpearFly: repair it");
            return;
        }

        SwingAnimation swing = stack.getAttackAnimation();
        PiercingWeapon piercing = stack.get(DataComponents.PIERCING_WEAPON);
        if (swing == null || piercing == null) {
            return;
        }
        if (mc().gameMode == null) {
            return;
        }
        mc().gameMode.piercingAttack(swing, piercing);
    }

    private boolean ensureSpear() {
        if (mc().player == null) {
            return false;
        }
        ItemStack main = mc().player.getItemInHand(InteractionHand.MAIN_HAND);
        if (isSpear(main)) {
            return true;
        }
        Inventory inv = mc().player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (isSpear(inv.getItem(i))) {
                inv.setSelectedSlot(i);
                return true;
            }
        }
        return false;
    }

    private boolean isSpear(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.get(DataComponents.PIERCING_WEAPON) != null;
    }

    private void checkDurability() {
        if (mc().player == null) {
            return;
        }
        ItemStack stack = mc().player.getItemInHand(InteractionHand.MAIN_HAND);
        if (isSpear(stack)) {
            int remaining = stack.getMaxDamage() - stack.getDamageValue();
            if (remaining <= MIN_DURABILITY) {
                setEnabled(false);
                CommandManager.reply("SpearFly: repair it");
            }
        }
    }
}
