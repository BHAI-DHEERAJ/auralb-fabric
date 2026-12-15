package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.Entities;
import com.auralb.client.util.WorldRender;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * Highlights dropped items with a box, an optional tracer and a stack label.
 *
 * <p>Dropped items are entities, not blocks, so this walks the entity list instead of chunks
 * and skips anything the server has not let the client pick up yet only when asked to.
 */
public class ItemESP extends Module {

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 48.0, 4.0, 2048.0, 1.0, "m"));
    private final BoolSetting renderDistance = add(new BoolSetting("Infinite Range", true));
    private final NumberSetting minCount = add(new NumberSetting("Min Count", 1.0, 1.0, 64.0, 1.0));
    private final NumberSetting width = add(new NumberSetting("Outline Width", 1.6, 0.5, 4.0, 0.1));
    private final NumberSetting labelScale = add(new NumberSetting("Label Scale", 1.1, 0.6, 2.0, 0.05));
    private final BoolSetting box = add(new BoolSetting("Box", true));
    private final BoolSetting fill = add(new BoolSetting("Fill", false));
    private final BoolSetting tracer = add(new BoolSetting("Tracer", false));
    private final NumberSetting tracerWidth = add(new NumberSetting("Tracer Width", 1.2, 0.5, 5.0, 0.1));
    private final NumberSetting tracerOffset = add(new NumberSetting("Tracer Start", 0.6, 0.0, 3.0, 0.1));
    private final BoolSetting names = add(new BoolSetting("Names", true));
    private final BoolSetting counts = add(new BoolSetting("Stack Count", true));
    private final BoolSetting throughWalls = add(new BoolSetting("Through Walls", true));
    private final BoolSetting skipPickupDelay = add(new BoolSetting("Skip Pickup Delay", false));
    private final ColorSetting itemColor = add(new ColorSetting("Item Color", 0xFFFFD166));
    private final ColorSetting fillColor = add(new ColorSetting("Fill Color", 0x33FFD166));

    public ItemESP() {
        super("ItemESP", "Boxes, tracers and labels for dropped items.", Category.RENDER);
    }

    /** Point in front of the eyes where the tracer lines begin. */
    private Vec3 tracerStart(WorldRender.Frame frame, double offset) {
        Vec3 look = Vec3.directionFromRotation(mc().player.getXRot(), mc().player.getYRot());
        return frame.camera().add(look.scale(offset));
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (mc().level == null || mc().player == null) {
            return;
        }

        double max = com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get());
        boolean walls = throughWalls.get();
        int accent = itemColor.getArgb();
        int fillArgb = fillColor.getArgb();
        int min = minCount.getInt();

        for (Entity entity : Entities.all()) {
            if (!(entity instanceof ItemEntity drop)) {
                continue;
            }
            ItemStack stack = drop.getItem();
            if (stack.isEmpty() || stack.getCount() < min) {
                continue;
            }
            if (skipPickupDelay.get() && drop.hasPickUpDelay()) {
                continue;
            }

            double distance = mc().player.distanceTo(entity);
            if (distance > max) {
                continue;
            }

            AABB bounds = entity.getBoundingBox().inflate(0.12, 0.06, 0.12);

            if (box.get()) {
                frame.outline(bounds, accent, width.getFloat(), walls);
            }
            if (fill.get()) {
                frame.fill(bounds, fillArgb, walls);
            }
            if (tracer.get()) {
                frame.tracer(tracerStart(frame, tracerOffset.get()), entity.position(),
                        accent, tracerWidth.getFloat(), walls);
            }
            if (names.get()) {
                String name = stack.getHoverName().getString();
                if (counts.get() && stack.getCount() > 1) {
                    name = String.format(Locale.ROOT, "%s x%d", name, stack.getCount());
                }
                frame.label(entity.position().add(0, entity.getBbHeight() + 0.35, 0),
                        name, accent, labelScale.getFloat(), true);
            }
        }
    }
}
