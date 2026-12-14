package com.auralb.client.module.modules;

import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.NumberSetting;
import net.minecraft.network.chat.Component;

public class AutoQuiz extends Module {

    private final BoolSetting onlyFirstToType = add(new BoolSetting("Only 'first to type'", true));
    private final NumberSetting delay = add(new NumberSetting("Send Delay", 2.0, 0.0, 20.0, 1.0, "ticks"));

    private static String pendingAnswer = null;
    private static int pendingTicks = 0;

    public AutoQuiz() {
        super("AutoQuiz", "Detects quiz messages and types the answer.", Category.CLIENT);
    }

    @Override
    public void onTick() {
        if (!isEnabled() || mc().player == null || mc().getConnection() == null) {
            pendingAnswer = null;
            pendingTicks = 0;
            return;
        }
        if (pendingAnswer == null) {
            return;
        }
        pendingTicks--;
        if (pendingTicks > 0) {
            return;
        }
        try {
            mc().getConnection().sendChat(pendingAnswer);
        } catch (Throwable ignored) {
        }
        pendingAnswer = null;
        pendingTicks = 0;
    }

    /** Called from the global chat listener. */
    public static void handle(Component message) {
        com.auralb.client.AuraLB client = com.auralb.client.AuraLB.get();
        if (client == null) {
            return;
        }
        AutoQuiz module = client.getModuleManager().get(AutoQuiz.class);
        if (module == null || !module.isEnabled()) {
            return;
        }
        String text = message.getString();
        String answer = module.parse(text);
        if (answer == null || answer.isEmpty()) {
            return;
        }
        pendingAnswer = answer;
        pendingTicks = Math.max(1, module.delay.getInt());
    }

    private String parse(String text) {
        String lower = text.toLowerCase();
        boolean hasFirstToType = lower.contains("first to type");
        if (onlyFirstToType.get() && !hasFirstToType) {
            return null;
        }
        int idx = lower.indexOf("first to type");
        if (idx < 0) {
            idx = lower.indexOf("type");
        }
        if (idx < 0) {
            return null;
        }
        String rest = text.substring(idx);

        // Quoted answer.
        int q1 = rest.indexOf('"');
        if (q1 >= 0) {
            int q2 = rest.indexOf('"', q1 + 1);
            if (q2 > q1) {
                return rest.substring(q1 + 1, q2).trim();
            }
        }
        int s1 = rest.indexOf('\'');
        if (s1 >= 0) {
            int s2 = rest.indexOf('\'', s1 + 1);
            if (s2 > s1) {
                return rest.substring(s1 + 1, s2).trim();
            }
        }

        // Otherwise take the first word after "type".
        String after = rest.replaceFirst("(?i)first\\s+to\\s+type", "").trim();
        after = after.replaceFirst("(?i)^type\\s*[:\\-]?\\s*", "").trim();
        if (after.isEmpty()) {
            return null;
        }
        String[] parts = after.split("\\s+");
        String candidate = parts[0].replaceAll("[^a-zA-Z0-9]", "");
        return candidate.isEmpty() ? null : candidate;
    }
}