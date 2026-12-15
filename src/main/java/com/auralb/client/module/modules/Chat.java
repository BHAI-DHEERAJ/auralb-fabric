package com.auralb.client.module.modules;

import com.auralb.client.AuraLB;
import com.auralb.client.module.Category;
import com.auralb.client.module.Module;
import com.auralb.client.setting.BoolSetting;
import com.auralb.client.setting.ModeSetting;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Outgoing chat wrapper.
 *
 * <p>Every chat line is rewritten before the packet is built: the suffix is appended
 * ({@code message | AuraLB | ofx}) and, when anti-slang is on, the blocked words get one character
 * replaced with {@code *} ({@code word} -> {@code w*rd}). The mask is index 1, which is what a
 * server-side word filter reads past while a person still reads the sentence.
 *
 * <p>Only plain chat goes through {@code MODIFY_CHAT}. Commands are untouched, so {@code /msg},
 * {@code /rtp} and every other slash command keep working with no tag stapled to them.
 */
public class Chat extends Module {

    /** Exactly one character is masked, at index 1, matching the requested shape. */
    private static final int MASK_INDEX = 1;

    private static final Pattern TOKEN = Pattern.compile("[A-Za-z]+");

    private static final Set<String> BLOCKED = Set.of(
            "ass", "asshole", "bastard", "bitch", "bollocks", "bullshit",
            "chink", "cock", "crap", "cunt",
            "damn", "dick", "dickhead", "douche",
            "fag", "faggot", "fuck", "fucker", "fucking",
            "goddamn",
            "jackass",
            "kike",
            "motherfucker",
            "nigga", "nigger",
            "piss", "prick", "pussy",
            "retard", "retarded",
            "shit", "shithead", "slut", "spic",
            "tranny", "twat",
            "wanker", "wetback", "whore");

    private final BoolSetting antiSlang = add(new BoolSetting("Anti Slang", true));
    private final BoolSetting suffix = add(new BoolSetting("Suffix", true));
    private final ModeSetting prefix = add(new ModeSetting("Prefix", "ofx",
            "ofx", "oll", "alb", "dhe", "6767"));

    public Chat() {
        super("Chat", "Tags outgoing chat and masks blocked words.", Category.CLIENT);
    }

    /** Registered on {@code ClientSendMessageEvents.MODIFY_CHAT}; returns the line to send. */
    public static String transform(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        AuraLB client = AuraLB.get();
        if (client == null || client.getModuleManager() == null) {
            return message;
        }
        Chat module = client.getModuleManager().get(Chat.class);
        if (module == null || !module.isEnabled()) {
            return message;
        }
        String out = message;
        if (module.antiSlang.get()) {
            out = mask(out);
        }
        if (module.suffix.get()) {
            out = out + " | AuraLB | " + randomTag();
        }
        return out;
    }

    private static final java.util.Random RANDOM = new java.util.Random();

    private static String randomTag() {
        String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
        }
        return sb.toString();
    }

    /** Masks the blocked words in a line, keeping punctuation, spacing and case. */
    private static String mask(String text) {
        Matcher matcher = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder(text.length() + 8);
        int last = 0;
        while (matcher.find()) {
            out.append(text, last, matcher.start());
            out.append(maskWord(matcher.group()));
            last = matcher.end();
        }
        out.append(text, last, text.length());
        return out.toString();
    }

    private static String maskWord(String word) {
        if (word.length() <= MASK_INDEX + 1) {
            return word;
        }
        if (!BLOCKED.contains(word.toLowerCase(Locale.ROOT))) {
            return word;
        }
        return word.substring(0, MASK_INDEX) + "*" + word.substring(MASK_INDEX + 1);
    }
}
