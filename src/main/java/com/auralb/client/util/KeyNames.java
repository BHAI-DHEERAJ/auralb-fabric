package com.auralb.client.util;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Turns the words people actually type into key codes.
 *
 * <p>{@code InputConstants.getKey} on its own only understands the serialised names — the ones that
 * look like {@code key.keyboard.x} or {@code key.mouse.left} — and returns {@code UNKNOWN} for
 * anything shorter. Every binding typed by hand is shorter, so every binding failed.</p>
 *
 * <p>This resolver takes the friendly names first: a single letter, a digit, {@code f1} through
 * {@code f12}, {@code tab}, {@code enter}, {@code delete}, {@code space}, the modifiers, the arrows,
 * and the mouse buttons written as {@code mouse1}, {@code mouse2} or {@code lmb} / {@code rmb}. If
 * none of those match it falls back to the serialised form, so a full {@code key.keyboard.x} still
 * works.</p>
 *
 * <p>Mouse buttons are negative in vanilla's key space: left is {@code -100}, right {@code -99},
 * middle {@code -98}, then onward. The module dispatcher already treats anything below zero as a
 * mouse button, so storing those values is the whole job.</p>
 */
public final class KeyNames {

    /** Vanilla's base for mouse buttons; button 0 (left) is exactly this. */
    private static final int MOUSE_BASE = -100;

    private static final Map<String, Integer> ALIASES = new HashMap<>();

    static {
        // Digits are named explicitly: on this build's scancode space 1-9 and 0 are not a run, so
        // KEY_0 + i lands on enter and space instead of the number row.
        ALIASES.put("0", InputConstants.KEY_0);
        for (int i = 1; i <= 9; i++) {
            ALIASES.put(Integer.toString(i), InputConstants.KEY_1 + (i - 1));
        }

        ALIASES.put("tab", InputConstants.KEY_TAB);
        ALIASES.put("enter", InputConstants.KEY_RETURN);
        ALIASES.put("return", InputConstants.KEY_RETURN);
        ALIASES.put("space", InputConstants.KEY_SPACE);
        ALIASES.put("backspace", InputConstants.KEY_BACKSPACE);
        ALIASES.put("back", InputConstants.KEY_BACKSPACE);
        ALIASES.put("delete", InputConstants.KEY_DELETE);
        ALIASES.put("del", InputConstants.KEY_DELETE);
        ALIASES.put("insert", InputConstants.KEY_INSERT);
        ALIASES.put("ins", InputConstants.KEY_INSERT);
        ALIASES.put("home", InputConstants.KEY_HOME);
        ALIASES.put("end", InputConstants.KEY_END);
        ALIASES.put("pageup", InputConstants.KEY_PAGEUP);
        ALIASES.put("pgup", InputConstants.KEY_PAGEUP);
        ALIASES.put("pagedown", InputConstants.KEY_PAGEDOWN);
        ALIASES.put("pgdown", InputConstants.KEY_PAGEDOWN);
        ALIASES.put("shift", InputConstants.KEY_LSHIFT);
        ALIASES.put("lshift", InputConstants.KEY_LSHIFT);
        ALIASES.put("rshift", InputConstants.KEY_RSHIFT);
        ALIASES.put("ctrl", InputConstants.KEY_LCONTROL);
        ALIASES.put("control", InputConstants.KEY_LCONTROL);
        ALIASES.put("lctrl", InputConstants.KEY_LCONTROL);
        ALIASES.put("rctrl", InputConstants.KEY_RCONTROL);
        ALIASES.put("alt", InputConstants.KEY_LALT);
        ALIASES.put("lalt", InputConstants.KEY_LALT);
        ALIASES.put("ralt", InputConstants.KEY_RALT);
        ALIASES.put("super", GLFW.GLFW_KEY_LEFT_SUPER);
        ALIASES.put("win", GLFW.GLFW_KEY_LEFT_SUPER);
        ALIASES.put("meta", GLFW.GLFW_KEY_LEFT_SUPER);
        ALIASES.put("caps", InputConstants.KEY_CAPSLOCK);
        ALIASES.put("capslock", InputConstants.KEY_CAPSLOCK);
        ALIASES.put("escape", InputConstants.KEY_ESCAPE);
        ALIASES.put("esc", InputConstants.KEY_ESCAPE);
        ALIASES.put("up", InputConstants.KEY_UP);
        ALIASES.put("down", InputConstants.KEY_DOWN);
        ALIASES.put("left", InputConstants.KEY_LEFT);
        ALIASES.put("right", InputConstants.KEY_RIGHT);
        ALIASES.put("minus", InputConstants.KEY_MINUS);
        ALIASES.put("equals", InputConstants.KEY_EQUALS);
        ALIASES.put("plus", InputConstants.KEY_EQUALS);
        ALIASES.put("comma", InputConstants.KEY_COMMA);
        ALIASES.put("period", InputConstants.KEY_PERIOD);
        ALIASES.put("dot", InputConstants.KEY_PERIOD);
        ALIASES.put("slash", InputConstants.KEY_SLASH);
        ALIASES.put("backslash", InputConstants.KEY_BACKSLASH);
        ALIASES.put("semicolon", InputConstants.KEY_SEMICOLON);
        ALIASES.put("apostrophe", InputConstants.KEY_APOSTROPHE);
        ALIASES.put("quote", InputConstants.KEY_APOSTROPHE);
        ALIASES.put("grave", InputConstants.KEY_GRAVE);
        ALIASES.put("tick", InputConstants.KEY_GRAVE);
        ALIASES.put("bracketleft", InputConstants.KEY_LBRACKET);
        ALIASES.put("bracketright", InputConstants.KEY_RBRACKET);
        ALIASES.put("numlock", InputConstants.KEY_NUMLOCK);
        ALIASES.put("scroll", GLFW.GLFW_KEY_SCROLL_LOCK);
        ALIASES.put("scrolllock", GLFW.GLFW_KEY_SCROLL_LOCK);
        ALIASES.put("pause", InputConstants.KEY_PAUSE);
        ALIASES.put("printscreen", InputConstants.KEY_PRINTSCREEN);

        // Function keys.
        ALIASES.put("f1", InputConstants.KEY_F1);
        ALIASES.put("f2", InputConstants.KEY_F2);
        ALIASES.put("f3", InputConstants.KEY_F3);
        ALIASES.put("f4", InputConstants.KEY_F4);
        ALIASES.put("f5", InputConstants.KEY_F5);
        ALIASES.put("f6", InputConstants.KEY_F6);
        ALIASES.put("f7", InputConstants.KEY_F7);
        ALIASES.put("f8", InputConstants.KEY_F8);
        ALIASES.put("f9", InputConstants.KEY_F9);
        ALIASES.put("f10", InputConstants.KEY_F10);
        ALIASES.put("f11", InputConstants.KEY_F11);
        ALIASES.put("f12", InputConstants.KEY_F12);
        ALIASES.put("f13", InputConstants.KEY_F13);
        ALIASES.put("f14", InputConstants.KEY_F14);
        ALIASES.put("f15", InputConstants.KEY_F15);
        ALIASES.put("f16", InputConstants.KEY_F16);
        ALIASES.put("f17", InputConstants.KEY_F17);
        ALIASES.put("f18", InputConstants.KEY_F18);
        ALIASES.put("f19", InputConstants.KEY_F19);
        ALIASES.put("f20", InputConstants.KEY_F20);
        ALIASES.put("f21", InputConstants.KEY_F21);
        ALIASES.put("f22", InputConstants.KEY_F22);
        ALIASES.put("f23", InputConstants.KEY_F23);
        ALIASES.put("f24", InputConstants.KEY_F24);

        // Mouse, by vanilla's negative numbering.
        ALIASES.put("mouse1", MOUSE_BASE);
        ALIASES.put("m1", MOUSE_BASE);
        ALIASES.put("lmb", MOUSE_BASE);
        ALIASES.put("leftclick", MOUSE_BASE);
        ALIASES.put("mouse2", MOUSE_BASE - 1);
        ALIASES.put("m2", MOUSE_BASE - 1);
        ALIASES.put("rmb", MOUSE_BASE - 1);
        ALIASES.put("rightclick", MOUSE_BASE - 1);
        ALIASES.put("mouse3", MOUSE_BASE - 2);
        ALIASES.put("m3", MOUSE_BASE - 2);
        ALIASES.put("mmb", MOUSE_BASE - 2);
        ALIASES.put("middle", MOUSE_BASE - 2);
        ALIASES.put("mouse4", MOUSE_BASE - 3);
        ALIASES.put("mouse5", MOUSE_BASE - 4);
        ALIASES.put("mouse6", MOUSE_BASE - 5);
        ALIASES.put("mouse7", MOUSE_BASE - 6);
        ALIASES.put("mouse8", MOUSE_BASE - 7);
    }

