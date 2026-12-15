package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.Entities;
import com.auralb.client.util.RotationUtil;
import com.auralb.client.util.WorldRender;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

public class Nametags extends Module {

    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", false));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 96.0, 8.0, 2048.0, 1.0, "m"));
    private final BoolSetting renderDistance = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.4, 2.5, 0.05));
    private final BoolSetting distanceScale = add(new BoolSetting("Distance Scale", true));
    private final BoolSetting health = add(new BoolSetting("Health", true));
    private final BoolSetting distance = add(new BoolSetting("Distance", true));
    private final BoolSetting background = add(new BoolSetting("Background", true));
    private final BoolSetting throughWalls = add(new BoolSetting("Through Walls", true));

    public Nametags() {
        super("Nametags", "Clean, distance-scaled name plates with health.", Category.RENDER);
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (mc().level == null || mc().player == null) {
            return;
        }
        double max = com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get());
        float partial = mc().getDeltaTracker().getGameTimeDeltaPartialTick(false);

        for (Entity entity : Entities.all()) {
            if (!(entity instanceof LivingEntity living) || entity == mc().player) {
                continue;
            }
            if (!matches(entity, living)) {
                continue;
            }
            double dist = mc().player.distanceTo(entity);
            if (dist > max) {
                continue;
            }
            if (!throughWalls.get() && !RotationUtil.canSee(entity)) {
                continue;
            }

            String title = living.getName().getString();
            StringBuilder info = new StringBuilder();
            float ratio = Math.max(0f, Math.min(1f,
                    living.getHealth() / Math.max(1f, living.getMaxHealth())));
            if (health.get()) {
                info.append("hp ").append(Math.round(living.getHealth())).append('/')
                        .append(Math.round(living.getMaxHealth()));
            }
            if (distance.get()) {
                if (info.length() > 0) {
                    info.append("  ");
                }
                info.append(String.format(Locale.ROOT, "%.0fm", dist));
            }
            int accent = ColorUtil.argb(255,
                    255 - (int) (ratio * 170f),
                    (int) (60 + ratio * 175f),
                    90);

            float height = entity.getBbHeight();
            if (entity.isCrouching()) {
                height -= 0.1f;
            }
            // Interpolate the entity position so the tag stays locked to it while moving.
            Vec3 anchor = new Vec3(entity.getX(partial), entity.getY(partial) + height, entity.getZ(partial));

            float plateScale = scale.getFloat();
            if (distanceScale.get()) {
                // Near targets are larger, far targets are smaller. The anchor point is unchanged.
                double t = Math.max(0.0, Math.min(1.0, dist / 64.0));
                plateScale *= 1.25f - 0.70f * (float) t;
            }

            if (background.get()) {
                frame.panelLabel(anchor, title, info.length() == 0 ? null : info.toString(),
                        accent, plateScale);
            } else {
                MutableComponent flat = Component.literal(title)
                        .withStyle(Style.EMPTY.withColor(0xFFF2F5FA));
                if (info.length() > 0) {
                    flat.append(Component.literal(" " + info)
                            .withStyle(Style.EMPTY.withColor(0x9AA5BA)));
                }
                frame.label(anchor, flat, 0xFFFFFFFF, plateScale, false);
            }
        }
    }

    private boolean matches(Entity entity, LivingEntity living) {
        if (living.isInvisible()) {
            return false;
        }
        if (entity instanceof Player) {
            return players.get();
        }
        return mobs.get() && entity instanceof Mob;
    }
}
