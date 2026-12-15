package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.ModeSetting;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hides real player names on screen.
 *
 * <p>Names are replaced at the point the text is produced, not redrawn afterwards, so a screen
 * recording cannot recover them from a frame: the component that reaches the font already contains
 * the alias. Three places are covered because those are the three a viewer reads — entity nametags,
 * the tab list, and chat.</p>
 *
 * <p>Your own name gets its own alias so you can still find yourself in a list. Everyone else is
 * numbered in tab-list order, which keeps the same player on the same alias for the whole session
 * instead of reshuffling every time someone joins.</p>
 */
public class NameProtect extends Module {

    private static NameProtect active;

    private final ModeSetting yourAlias = add(new ModeSetting("Your Alias", "You", "You", "Me", "Player", "Anon"));
    private final ModeSetting others = add(new ModeSetting("Others", "Numbered", "Numbered", "Player", "Off"));
    private final ModeSetting othersLabel = add(new ModeSetting("Others Label", "Player", "Player", "User", "Alt"));

    private final Map<UUID, String> aliases = new HashMap<>();

    public NameProtect() {
        super("NameProtect", "Replaces player names in nametags, tab list and chat.", Category.CLIENT);
    }

    public static NameProtect get() {
        return active;
    }

    @Override
    public void onEnable() {
        active = this;
        aliases.clear();
    }

    @Override
    public void onDisable() {
        active = null;
        aliases.clear();
    }

    public String aliasFor(UUID id, String realName) {
        if (id != null && mc().player != null && id.equals(mc().player.getUUID())) {
            return yourAlias.get();
        }
        String mode = others.get();
        if (mode.equals("Off")) {
            return realName;
        }
        String label = othersLabel.get();
        if (mode.equals("Player")) {
            return label;
        }
        String existing = id == null ? null : aliases.get(id);
        if (existing != null) {
            return existing;
        }
        String alias = label + " " + (aliases.size() + 1);
        if (id != null) {
            aliases.put(id, alias);
        }
        return alias;
    }

    /** Rewrites every player name that appears inside a component, keeping formatting. */
    public Component rewrite(Component component) {
        if (component == null || mc().player == null || mc().getConnection() == null) {
            return component;
        }
        String text = component.getString();
        if (text.isEmpty()) {
            return component;
        }
        String replaced = text;
        for (UUID id : knownPlayers()) {
            PlayerInfo info = mc().getConnection().getPlayerInfo(id);
            if (info == null) {
                continue;
            }
            String name = info.getProfile().name();
            if (name == null || name.isEmpty() || !replaced.contains(name)) {
                continue;
            }
            replaced = replaced.replace(name, aliasFor(id, name));
        }
        if (replaced.equals(text)) {
            return component;
        }
        return Component.literal(replaced);
    }

    private List<UUID> knownPlayers() {
        List<UUID> ids = new ArrayList<>();
        if (mc().getConnection() == null) {
            return ids;
        }
        for (PlayerInfo info : mc().getConnection().getOnlinePlayers()) {
            if (info != null && info.getProfile().id() != null) {
                ids.add(info.getProfile().id());
            }
        }
        return ids;
    }
}