    private KeyNames() {
    }

    /**
     * Resolves a typed name to a key code, or {@code null} when nothing matches.
     *
     * <p>A {@code null} return is deliberate: {@code UNKNOWN} is a real key slot in vanilla, so the
     * caller cannot use {@code -1} or {@code 0} as "failed" — every one of those is a valid code.</p>
     */
    public static Integer resolve(String typed) {
        if (typed == null) {
            return null;
        }
        String name = typed.trim().toLowerCase(Locale.ROOT);
        if (name.isEmpty()) {
            return null;
        }
        // "key.keyboard.x" and friends pass straight through vanilla's own parser.
        if (name.startsWith("key.") || name.contains(".")) {
            return fromVanilla(name);
        }
        if (name.length() == 1) {
            char c = name.charAt(0);
            if (c >= 'a' && c <= 'z') {
                return InputConstants.KEY_A + (c - 'a');
            }
            if (c == '0') {
                return InputConstants.KEY_0;
            }
            if (c >= '1' && c <= '9') {
                return InputConstants.KEY_1 + (c - '1');
            }
        }
        Integer alias = ALIASES.get(name);
        if (alias != null) {
            return alias;
        }
        // Last resort: let vanilla try "key.keyboard.<name>" before giving up.
        Integer keyboard = fromVanilla("key.keyboard." + name);
        if (keyboard != null) {
            return keyboard;
        }
        return fromVanilla("key.mouse." + name);
    }

    /** Vanilla's serialised lookup, with UNKNOWN filtered out. */
    private static Integer fromVanilla(String serialised) {
        try {
            InputConstants.Key key = InputConstants.getKey(serialised);
            if (key == null || key == InputConstants.UNKNOWN) {
                return null;
            }
            return key.getValue();
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    /** Human label for a stored code, used by the bind reply and the click GUI. */
    public static String display(int code) {
        if (code < 0) {
            int button = MOUSE_BASE - code;
            return switch (button) {
                case 0 -> "LMB";
                case 1 -> "RMB";
                case 2 -> "MMB";
                default -> "M" + (button + 1);
            };
        }
        return InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString();
    }

    /** The set of names accepted, for the usage line. */
    public static String hint() {
        return "a-z, 0-9, f1-f24, tab, enter, space, delete, insert, home, end, pgup, pgdown, "
                + "shift, ctrl, alt, up/down/left/right, lmb, rmb, mmb, mouse4-8";
    }
}
