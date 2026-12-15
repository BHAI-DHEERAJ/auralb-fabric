package com.auralb.client.module.modules;

import com.auralb.client.command.CommandManager;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Teleports with the server's random teleport command and watches for other players.
 *
 * <p>While the module is on it sends the RTP command again and again: overworld or nether, as the
 * command setting says. Each tick it checks the players of the current level. When a player is in
 * range, the module puts the name in chat and, if "Kick On Found" is on, disconnects the client
 * with the player name in the message. A client cannot remove a player from the server, so the
 * disconnect is the fastest reaction it can do.</p>
 */
public class RtpPlayerFinder extends Module {

    private final ModeSetting command = add(new ModeSetting("RTP Command", "/rtp overworld",
            "/rtp overworld", "/rtp nether", "/rtp end", "/rtp the_end", "/rtp", "/rtp world", "/wild"));
    private final NumberSetting playerRange = add(new NumberSetting("Player Range", 0.0, 0.0, 2048.0, 16.0, "m"));
    private final NumberSetting wait = add(new NumberSetting("Wait After Landing", 5.0, 1.0, 60.0, 1.0, "s"));
    private final NumberSetting timeout = add(new NumberSetting("RTP Timeout", 10.0, 2.0, 60.0, 1.0, "s"));
    private final BoolSetting kick = add(new BoolSetting("Kick On Found", true));
    private final BoolSetting walk = add(new BoolSetting("Walk After Landing", true));
    private final NumberSetting walkTicks = add(new NumberSetting("Walk Ticks", 5.0, 1.0, 40.0, 1.0, "ticks"));

    private Vec3 rtpStart;
    private boolean rtpSent;
    private int stateTicks;
    private boolean landed;
    private int noTeleport;

    public RtpPlayerFinder() {
        super("RtpPlayerFinder", "RTPs in the overworld or nether and kicks you with the name of a found player.",
                Category.WORLD);
    }

    @Override
    public void onEnable() {
        reset();
    }

    @Override
    public void onDisable() {
        releaseWalk();
        reset();
    }

    private void releaseWalk() {
        try {
            if (mc().options != null) {
                mc().options.keyUp.setDown(false);
            }
        } catch (Throwable ignored) {
        }
    }

    private void reset() {
        rtpStart = null;
        rtpSent = false;
        stateTicks = 0;
        landed = false;
        noTeleport = 0;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().getConnection() == null) {
            return;
        }
        if (mc().player.isDeadOrDying()) {
            return;
        }

        String found = nearestPlayer();
        if (found != null) {
            onFound(found);
            return;
        }

        stateTicks++;
        if (!rtpSent) {
            sendRtp();
            return;
        }

        if (!landed) {
            if (mc().player.position().distanceToSqr(rtpStart) > 1024.0) {
                landed = true;
                stateTicks = 0;
                noTeleport = 0;
                CommandManager.reply("Landed, watching for players");
                return;
            }
            if (stateTicks > timeout.get() * 20) {
                noTeleport++;
                if (noTeleport >= 3) {
                    CommandManager.reply("RTP does not move you: check the RTP Command setting");
                    setEnabled(false);
                    return;
                }
                // Not moved, but the area may still hold a player: scan from here.
                landed = true;
                stateTicks = 0;
                CommandManager.reply("No teleport, watching here");
            }
            return;
        }

        if (walk.get()) {
            int w = (int) Math.max(1, walkTicks.get());
            if (stateTicks == 1) {
                try { mc().options.keyUp.setDown(true); } catch (Throwable ignored) { }
            }
            if (stateTicks == w) {
                try { mc().options.keyUp.setDown(false); } catch (Throwable ignored) { }
            }
        }

        if (stateTicks > wait.get() * 20) {
            try { mc().options.keyUp.setDown(false); } catch (Throwable ignored) { }
            rtpSent = false;
            landed = false;
            stateTicks = 0;
        }
    }

    private void sendRtp() {
        String name = command.get();
        if (name.startsWith("/")) {
            name = name.substring(1);
        }
        rtpStart = mc().player.position();
        rtpSent = true;
        stateTicks = 0;
        if (mc().getConnection() != null) {
            mc().getConnection().sendCommand(name);
        }
        CommandManager.reply("RTP: /" + name);
    }

    private String nearestPlayer() {
        List<String> names = new ArrayList<>();
        double limit = playerRange.get();
        for (AbstractClientPlayer other : mc().level.players()) {
            if (other == mc().player || other.isSpectator() || other.isDeadOrDying()) {
                continue;
            }
            if (limit > 0.0 && mc().player.distanceToSqr(other) > limit * limit) {
                continue;
            }
            names.add(other.getName().getString());
        }
        if (names.isEmpty()) {
            return null;
        }
        return String.join(", ", names);
    }

    private void onFound(String names) {
        releaseWalk();
        CommandManager.reply("Found player: " + names);
        setEnabled(false);
        if (kick.get() && mc().getConnection() != null) {
            mc().getConnection().getConnection().disconnect(Component.literal("AuraLB: found player " + names));
        }
    }
}
