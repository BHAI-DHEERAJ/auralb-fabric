package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.TextRender;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

public class Nametags extends Module {

    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", false));
    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 96.0, 8.0, 256.0, 1.0, "m"));
    private final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.4, 2.5, 0.05));
    private final BoolSetting health = add(new BoolSetting("Health", true));
    private final BoolSetting distance = add(new BoolSetting("Distance", true));
    private final BoolSetting background = add(new BoolSetting("Background", true));
    private final BoolSetting throughWalls = add(new BoolSetting("Through Walls", true));

    public Nametags() {
        super("Nametags", "Clean, distance-scaled name plates with health.", Category.RENDER);
    }

    @Override
    public void onWorldRender(WorldRenderContext context) {
        if (mc().world == null || mc().player == null) {
            return;
        }
        double max = maxDistance.get();
        int backgroundColor = background.get() ? 0x66000000 : 0;
        TextRenderer.TextLayerType layer = throughWalls.get()
                ? TextRenderer.TextLayerType.SEE_THROUGH
                : TextRenderer.TextLayerType.NORMAL;

        for (Entity entity : mc().world.getEntities()) {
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

            MutableText label = Text.literal(living.getName().getString())
                    .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFFF2F5FA)));

            if (health.get() && entity instanceof LivingEntity) {
                float ratio = Math.max(0f, Math.min(1f,
                        living.getHealth() / Math.max(1f, living.getMaxHealth())));
                int healthColor = ColorUtil.argb(255,
                        255 - (int) (ratio * 170f),
                        (int) (60 + ratio * 175f),
                        90);
                label.append(Text.literal(" " + Math.round(living.getHealth()))
                        .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(healthColor & 0xFFFFFF))));
            }

            if (distance.get()) {
                label.append(Text.literal(String.format(Locale.ROOT, " %.0fm", dist))
                        .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x9AA5BA))));
            }

            float height = entity.getHeight() + 0.42f;
            if (entity.isSneaking()) {
                height -= 0.22f;
            }

            TextRender.billboard(context.matrixStack(), context.camera(),
                    entity.getPos().add(0, height, 0), label,
                    0xFFFFFFFF, scale.getFloat(), true, backgroundColor, layer);
        }
    }

    private boolean matches(Entity entity, LivingEntity living) {
        if (living.isInvisible()) {
            return false;
        }
        if (entity instanceof PlayerEntity) {
            return players.get();
        }
        return mobs.get() && entity instanceof MobEntity;
    }
}
