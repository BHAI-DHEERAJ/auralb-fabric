package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.WorldRenderUtil;
import net.minecraft.client.render.Camera;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public class Tracer extends Module {

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 64.0, 8.0, 256.0, 1.0, "m"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", false));
    private final NumberSetting width = add(new NumberSetting("Width", 1.2, 0.5, 3.0, 0.1));
    private final NumberSetting offset = add(new NumberSetting("Start Offset", 0.8, 0.0, 3.0, 0.1));
    private final ModeSetting startFrom = add(new ModeSetting("Start", "Center", "Center", "Feet"));
    private final ModeSetting endAt = add(new ModeSetting("End", "Eyes", "Eyes", "Center"));
    private final ColorSetting playerColor = add(new ColorSetting("Player Color", 0xFF7AA2FF));
    private final ColorSetting mobColor = add(new ColorSetting("Mob Color", 0xFFFF8A80));

    public Tracer() {
        super("Tracer", "Lines from your crosshair to tracked entities.", Category.RENDER);
    }

    @Override
    public void onWorldRender(WorldRenderContext context) {
        if (mc().world == null || mc().player == null) {
            return;
        }
        Camera camera = context.camera();
        Vec3d cameraPos = camera.getPos();
        double max = maxDistance.get();

        Vec3d start;
        if (startFrom.is("Feet") && mc().player != null) {
            start = mc().player.getPos().add(0, 0.12, 0);
        } else {
            Vec3d look = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
            start = cameraPos.add(look.multiply(offset.get()));
        }

        MatrixStack matrices = context.matrixStack();
        matrices.push();
        matrices.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

        for (Entity entity : mc().world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || entity == mc().player) {
                continue;
            }
            if (mc().player.distanceTo(entity) > max) {
                continue;
            }
            if (entity instanceof PlayerEntity ? !players.get() : !(mobs.get() && entity instanceof MobEntity)) {
                continue;
            }

            Vec3d end;
            if (endAt.is("Eyes")) {
                end = living.getEyePos();
            } else {
                end = living.getBoundingBox().getCenter();
            }

            int color = entity instanceof PlayerEntity ? playerColor.getArgb() : mobColor.getArgb();
            WorldRenderUtil.line(matrices, start, end, color, width.getFloat());
        }

        matrices.pop();
    }
}
