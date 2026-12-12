package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import net.minecraft.client.Camera;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Set;

/**
 * XRay: every block that is not on the list renders as air, so the underground reads as a
 * wireframe of ore against the sky.
 *
 * <p>Block geometry is not drawn per frame — chunk sections are baked once and cached, in both
 * vanilla and Sodium (Sodium's meshing task calls {@code BlockState.getRenderShape}), so hiding
 * is done at the one point every renderer agrees on: {@code BlockStateBase.getRenderShape}
 * returning {@link net.minecraft.world.level.block.RenderShape#INVISIBLE}, plus
 * {@code isSolidRender} returning false so a hidden block stops culling the faces of the ore
 * next to it.
 *
 * <p>Because the cache is baked, toggling the module (or a block filter) rebuilds compiled
 * geometry through {@code LevelRenderer.invalidateCompiledGeometry}. Without that the change
 * would only appear in chunks you fly into.
 */
public class XRay extends Module {

    private static volatile boolean active;
    private static volatile Set<Block> visible = Set.of();
    private static volatile boolean taggedOres;

    private final BoolSetting diamond = add(new BoolSetting("Diamond", true));
    private final BoolSetting emerald = add(new BoolSetting("Emerald", true));
    private final BoolSetting gold = add(new BoolSetting("Gold", true));
    private final BoolSetting iron = add(new BoolSetting("Iron", true));
    private final BoolSetting ancientDebris = add(new BoolSetting("Ancient Debris", true));
    private final BoolSetting redstone = add(new BoolSetting("Redstone", false));
    private final BoolSetting lapis = add(new BoolSetting("Lapis", false));
    private final BoolSetting coal = add(new BoolSetting("Coal", false));
    private final BoolSetting copper = add(new BoolSetting("Copper", false));
    private final BoolSetting quartz = add(new BoolSetting("Nether Quartz", false));
    private final BoolSetting containers = add(new BoolSetting("Chests", true));
    private final BoolSetting spawners = add(new BoolSetting("Spawners", true));
    private final BoolSetting otherOres = add(new BoolSetting("Other Ores", true));
    private final BoolSetting hideAll = add(new BoolSetting("Hide Everything Else", true));

    /** Tracks the filter signature so a settings change can trigger a rebuild exactly once. */
    private int lastSignature = -1;

    public XRay() {
        super("XRay", "Hides everything except the blocks you came for.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        lastSignature = -1;
    }

    @Override
    public void onDisable() {
        lastSignature = -1;
        active = false;
        visible = Set.of();
        taggedOres = false;
        rebuildGeometry();
    }

    @Override
    public void onTick() {
        int signature = signature();
        if (signature == lastSignature) {
            return;
        }
        lastSignature = signature;
        if (!isEnabled()) {
            return;
        }
        refresh();
        if (active && mc().level != null) {
            rebuildGeometry();
        }
    }

    private int signature() {
        int sig = 1;
        sig = sig * 31 + (diamond.get() ? 1 : 0);
        sig = sig * 31 + (emerald.get() ? 1 : 0);
        sig = sig * 31 + (gold.get() ? 1 : 0);
        sig = sig * 31 + (iron.get() ? 1 : 0);
        sig = sig * 31 + (ancientDebris.get() ? 1 : 0);
        sig = sig * 31 + (redstone.get() ? 1 : 0);
        sig = sig * 31 + (lapis.get() ? 1 : 0);
        sig = sig * 31 + (coal.get() ? 1 : 0);
        sig = sig * 31 + (copper.get() ? 1 : 0);
        sig = sig * 31 + (quartz.get() ? 1 : 0);
        sig = sig * 31 + (containers.get() ? 1 : 0);
        sig = sig * 31 + (spawners.get() ? 1 : 0);
        sig = sig * 31 + (otherOres.get() ? 1 : 0);
        sig = sig * 31 + (hideAll.get() ? 1 : 0);
        return sig;
    }

    /** Rebuilds the static filter the render threads read. Called on enable and on any change. */
    private void refresh() {
        if (!isEnabled()) {
            active = false;
            return;
        }

        Set<Block> allowed = new HashSet<>(64);

        if (diamond.get()) {
            allowed.add(Blocks.DIAMOND_ORE);
            allowed.add(Blocks.DEEPSLATE_DIAMOND_ORE);
        }
        if (emerald.get()) {
            allowed.add(Blocks.EMERALD_ORE);
            allowed.add(Blocks.DEEPSLATE_EMERALD_ORE);
        }
        if (gold.get()) {
            allowed.add(Blocks.GOLD_ORE);
            allowed.add(Blocks.DEEPSLATE_GOLD_ORE);
            allowed.add(Blocks.NETHER_GOLD_ORE);
        }
        if (iron.get()) {
            allowed.add(Blocks.IRON_ORE);
            allowed.add(Blocks.DEEPSLATE_IRON_ORE);
        }
        if (ancientDebris.get()) {
            allowed.add(Blocks.ANCIENT_DEBRIS);
        }
        if (redstone.get()) {
            allowed.add(Blocks.REDSTONE_ORE);
            allowed.add(Blocks.DEEPSLATE_REDSTONE_ORE);
        }
        if (lapis.get()) {
            allowed.add(Blocks.LAPIS_ORE);
            allowed.add(Blocks.DEEPSLATE_LAPIS_ORE);
        }
        if (coal.get()) {
            allowed.add(Blocks.COAL_ORE);
            allowed.add(Blocks.DEEPSLATE_COAL_ORE);
        }
        if (copper.get()) {
            allowed.add(Blocks.COPPER_ORE);
            allowed.add(Blocks.DEEPSLATE_COPPER_ORE);
        }
        if (quartz.get()) {
            allowed.add(Blocks.NETHER_QUARTZ_ORE);
        }
        if (spawners.get()) {
            allowed.add(Blocks.SPAWNER);
        }

        if (containers.get()) {
            // Name-based so every shulker colour and any modded chest variant is covered.
            for (Block block : BuiltInRegistries.BLOCK) {
                String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
                if (path.contains("chest") || path.contains("shulker_box") || path.equals("barrel")) {
                    allowed.add(block);
                }
            }
        }

        if (hideAll.get()) {
            visible = allowed;
            taggedOres = otherOres.get();
        } else {
            // Filter off: nothing is hidden, the module is a no-op so it can be left bound.
            visible = Set.of();
            taggedOres = false;
        }
        active = hideAll.get();
    }

    private void rebuildGeometry() {
        if (mc().level == null || mc().options == null || mc().gameRenderer == null) {
            return;
        }
        Camera camera = mc().gameRenderer.mainCamera();
        mc().levelRenderer.invalidateCompiledGeometry(mc().level, mc().options, camera, mc().getBlockColors());
    }

    // ---------------------------------------------------------------- render hook

    /** Read from the chunk build threads: true means this state must not be drawn. */
    public static boolean hides(BlockState state) {
        if (!active) {
            return false;
        }
        if (state.isAir()) {
            return false;
        }
        Block block = state.getBlock();
        if (visible.contains(block)) {
            return false;
        }
        if (taggedOres && state.is(BlockTags.ORES, snapshot -> true)) {
            return false;
        }
        return true;
    }
}
