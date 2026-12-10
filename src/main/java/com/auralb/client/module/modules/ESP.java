package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.TextRender;
import com.auralb.client.util.WorldRenderUtil;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

public class ESP extends Module {

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 48.0, 8.0, 256.0, 1.0, "m"));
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
    public void onWorldRender(WorldRenderContext context) {
        if (mc().world == null || mc().player == null) {
            return;
        }

        Vec3d camera = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        double max = maxDistance.get();

        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        for (Entity entity : mc().world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || entity == mc().player) {
                continue;
            }
            if (mc().player.distanceTo(entity) > max) {
                continue;
            }
            if (!matches(entity)) {
                continue;
            }

            int accent = entity instanceof PlayerEntity ? playerColor.getArgb() : mobColor.getArgb();
            Box bounds = entity.getBoundingBox().expand(0.05);

            if (outlineInside.get()) {
                if (box.get()) {
                    WorldRenderUtil.outline(matrices, bounds, accent, width.getFloat());
                }
                if (fill.get()) {
                    int fillValue = ColorUtil.withAlpha(fillColor.getArgb(),
                            ColorUtil.alpha(fillColor.getArgb()) / 255f);
                    WorldRenderUtil.fill(matrices, bounds, fillValue);
                }
            } else {
                // Hidden outlines still need a depth-tested pass; draw thinner and dimmer.
                if (box.get()) {
                    WorldRenderUtil.outline(matrices, bounds, ColorUtil.multiplyAlpha(accent, 0.55f),
                            Math.max(0.6f, width.getFloat() - 0.6f));
                }
            }

            if (healthBar.get()) {
                float ratio = Math.max(0f, Math.min(1f, living.getHealth() / Math.max(1f, living.getMaxHealth())));
                float height = (float) bounds.getLengthY() * ratio;
                Box bar = new Box(
                        bounds.maxX + 0.04, bounds.minY, bounds.minZ + 0.02,
                        bounds.maxX + 0.10, bounds.minY + height, bounds.maxZ - 0.02);
                int barColor = ColorUtil.argb(220,
                        255 - (int) (ratio * 165f),
                        (int) (70 + ratio * 160f),
                        90);
                WorldRenderUtil.fill(matrices, bar, barColor);
            }
        }

        matrices.pop();

        if (names.get()) {
            for (Entity entity : mc().world.getEntities()) {
                if (!(entity instanceof LivingEntity living) || entity == mc().player) {
                    continue;
                }
                if (mc().player.distanceTo(entity) > max || !matches(entity)) {
                    continue;
                }
                int accent = entity instanceof PlayerEntity ? playerColor.getArgb() : mobColor.getArgb();
                String label = String.format(Locale.ROOT, "%s  %.1f", living.getName().getString(),
                        mc().player.distanceTo(entity));
                TextRender.billboard(matrices, context.camera(),
                        entity.getPos().add(0, entity.getHeight() + 0.45, 0),
                        Text.literal(label), accent, 1.1f, true);
            }
        }
    }

    private boolean matches(Entity entity) {
        if (entity instanceof PlayerEntity) {
            return players.get();
        }
        return mobs.get() && entity instanceof MobEntity;
    }
}
