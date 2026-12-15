package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.Entities;
import com.auralb.client.util.WorldRender;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.Locale;

public class ESP extends Module {

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 48.0, 8.0, 2048.0, 1.0, "m"));
    private final BoolSetting renderDistance = add(new BoolSetting("Infinite Range", true));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", false));
    private final BoolSetting box = add(new BoolSetting("Box", true));
    private final BoolSetting fill = add(new BoolSetting("Fill", true));
    private final BoolSetting healthBar = add(new BoolSetting("Health Bar", true));
    private final BoolSetting names = add(new BoolSetting("Names", true));
    private final BoolSetting outlineInside = add(new BoolSetting("Through Walls", true));
    private final NumberSetting width = add(new NumberSetting("Outline Width", 1.6, 0.5, 4.0, 0.1));
    private final ColorSetting playerColor = add(new ColorSetting("Player Color", 0xFF7AA2FF));
    private final ColorSetting mobColor = add(new ColorSetting("Mob Color", 0xFFFF8A80));
    private final ColorSetting fillColor = add(new ColorSetting("Fill Color", 0x2A7AA2FF));

    public ESP() {
        super("ESP", "Boxes, health bars and names around entities.", Category.RENDER);
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (mc().level == null || mc().player == null) {
            return;
        }

        double max = com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get());
        boolean throughWalls = outlineInside.get();

        for (Entity entity : Entities.all()) {
            if (!(entity instanceof LivingEntity living) || entity == mc().player) {
                continue;
            }
            if (mc().player.distanceTo(entity) > max || !matches(entity)) {
                continue;
            }

            int accent = entity instanceof Player ? playerColor.getArgb() : mobColor.getArgb();
            AABB bounds = entity.getBoundingBox().inflate(0.05);

            if (box.get()) {
                frame.outline(bounds, throughWalls ? accent : ColorUtil.multiplyAlpha(accent, 0.55f),
                        throughWalls ? width.getFloat() : Math.max(0.6f, width.getFloat() - 0.6f),
                        throughWalls);
            }
            if (fill.get()) {
                frame.fill(bounds, fillColor.getArgb(), throughWalls);
            }

            if (healthBar.get()) {
                float ratio = Math.max(0f, Math.min(1f, living.getHealth() / Math.max(1f, living.getMaxHealth())));
                double height = bounds.getYsize() * ratio;
                AABB bar = new AABB(
                        bounds.maxX + 0.04, bounds.minY, bounds.minZ + 0.02,
                        bounds.maxX + 0.10, bounds.minY + height, bounds.maxZ - 0.02);
                int barColor = ColorUtil.argb(220,
                        255 - (int) (ratio * 165f),
                        (int) (70 + ratio * 160f),
                        90);
                frame.fill(bar, barColor, throughWalls);
            }

            if (names.get()) {
                String info = String.format(Locale.ROOT, "hp %d/%d  %.0fm",
                        Math.round(living.getHealth()), Math.round(living.getMaxHealth()),
                        mc().player.distanceTo(entity));
                frame.panelLabel(entity.position().add(0, entity.getBbHeight() + 0.45, 0),
                        living.getName().getString(), info, accent, 1.1f);
            }
        }
    }

    private boolean matches(Entity entity) {
        if (entity instanceof Player) {
            return players.get();
        }
        return mobs.get() && entity instanceof Mob;
    }
}
