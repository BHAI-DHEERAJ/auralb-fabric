package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.WorldRender;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class StorageESP extends Module {

    private enum Kind { CHEST, SHULKER, FURNACE, SPAWNER, OTHER }

    private record Entry(BlockPos pos, Kind kind) {
    }

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 64.0, 8.0, 512.0, 1.0, "m"));
    private final BoolSetting renderDistance = add(new BoolSetting("Infinite Range", true));
    private final BoolSetting chests = add(new BoolSetting("Chests", true));
    private final BoolSetting shulkers = add(new BoolSetting("Shulkers", true));
    private final BoolSetting furnaces = add(new BoolSetting("Furnaces", true));
    private final BoolSetting spawners = add(new BoolSetting("Spawners", true));
    private final BoolSetting other = add(new BoolSetting("Other", true));
    private final BoolSetting boxes = add(new BoolSetting("Boxes", true));
    private final BoolSetting fill = add(new BoolSetting("Fill", true));
    private final BoolSetting labels = add(new BoolSetting("Labels", false));
    private final BoolSetting tracer = add(new BoolSetting("Tracer", false));
    private final NumberSetting tracerWidth = add(new NumberSetting("Tracer Width", 1.2, 0.5, 5.0, 0.1));
    private final NumberSetting tracerOffset = add(new NumberSetting("Tracer Start", 0.6, 0.0, 3.0, 0.1));
    private final BoolSetting tracerWalls = add(new BoolSetting("Tracer Through Walls", true));
    private final ColorSetting chestColor = add(new ColorSetting("Chest Color", 0xFFFFC857));
    private final ColorSetting shulkerColor = add(new ColorSetting("Shulker Color", 0xFFB388FF));
    private final ColorSetting furnaceColor = add(new ColorSetting("Furnace Color", 0xFFFF8A65));
    private final ColorSetting spawnerColor = add(new ColorSetting("Spawner Color", 0xFF64FFDA));

    private final List<Entry> entries = new ArrayList<>();
    private int scanTicks;

    public StorageESP() {
        super("StorageESP", "Highlights containers, spawners and other block entities.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        entries.clear();
        scanTicks = 0;
    }

    @Override
    public void onTick() {
        if (mc().level == null || mc().player == null) {
            entries.clear();
            return;
        }
        if (scanTicks-- <= 0 || entries.isEmpty()) {
            scan();
            scanTicks = 20;
        }
    }

    private void scan() {
        entries.clear();
        if (mc().level == null || mc().player == null) {
            return;
        }
        double max = com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get());
        int radius = com.auralb.client.util.Range.chunkRadius(renderDistance.get(), maxDistance.get());
        BlockPos center = mc().player.blockPosition();
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                LevelChunk chunk = mc().level.getChunkSource().getChunk(centerChunkX + dx, centerChunkZ + dz, false);
                if (chunk == null) {
                    continue;
                }
                for (Object key : chunk.getBlockEntities().keySet()) {
                    Object value = chunk.getBlockEntities().get(key);
                    if (!(key instanceof BlockPos pos) || !(value instanceof BlockEntity blockEntity)) {
                        continue;
                    }
                    if (mc().player.position().distanceToSqr(Vec3.atCenterOf(pos)) > max * max) {
                        continue;
                    }
                    Kind kind = classify(blockEntity);
                    if (kind != null && enabled(kind)) {
                        entries.add(new Entry(pos.immutable(), kind));
                    }
                }
            }
        }
    }

    private Kind classify(BlockEntity blockEntity) {
        if (blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity
                || blockEntity instanceof BarrelBlockEntity) {
            return Kind.CHEST;
        }
        if (blockEntity instanceof ShulkerBoxBlockEntity) {
            return Kind.SHULKER;
        }
        if (blockEntity instanceof AbstractFurnaceBlockEntity) {
            return Kind.FURNACE;
        }
        if (blockEntity instanceof SpawnerBlockEntity) {
            return Kind.SPAWNER;
        }
        if (blockEntity instanceof HopperBlockEntity || blockEntity instanceof DispenserBlockEntity
                || blockEntity instanceof BrewingStandBlockEntity || blockEntity instanceof BeaconBlockEntity) {
            return Kind.OTHER;
        }
        return null;
    }

    private boolean enabled(Kind kind) {
        return switch (kind) {
            case CHEST -> chests.get();
            case SHULKER -> shulkers.get();
            case FURNACE -> furnaces.get();
            case SPAWNER -> spawners.get();
            case OTHER -> other.get();
        };
    }

    private int color(Kind kind) {
        return switch (kind) {
            case CHEST -> chestColor.getArgb();
            case SHULKER -> shulkerColor.getArgb();
            case FURNACE -> furnaceColor.getArgb();
            case SPAWNER -> spawnerColor.getArgb();
            case OTHER -> ColorUtil.argb(255, 180, 200, 255);
        };
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (entries.isEmpty()) {
            return;
        }

        for (Entry entry : entries) {
            AABB bounds = new AABB(
                    entry.pos().getX(), entry.pos().getY(), entry.pos().getZ(),
                    entry.pos().getX() + 1.0, entry.pos().getY() + 1.0, entry.pos().getZ() + 1.0)
                    .contract(0.02, 0.02, 0.02);
            int accent = color(entry.kind());
            if (boxes.get()) {
                frame.outline(bounds, accent, 1.5f, true);
            }
            if (fill.get()) {
                frame.fill(bounds, ColorUtil.withAlpha(accent, 0.18f), true);
            }
        }

        if (tracer.get()) {
            Vec3 start = frame.camera().add(Vec3.directionFromRotation(mc().player.getXRot(),
                    mc().player.getYRot()).scale(tracerOffset.get()));
            for (Entry entry : entries) {
                frame.tracer(start, Vec3.atCenterOf(entry.pos()), color(entry.kind()),
                        tracerWidth.getFloat(), tracerWalls.get());
            }
        }

        if (labels.get()) {
            double labelRange = Math.min(40.0, com.auralb.client.util.Range.max(renderDistance.get(), maxDistance.get()));
            for (Entry entry : entries) {
                if (mc().player != null && mc().player.position()
                        .distanceToSqr(Vec3.atCenterOf(entry.pos())) > labelRange * labelRange) {
                    continue;
                }
                String name = switch (entry.kind()) {
                    case CHEST -> "Chest";
                    case SHULKER -> "Shulker";
                    case FURNACE -> "Furnace";
                    case SPAWNER -> "Spawner";
                    case OTHER -> "Container";
                };
                frame.label(Vec3.atCenterOf(entry.pos()).add(0, 0.9, 0),
                        name, color(entry.kind()), 1.0f, true);
            }
        }
    }
}
