package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public class RightClickSpam extends Module {

    private final NumberSetting cps = add(new NumberSetting("CPS", 20.0, 1.0, 50.0, 1.0, "clicks/s"));

    private long nextClick;

    public RightClickSpam() {
        super("RightClickSpam", "Spams right click at the set CPS.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        nextClick = System.nanoTime();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().gameMode == null) {
            return;
        }
        if (mc().gui.screen() != null) {
            return;
        }

        int rate = Math.max(1, (int) Math.round(cps.get()));
        long interval = 1_000_000_000L / rate;
        long now = System.nanoTime();
        int clicks = 0;
        while (now >= nextClick && clicks < rate) {
            click();
            nextClick += interval;
            clicks++;
        }
        if (now - nextClick > interval * 2L) {
            nextClick = now;
        }
    }

    private void click() {
        HitResult hit = mc().hitResult;
        boolean used = false;

        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            used = mc().gameMode.useItemOn(mc().player, InteractionHand.MAIN_HAND, blockHit).consumesAction();
        } else if (hit instanceof EntityHitResult entityHit && hit.getType() == HitResult.Type.ENTITY) {
            Entity target = entityHit.getEntity();
            if (target != null) {
                used = mc().gameMode.interact(mc().player, target, entityHit, InteractionHand.MAIN_HAND).consumesAction();
            }
        }

        if (!used) {
            mc().gameMode.useItem(mc().player, InteractionHand.MAIN_HAND);
        }
    }
}
