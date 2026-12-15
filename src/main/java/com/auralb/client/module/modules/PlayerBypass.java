package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ColorSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.util.ChunkActivity;
import com.auralb.client.util.WorldRender;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds players the server is hiding.
 *
 * <p>Vanish and simulation-distance tricks hide an entity, but they cannot hide what the entity
 * makes the server do. Beyond your simulation distance the server still ticks chunks for other
 * players, and every block it changes is sent to you — one chunk at a time, without the player who
 * caused it. This module reads that log and boxes chunks that changed further out than your own
 * simulation distance, which is the fingerprint of a player standing there.</p>
 *
 * <p>Notifications are rate limited per chunk, because a single hidden player can change a dozen
 * blocks in a second and a chat line each would be useless.</p>
 */
public class PlayerBypass extends Module {

    private final NumberSetting minChunks = add(new NumberSetting("Min Distance", 12.0, 2.0, 64.0, 1.0, " chunks"));
    private final NumberSetting maxChunks = add(new NumberSetting("Max Distance", 64.0, 4.0, 128.0, 1.0, " chunks"));
    private final NumberSetting minHits = add(new NumberSetting("Min Changes", 2.0, 1.0, 50.0, 1.0));
    private final BoolSetting notify = add(new BoolSetting("Notify", true));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFFFF3B30));
    private final ColorSetting tracerColor = add(new ColorSetting("Tracer Color", 0xFFFF3B30));

    private final List<ChunkActivity.Entry> suspects = new ArrayList<>();

    public PlayerBypass() {
        super("PlayerBypass", "Boxes far chunks that keep changing, which is where a hidden player is.",
                Category.RENDER);
    }

    @Override
    public void onEnable() {
        suspects.clear();
    }

    @Override
    public void onDisable() {
        suspects.clear();
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null) {
            suspects.clear();
            return;
        }
        int playerChunkX = mc().player.chunkPosition().x();
        int playerChunkZ = mc().player.chunkPosition().z();

        suspects.clear();
        for (ChunkActivity.Entry entry : ChunkActivity.entries()) {
            if (entry.hits() < minHits.get()) {
                continue;
            }
            double dx = entry.chunkX() - playerChunkX;
            double dz = entry.chunkZ() - playerChunkZ;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance < minChunks.get() || distance > maxChunks.get()) {
                continue;
            }
            suspects.add(entry);
        }
    }

    @Override
    public void onWorldRender(WorldRender.Frame frame) {
        if (suspects.isEmpty()) {
            return;
        }
        Vec3 start = frame.camera();
        int colour = color.getArgb();
        for (ChunkActivity.Entry entry : suspects) {
            double x0 = entry.chunkX() << 4;
            double z0 = entry.chunkZ() << 4;
            AABB box = new AABB(x0, mc().player.getY() - 48.0, z0,
                    x0 + 16.0, mc().player.getY() + 48.0, z0 + 16.0);
            Vec3 centre = new Vec3(x0 + 8.0, mc().player.getY(), z0 + 8.0);

            frame.outline(box, colour, 1.6f, true);
            frame.line(start, centre, tracerColor.getArgb(), 1.2f, true);

            int metres = (int) Math.round(start.distanceTo(centre));
            frame.label(centre.add(0, 6.0, 0), "player? " + metres + "m", colour, 1.0f, true);

            if (notify.get()) {
                announce(entry, metres);
            }
        }
    }

    /** One chat line per chunk, so a busy hidden player does not flood the chat. */
    private void announce(ChunkActivity.Entry entry, int metres) {
        String key = entry.chunkX() + "," + entry.chunkZ();
        if (key.equals(lastKey) && System.currentTimeMillis() - lastAt < 15000L) {
            return;
        }
        if (!key.equals(lastKey)) {
            lastKey = key;
            lastAt = System.currentTimeMillis();
            CommandManager.reply("PlayerBypass: activity at " + entry.chunkX() * 16 + " "
                    + entry.chunkZ() * 16 + " (" + metres + "m)");
        }
    }

    private String lastKey = "";
    private long lastAt;
}
