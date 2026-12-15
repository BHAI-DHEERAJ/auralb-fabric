package com.auralb.client.command;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Module;
import com.auralb.client.module.modules.Baritone;
import com.auralb.client.module.modules.WalkTo;
import com.auralb.client.module.modules.Waypoint;
import com.auralb.client.util.KeyNames;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Dot commands typed into chat: {@code .bind <module> <key>}, {@code .go <x> <z>} and friends.
 *
 * <p>Messages starting with a dot are cancelled before they reach the server and handled locally.
 * Feedback goes to the action bar so it never spams chat.</p>
 */
public final class CommandManager {

    private CommandManager() {
    }

    public static void init() {
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (message == null || message.isEmpty() || message.charAt(0) != '.') {
                return true;
            }
            try {
                handle(message.substring(1));
            } catch (Throwable throwable) {
                reply("§c" + throwable.getMessage());
            }
            return false;
        });
    }

    public static void reply(String text) {
        Minecraft mc = Minecraft.getInstance();
        AuraLB.LOGGER.info("[AuraLB] {}", text);
        if (mc.gui != null) {
            mc.gui.hud.setOverlayMessage(Component.literal("§bAuraLB §7» §f" + text), false);
        }
    }

    private static void handle(String input) {
        String[] parts = input.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return;
        }
        switch (parts[0].toLowerCase(Locale.ROOT)) {
            case "bind" -> bind(parts);
            case "unbind" -> {
                Module module = module(parts, 1);
                if (module != null) {
                    module.setKeybind(Module.UNBOUND);
                    reply(module.getName() + " unbound");
                }
            }
            case "toggle" -> {
                Module module = module(parts, 1);
                if (module != null) {
                    module.toggle();
                    reply(module.getName() + " " + (module.isEnabled() ? "§aon" : "§coff"));
                }
            }
            case "go", "goto" -> go(parts);
            case "walkto", "walk", "wt" -> walkTo(parts);
            case "waypoint", "wp", "waypoints" -> waypoint(parts);
            case "stop" -> {
                Baritone baritone = AuraLB.get().getModuleManager().get(Baritone.class);
                if (baritone != null) {
                    baritone.stopWalking();
                }
                WalkTo walkTo = AuraLB.get().getModuleManager().get(WalkTo.class);
                if (walkTo != null) {
                    walkTo.stopWalking();
                }
                reply("Stopped walking");
            }
            case "help", "commands" -> help();
            default -> reply("Unknown command ." + parts[0] + " — try .help");
        }
    }

    /** Prints every dot command to chat, one line each. */
    private static void help() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            reply("Commands: bind, unbind, toggle, go, stop, help");
            return;
        }
        String[] lines = {
                "§bAuraLB §8· §7dot commands",
                "§f.bind <module> <key> §8- §7bind a module to a key",
                "§f.unbind <module> §8- §7remove a module bind",
                "§f.toggle <module> §8- §7switch a module on or off",
                "§f.go <x> <y> <z> §8- §7walk and mine to that block",
                "§f.walkto <x> <z> §8- §7walk straight to that point",
                "§f.waypoint §8- §7save a waypoint at your position",
                "§f.waypoint <x> <y> <z> [name] §8- §7save a waypoint",
                "§f.waypoint <name> §8- §7walk to a saved waypoint",
                "§f.waypoint list §8/ §f.waypoint remove <name> §8/ §f.waypoint clear",
                "§f.stop §8- §7stop the walker",
                "§f.help §8- §7this list"
        };
        for (String line : lines) {
            mc.player.sendSystemMessage(Component.literal(line));
        }
    }

    private static void bind(String[] parts) {
        Module module = module(parts, 1);
        if (module == null) {
            return;
        }
        if (parts.length < 3) {
            reply("Usage: .bind " + module.getName() + " <key>  —  " + KeyNames.hint());
            return;
        }
        // "unbind"/"none" clears the binding instead of failing on an unknown key.
        if (parts[2].equalsIgnoreCase("none") || parts[2].equalsIgnoreCase("unbind")) {
            module.setKeybind(Module.UNBOUND);
            reply(module.getName() + " unbound");
            return;
        }
        Integer code = KeyNames.resolve(parts[2]);
        if (code == null) {
            reply("Unknown key " + parts[2] + " — try " + KeyNames.hint());
            return;
        }
        module.setKeybind(code);
        reply(module.getName() + " bound to " + KeyNames.display(code));
    }

    private static Module module(String[] parts, int index) {
        if (parts.length <= index) {
            reply("Missing module name");
            return null;
        }
        Module module = AuraLB.get().getModuleManager().get(parts[index]);
        if (module == null) {
            reply("No module named " + parts[index]);
        }
        return module;
    }

    /**
     * {@code .waypoint <x> <y> <z> [name]} saves a position, {@code .waypoint <name>} walks to it,
     * and {@code list}, {@code remove <name>} and {@code clear} manage the list.
     */
    private static void waypoint(String[] parts) {
        Waypoint module = AuraLB.get().getModuleManager().get(Waypoint.class);
        if (module == null) {
            reply("Waypoint module missing");
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (parts.length < 2) {
            saveHere(module, null);
            return;
        }
        String action = parts[1].toLowerCase(Locale.ROOT);
        if (action.equals("here") || action.equals("add") || action.equals("set")) {
            saveHere(module, parts.length >= 3 ? parts[2] : null);
            return;
        }
        if (action.equals("list")) {
            if (module.entries().isEmpty()) {
                reply("No waypoints yet");
                return;
            }
            if (mc.player == null) {
                reply(module.entries().size() + " waypoints saved");
                return;
            }
            for (Waypoint.Entry entry : module.entries()) {
                mc.player.sendSystemMessage(Component.literal("§b" + entry.name + " §7- §f"
                        + entry.x + " " + entry.y + " " + entry.z));
            }
            return;
        }
        if (action.equals("remove") || action.equals("del") || action.equals("delete")) {
            if (parts.length < 3) {
                reply("Usage: .waypoint remove <name>");
                return;
            }
            reply(module.remove(parts[2]) ? "Removed " + parts[2] : "No waypoint named " + parts[2]);
            return;
        }
        if (action.equals("clear")) {
            module.clear();
            reply("All waypoints cleared");
            return;
        }
        if (mc.player == null) {
            reply("Join a world first");
            return;
        }

        // Coordinates first: .waypoint <x> <y> <z> [name]
        if (isNumber(parts[1])) {
            if (parts.length < 4) {
                reply("Usage: .waypoint <x> <y> <z> [name]");
                return;
            }
            try {
                int x = Integer.parseInt(parts[1]);
                int y = Integer.parseInt(parts[2]);
                int z = Integer.parseInt(parts[3]);
                String name = parts.length >= 5 ? parts[4] : "Waypoint " + (module.entries().size() + 1);
                saveWaypoint(module, name, x, y, z);
            } catch (NumberFormatException exception) {
                reply("Coordinates must be whole numbers");
            }
            return;
        }

        // Name first: .waypoint <name> <x> <y> <z>
        if (parts.length >= 5 && isNumber(parts[2]) && isNumber(parts[3]) && isNumber(parts[4])) {
            try {
                saveWaypoint(module, parts[1], Integer.parseInt(parts[2]),
                        Integer.parseInt(parts[3]), Integer.parseInt(parts[4]));
            } catch (NumberFormatException exception) {
                reply("Coordinates must be whole numbers");
            }
            return;
        }

        // Name only: walk to it.
        Waypoint.Entry entry = module.get(parts[1]);
        if (entry == null) {
            reply("No waypoint named " + parts[1]);
            return;
        }
        Baritone baritone = AuraLB.get().getModuleManager().get(Baritone.class);
        if (baritone == null) {
            reply("Baritone module missing");
            return;
        }
        baritone.setGoal(new BlockPos(entry.x, entry.y, entry.z));
        reply("Walking to " + entry.name);
    }

    private static void saveHere(Waypoint module, String name) {
        Waypoint.Entry entry = module.setHere(name);
        if (entry == null) {
            reply("Join a world first");
            return;
        }
        if (!module.isEnabled()) {
            module.setEnabled(true);
        }
        reply("Waypoint " + entry.name + " at " + entry.x + " " + entry.y + " " + entry.z);
    }

    private static void saveWaypoint(Waypoint module, String name, int x, int y, int z) {
        module.set(name, x, y, z);
        if (!module.isEnabled()) {
            module.setEnabled(true);
        }
        reply("Waypoint " + name + " at " + x + " " + y + " " + z);
    }

    private static boolean isNumber(String text) {
        try {
            Integer.parseInt(text);
            return true;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private static void go(String[] parts) {
        if (parts.length < 3) {
            reply("Usage: .go <x> <z> or .go <x> <y> <z>");
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            reply("Join a world first");
            return;
        }
        try {
            int x = Integer.parseInt(parts[1]);
            int y;
            int z;
            if (parts.length >= 4) {
                y = Integer.parseInt(parts[2]);
                z = Integer.parseInt(parts[3]);
            } else {
                y = mc.player.getBlockY();
                z = Integer.parseInt(parts[2]);
            }
            Baritone baritone = AuraLB.get().getModuleManager().get(Baritone.class);
            if (baritone == null) {
                reply("Baritone module missing");
                return;
            }
            baritone.setGoal(new BlockPos(x, y, z));
            reply("Walking to " + x + " " + y + " " + z);
        } catch (NumberFormatException exception) {
            reply("Coordinates must be whole numbers");
        }
    }

    /** Plain walker: no path search, no mining. */
    private static void walkTo(String[] parts) {
        if (parts.length < 3) {
            reply("Usage: .walkto <x> <z>");
            return;
        }
        if (Minecraft.getInstance().player == null) {
            reply("Join a world first");
            return;
        }
        WalkTo walkTo = AuraLB.get().getModuleManager().get(WalkTo.class);
        if (walkTo == null) {
            reply("WalkTo module missing");
            return;
        }
        try {
            int x = Integer.parseInt(parts[1]);
            int z = Integer.parseInt(parts[2]);
            walkTo.setTarget(x, z);
            reply("Walking straight to " + x + " " + z);
        } catch (NumberFormatException exception) {
            reply("Coordinates must be whole numbers");
        }
    }
}
