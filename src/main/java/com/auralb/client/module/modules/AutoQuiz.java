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
            // Still try math/unscramble even if not "first to type".
        }

        // 1. "first to type X"
        int idx = lower.indexOf("first to type");
        if (idx >= 0) {
            String rest = text.substring(idx);
            String ans = extractQuotedOrWord(rest);
            if (ans != null) {
                return ans;
            }
        }

        // 2. Math expressions.
        String math = tryMath(text);
        if (math != null) {
            return math;
        }

        // 3. Unscramble.
        if (lower.contains("unscramble") || lower.contains("scramble")) {
            String scrambled = extractAfterKeyword(text, "unscramble");
            if (scrambled == null) {
                scrambled = extractAfterKeyword(text, "scramble");
            }
            if (scrambled != null) {
                String w = unscramble(scrambled);
                if (w != null) {
                    return w;
                }
            }
        }

        // 4. Generic "type the word: X" / "answer: X".
        for (String kw : new String[]{"type the word", "type word", "answer", "type"}) {
            if (lower.contains(kw)) {
                String rest = text.substring(lower.indexOf(kw));
                String ans = extractQuotedOrWord(rest);
                if (ans != null) {
                    // If the extracted token looks scrambled, try unscramble.
                    String u = unscramble(ans);
                    return u != null ? u : ans;
                }
            }
        }

        // 5. Last resort: any token that unscrambles to a known word.
        for (String token : text.split("\\s+")) {
            String clean = token.replaceAll("[^a-zA-Z]", "");
            if (clean.length() >= 3) {
                String u = unscramble(clean);
                if (u != null) {
                    return u;
                }
            }
        }

        return null;
    }

    private String extractQuotedOrWord(String rest) {
        int q1 = rest.indexOf('"');
        if (q1 >= 0) {
            int q2 = rest.indexOf('"', q1 + 1);
            if (q2 > q1) {
                String v = rest.substring(q1 + 1, q2).trim();
                if (!v.isEmpty()) {
                    return v;
                }
            }
        }
        int s1 = rest.indexOf('\'');
        if (s1 >= 0) {
            int s2 = rest.indexOf('\'', s1 + 1);
            if (s2 > s1) {
                String v = rest.substring(s1 + 1, s2).trim();
                if (!v.isEmpty()) {
                    return v;
                }
            }
        }
        String after = rest.replaceFirst("(?i)first\\s+to\\s+type", "").trim();
        after = after.replaceFirst("(?i)^type(\\s+the\\s+word)?\\s*[:\\-]?\\s*", "").trim();
        after = after.replaceFirst("(?i)^answer\\s*[:\\-]?\\s*", "").trim();
        if (after.isEmpty()) {
            return null;
        }
        String[] parts = after.split("\\s+");
        String candidate = parts[0].replaceAll("[^a-zA-Z0-9]", "");
        return candidate.isEmpty() ? null : candidate;
    }

    private String extractAfterKeyword(String text, String keyword) {
        String lower = text.toLowerCase();
        int i = lower.indexOf(keyword.toLowerCase());
        if (i < 0) {
            return null;
        }
        String rest = text.substring(i + keyword.length()).trim();
        return extractQuotedOrWord(rest);
    }

    private String tryMath(String text) {
        // Find a math expression: digits with + - * / and parentheses.
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("[0-9][0-9\\s+\\-*/().]*[0-9)]")
                .matcher(text);
        String expr = null;
        while (m.find()) {
            String cand = m.group().trim();
            if (cand.matches(".*[+\\-*/].*")) {
                expr = cand;
                break;
            }
        }
        if (expr == null) {
            return null;
        }
        expr = expr.replaceAll("\\s+", "");
        try {
            double val = eval(expr);
            if (Double.isNaN(val) || Double.isInfinite(val)) {
                return null;
            }
            if (val == Math.floor(val) && Math.abs(val) < 1e12) {
                return String.valueOf((long) val);
            }
            return String.valueOf(val);
        } catch (Throwable t) {
            return null;
        }
    }

    // Simple recursive-descent arithmetic evaluator.
    private double eval(String s) {
        return new Object() {
            int pos = -1, ch;
            void nextChar() {
                ch = (++pos < s.length()) ? s.charAt(pos) : -1;
            }
            boolean eat(int charToEat) {
                while (ch == ' ') nextChar();
                if (ch == charToEat) {
                    nextChar();
                    return true;
                }
                return false;
            }
            double parse() {
                nextChar();
                double x = parseExpression();
                if (pos < s.length()) {
                    throw new RuntimeException("unexpected");
                }
                return x;
            }
            double parseExpression() {
                double x = parseTerm();
                for (;;) {
                    if (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }
            double parseTerm() {
                double x = parseFactor();
                for (;;) {
                    if (eat('*')) x *= parseFactor();
                    else if (eat('/')) x /= parseFactor();
                    else return x;
                }
            }
            double parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();
                double x;
                int startPos = this.pos;
                if (eat('(')) {
                    x = parseExpression();
                    eat(')');
                } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                    while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                    x = Double.parseDouble(s.substring(startPos, this.pos));
                } else {
                    throw new RuntimeException("unexpected char");
                }
                return x;
            }
        }.parse();
    }

    private static java.util.List<String> DICTIONARY = null;

    private java.util.List<String> dictionary() {
        if (DICTIONARY != null) {
            return DICTIONARY;
        }
        java.util.Set<String> set = new java.util.TreeSet<>();
        try {
            for (net.minecraft.resources.Identifier key : net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet()) {
                String p = key.getPath();
                set.add(p.replace('_', ' '));
                set.add(p);
            }
        } catch (Throwable ignored) {
        }
        try {
            for (net.minecraft.resources.Identifier key : net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet()) {
                String p = key.getPath();
                set.add(p.replace('_', ' '));
                set.add(p);
            }
        } catch (Throwable ignored) {
        }
        // Common words fallback.
        for (String w : new String[]{"book", "obsidian", "diamond", "stone", "water", "lava", "grass", "dirt", "wood", "iron", "gold", "redstone", "coal", "emerald", "apple", "sword", "pickaxe", "axe", "shovel", "bow", "arrow", "torch", "chest", "furnace", "crafting", "table", "door", "glass", "wool", "clay", "sand", "gravel", "cobblestone"}) {
            set.add(w);
        }
        DICTIONARY = new java.util.ArrayList<>(set);
        return DICTIONARY;
    }

    private String unscramble(String scrambled) {
        if (scrambled == null) {
            return null;
        }
        String s = scrambled.toLowerCase().replaceAll("[^a-z]", "");
        if (s.length() < 2) {
            return null;
        }
        char[] arr = s.toCharArray();
        java.util.Arrays.sort(arr);
        String sorted = new String(arr);
        for (String word : dictionary()) {
            String w = word.toLowerCase().replaceAll("[^a-z]", "");
            if (w.length() != s.length()) {
                continue;
            }
            char[] warr = w.toCharArray();
            java.util.Arrays.sort(warr);
            if (new String(warr).equals(sorted)) {
                return word.trim();
            }
        }
        return null;
    }
}