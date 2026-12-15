package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Glow ESP: puts the vanilla glowing outline on entities.
 *
 * <p>Nothing is drawn by this client. The glowing flag is set on the entity itself, and vanilla's
 * own outline shader renders it — through walls, with the streak effect, at whatever distance the
 * entity is still loaded. When the module is switched off every flag it set is put back exactly as
 * it was, so an entity that was already glowing for a real reason keeps glowing.</p>
 */
public class GlowESP extends Module {

    private final NumberSetting range = add(new NumberSetting("Range", 64.0, 8.0, 2048.0, 8.0, "m"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting hostiles = add(new BoolSetting("Hostiles", true));
    private final BoolSetting passives = add(new BoolSetting("Passives", false));

    /** Entities this module turned on, so only those get turned back off. */
    private final List<Entity> lit = new ArrayList<>();

    public GlowESP() {
        super("GlowESP", "Vanilla glow outline on entities, through walls.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        lit.clear();
    }

    @Override
    public void onDisable() {
        for (Entity entity : lit) {
            if (entity != null && !entity.isRemoved()) {
                entity.setGlowingTag(false);
            }
        }
        lit.clear();
    }

    @Override
    public void onTick() {
        if (mc().level == null || mc().player == null) {
            return;
        }

        double max = range.get();
        double maxSqr = max * max;
        List<Entity> still = new ArrayList<>(lit.size());

        for (Entity entity : mc().level.entitiesForRendering()) {
            if (entity == mc().player || !wanted(entity)) {
                continue;
            }
            if (entity.distanceToSqr(mc().player) > maxSqr) {
                continue;
            }
            if (!entity.isCurrentlyGlowing()) {
                entity.setGlowingTag(true);
                still.add(entity);
            } else if (lit.contains(entity)) {
                // Already lit by us: keep tracking it so it is cleared on disable.
                still.add(entity);
            }
        }

        // Anything that left range or stopped qualifying loses the flag again.
        for (Entity entity : lit) {
            if (!still.contains(entity) && entity != null && !entity.isRemoved()) {
                entity.setGlowingTag(false);
            }
        }
        lit.clear();
        lit.addAll(still);
    }

    private boolean wanted(Entity entity) {
        if (entity instanceof Player) {
            return players.get();
        }
        if (!(entity instanceof LivingEntity)) {
            return false;
        }
        if (entity.getType().getCategory().isFriendly()) {
            return passives.get();
        }
        return hostiles.get();
    }
}
