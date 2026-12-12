package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;

/** Drops a water bucket when a fall would hurt. */
public class AutoMLG extends Module {

    private final NumberSetting minFall = add(new NumberSetting("Min Fall", 4.0, 1.0, 30.0, 0.5, "m"));
    private final BoolSetting lookDown = add(new BoolSetting("Look Down", true));
    private final BoolSetting switchSlot = add(new BoolSetting("Switch Slot", true));

    private int cooldown;

    public AutoMLG() {
        super("AutoMLG", "Places water under you while falling.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        cooldown = 0;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (cooldown-- > 0) {
            return;
        }
        if (mc().player.onGround() || mc().player.fallDistance < minFall.get()) {
            return;
        }
        if (mc().player.getDeltaMovement().y > -0.2) {
            return;
        }

        int slot = waterSlot();
        if (slot < 0) {
            return;
        }
        if (mc().player.getInventory().getSelectedSlot() != slot) {
            if (!switchSlot.get()) {
                return;
            }
            mc().player.getInventory().setSelectedSlot(slot);
        }
        if (lookDown.get()) {
            mc().player.setXRot(90f);
        }
        mc().gameMode.useItem(mc().player, InteractionHand.MAIN_HAND);
        cooldown = 10;
    }

    private int waterSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc().player.getInventory().getItem(i).is(Items.WATER_BUCKET)) {
                return i;
            }
        }
        return -1;
    }
}
