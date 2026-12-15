package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Entities;
import com.auralb.client.util.WorldRender;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class Tracer extends Module {

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 64.0, 8.0, 2048.0, 1.0, "m"));
    private final BoolSetting renderDistance = add(new BoolSetting("Infinite Range", true));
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
    public void onWorldRender(WorldRender.Frame frame) {
        if (mc().level == null || mc().player == null) {
            return;
        }
        Vec3 camera = frame.camera();
        double max = com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get());

        Vec3 start;
        if (startFrom.is("Feet")) {
            start = mc().player.position().add(0, 0.12, 0);
        } else {
            Vec3 look = Vec3.directionFromRotation(mc().player.getXRot(), mc().player.getYRot());
            start = camera.add(look.scale(offset.get()));
        }

        for (Entity entity : Entities.all()) {
            if (!(entity instanceof LivingEntity living) || entity == mc().player) {
                continue;
            }
            if (mc().player.distanceTo(entity) > max) {
                continue;
            }
            if (entity instanceof Player ? !players.get() : !(mobs.get() && entity instanceof Mob)) {
                continue;
            }

            Vec3 end = endAt.is("Eyes") ? living.getEyePosition() : entity.getBoundingBox().getCenter();
            int color = entity instanceof Player ? playerColor.getArgb() : mobColor.getArgb();
            frame.tracer(start, end, color, width.getFloat(), true);
        }
    }
}
