package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ColorUtil;
import com.auralb.client.util.TextRender;
import com.auralb.client.util.WorldRenderUtil;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BrewingStandBlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.DispenserBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class StorageESP extends Module {

    private enum Kind { CHEST, SHULKER, FURNACE, SPAWNER, OTHER }

    private record Entry(BlockPos pos, Kind kind) {
    }

    private final NumberSetting maxDistance = add(new NumberSetting("Max Distance", 64.0, 8.0, 256.0, 1.0, "m"));
    private final BoolSetting chests = add(new BoolSetting("Chests", true));
    private final BoolSetting shulkers = add(new BoolSetting("Shulkers", true));
    private final BoolSetting furnaces = add(new BoolSetting("Furnaces", true));
    private final BoolSetting spawners = add(new BoolSetting("Spawners", true));
    private final BoolSetting other = add(new BoolSetting("Other", true));
    private final BoolSetting boxes = add(new BoolSetting("Boxes", true));
    private final BoolSetting fill = add(new BoolSetting("Fill", true));
    private final BoolSetting labels = add(new BoolSetting("Labels", false));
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
        if (mc().world == null || mc().player == null) {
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
        if (mc().world == null || mc().player == null) {
            return;
        }
        double max = maxDistance.get();
        int radius = (int) Math.ceil(max / 16.0) + 1;
        ChunkPos center = mc().player.getChunkPos();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                WorldChunk chunk = mc().world.getChunk(center.x + dx, center.z + dz);
                if (chunk == null) {
                    continue;
                }
                for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                    BlockPos pos = entry.getKey();
                    if (mc().player.getPos().squaredDistanceTo(Vec3d.ofCenter(pos)) > max * max) {
                        continue;
                    }
                    Kind kind = classify(entry.getValue());
                    if (kind != null && enabled(kind)) {
                        entries.add(new Entry(pos.toImmutable(), kind));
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
        if (blockEntity instanceof MobSpawnerBlockEntity) {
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
    public void onWorldRender(WorldRenderContext context) {
        if (entries.isEmpty()) {
            return;
        }
        Vec3d camera = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        for (Entry entry : entries) {
            Box bounds = new Box(entry.pos()).contract(0.02);
            int accent = color(entry.kind());
            if (boxes.get()) {
                WorldRenderUtil.outline(matrices, bounds, accent, 1.5f);
            }
            if (fill.get()) {
                WorldRenderUtil.fill(matrices, bounds, ColorUtil.withAlpha(accent, 0.18f));
            }
        }

        matrices.pop();

        if (labels.get()) {
            double labelRange = Math.min(40.0, maxDistance.get());
            for (Entry entry : entries) {
                if (mc().player != null && mc().player.getPos()
                        .squaredDistanceTo(Vec3d.ofCenter(entry.pos())) > labelRange * labelRange) {
                    continue;
                }
                String name = switch (entry.kind()) {
                    case CHEST -> "Chest";
                    case SHULKER -> "Shulker";
                    case FURNACE -> "Furnace";
                    case SPAWNER -> "Spawner";
                    case OTHER -> "Container";
                };
                TextRender.billboard(matrices, context.camera(),
                        Vec3d.ofCenter(entry.pos()).add(0, 0.9, 0),
                        Text.literal(name), color(entry.kind()), 1.0f, true);
            }
        }
    }
}
