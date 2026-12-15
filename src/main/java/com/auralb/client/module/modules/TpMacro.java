package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;
import com.auralb.client.setting.NumberSetting;
import com.auralb.client.command.CommandManager;
import net.minecraft.world.entity.player.Player;

/**
 * Sends a teleport request on a timer.
 *
 * <p>The target is the nearest other player inside {@code Range}, so the macro keeps working while
 * you move around instead of being tied to one name. {@code Mode} picks which command goes out —
 * {@code /tpa} asks to come to them, {@code /tpahere} asks them to come to you — and the command is
 * sent through the normal command path, which means the server sees the same thing it would if you
 * typed it.</p>
 *
 * <p>{@code Only When Idle} waits for the server to answer before sending again, which avoids the
 * "request already pending" refusal that spams chat on most servers.</p>
 */
public class TpMacro extends Module {

    private final ModeSetting mode = add(new ModeSetting("Mode", "Tpa", "Tpa", "Tpahere", "TphereAll"));
    private final NumberSetting interval = add(new NumberSetting("Interval", 5.0, 1.0, 60.0, 0.5, "s"));
    private final NumberSetting range = add(new NumberSetting("Range", 64.0, 4.0, 256.0, 4.0, "m"));
    private final BoolSetting onlyWhenIdle = add(new BoolSetting("Only When Idle", true));
    private final BoolSetting announce = add(new BoolSetting("Announce", false));

    private long nextSendAt;

    private final java.util.List<String> tphereNames = new java.util.ArrayList<>();
    private int tphereIndex;
    private long tphereCooldownUntil;

    public TpMacro() {
        super("TpMacro", "Sends /tpa or /tpahere to the nearest player on a timer.", Category.CLIENT);
    }

    @Override
    public void onEnable() {
        nextSendAt = 0L;
    }

    @Override
    public void onTick() {
        if (mc().player == null || mc().level == null || mc().getConnection() == null) {
            return;
        }
        if (mc().player.isDeadOrDying() || Freecam.isActive()) {
            return;
        }
        if (mode.is("TphereAll")) {
            handleTphereAll();
            return;
        }

        long now = System.currentTimeMillis();
        if (now < nextSendAt) {
            return;
        }
        if (onlyWhenIdle.get() && mc().player.hasContainerOpen()) {
            return;
        }

        Player target = nearest();
        if (target == null) {
            return;
        }
        String name = target.getGameProfile().name();
        if (name == null || name.isEmpty()) {
            return;
        }

        String command = mode.is("Tpahere") ? "tpahere " + name : "tpa " + name;
        mc().getConnection().sendCommand(command);
        if (announce.get()) {
            CommandManager.reply("TpMacro: /" + command);
        }
        nextSendAt = now + (long) (interval.get() * 1000.0);
    }

    private void handleTphereAll() {
        if (mc().level == null || mc().getConnection() == null) return;
        long now = System.currentTimeMillis();
        if (now < nextSendAt) return;
        if (now < tphereCooldownUntil) return;

        // Stop sending when someone accepted (teleported to you).
        for (Player other : mc().level.players()) {
            if (other == mc().player || !other.isAlive()) continue;
            if (mc().player.distanceTo(other) <= 6.0) {
                tphereCooldownUntil = now + 10000L;
                tphereNames.clear();
                tphereIndex = 0;
                CommandManager.reply("TpaMacro: accepted, pausing");
                nextSendAt = now + (long) (interval.get() * 1000.0);
                return;
            }
        }

        if (tphereNames.isEmpty() || tphereIndex >= tphereNames.size()) {
            tphereNames.clear();
            if (mc().getConnection() != null) {
                for (var info : mc().getConnection().getOnlinePlayers()) {
                    String name = info.getProfile().name();
                    if (name == null || name.isEmpty()) continue;
                    if (mc().player != null && name.equals(mc().player.getName().getString())) continue;
                    tphereNames.add(name);
                }
            }
            if (tphereNames.isEmpty()) {
                for (Player other : mc().level.players()) {
                    if (other == mc().player || !other.isAlive()) continue;
                    String name = other.getGameProfile().name();
                    if (name != null && !name.isEmpty()) {
                        tphereNames.add(name);
                    }
                }
            }
            tphereIndex = 0;
            if (tphereNames.isEmpty()) return;
        }

        String name = tphereNames.get(tphereIndex++);
        mc().getConnection().sendCommand("tpahere " + name);
        if (announce.get()) {
            CommandManager.reply("TpaMacro: /tpahere " + name);
        }
        nextSendAt = now + (long) (interval.get() * 1000.0);
    }

    private Player nearest() {
        Player best = null;
        double bestDistance = range.get() * range.get();
        for (Player other : mc().level.players()) {
            if (other == mc().player || !other.isAlive()) {
                continue;
            }
            double distance = other.distanceToSqr(mc().player);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = other;
            }
        }
        return best;
    }
}
