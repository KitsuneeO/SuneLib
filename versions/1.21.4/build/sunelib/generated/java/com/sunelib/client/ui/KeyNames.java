package com.sunelib.client.ui;

import com.sunelib.api.SuneKeys;

/** Human readable names for canonical {@link SuneKeys} key codes, shared by every version. */
public final class KeyNames {
    private KeyNames() {}

    public static String name(int keyCode) {
        if (keyCode <= 0) return "None";
        String special = special(keyCode);
        if (special != null) return special;
        if (keyCode >= SuneKeys.KEY_A && keyCode <= SuneKeys.KEY_Z) {
            return String.valueOf((char) keyCode);
        }
        if (keyCode >= SuneKeys.KEY_0 && keyCode <= SuneKeys.KEY_9) {
            return String.valueOf((char) keyCode);
        }
        if (keyCode >= SuneKeys.KEY_F1 && keyCode <= SuneKeys.KEY_F25) {
            return "F" + (keyCode - SuneKeys.KEY_F1 + 1);
        }
        if (keyCode >= SuneKeys.KEY_KP_0 && keyCode <= SuneKeys.KEY_KP_9) {
            return "Num " + (keyCode - SuneKeys.KEY_KP_0);
        }
        return "Key " + keyCode;
    }

    public static boolean isModifier(int keyCode) {
        return SuneKeys.isModifier(keyCode);
    }

    private static String special(int key) {
        switch (key) {
            case SuneKeys.KEY_SPACE: return "Space";
            case SuneKeys.KEY_APOSTROPHE: return "'";
            case SuneKeys.KEY_COMMA: return ",";
            case SuneKeys.KEY_MINUS: return "-";
            case SuneKeys.KEY_PERIOD: return ".";
            case SuneKeys.KEY_SLASH: return "/";
            case SuneKeys.KEY_SEMICOLON: return ";";
            case SuneKeys.KEY_EQUAL: return "=";
            case SuneKeys.KEY_LEFT_BRACKET: return "[";
            case SuneKeys.KEY_BACKSLASH: return "\\";
            case SuneKeys.KEY_RIGHT_BRACKET: return "]";
            case SuneKeys.KEY_GRAVE_ACCENT: return "`";
            case SuneKeys.KEY_ESCAPE: return "Escape";
            case SuneKeys.KEY_ENTER: return "Enter";
            case SuneKeys.KEY_TAB: return "Tab";
            case SuneKeys.KEY_BACKSPACE: return "Backspace";
            case SuneKeys.KEY_INSERT: return "Insert";
            case SuneKeys.KEY_DELETE: return "Delete";
            case SuneKeys.KEY_RIGHT: return "Right";
            case SuneKeys.KEY_LEFT: return "Left";
            case SuneKeys.KEY_DOWN: return "Down";
            case SuneKeys.KEY_UP: return "Up";
            case SuneKeys.KEY_PAGE_UP: return "Page Up";
            case SuneKeys.KEY_PAGE_DOWN: return "Page Down";
            case SuneKeys.KEY_HOME: return "Home";
            case SuneKeys.KEY_END: return "End";
            case SuneKeys.KEY_CAPS_LOCK: return "Caps Lock";
            case SuneKeys.KEY_SCROLL_LOCK: return "Scroll Lock";
            case SuneKeys.KEY_NUM_LOCK: return "Num Lock";
            case SuneKeys.KEY_PRINT_SCREEN: return "Print Screen";
            case SuneKeys.KEY_PAUSE: return "Pause";
            case SuneKeys.KEY_LEFT_SHIFT: return "Left Shift";
            case SuneKeys.KEY_RIGHT_SHIFT: return "Right Shift";
            case SuneKeys.KEY_LEFT_CONTROL: return "Left Control";
            case SuneKeys.KEY_RIGHT_CONTROL: return "Right Control";
            case SuneKeys.KEY_LEFT_ALT: return "Left Alt";
            case SuneKeys.KEY_RIGHT_ALT: return "Right Alt";
            case SuneKeys.KEY_LEFT_SUPER: return "Left Super";
            case SuneKeys.KEY_RIGHT_SUPER: return "Right Super";
            case SuneKeys.KEY_MENU: return "Menu";
            case SuneKeys.KEY_KP_ENTER: return "Num Enter";
            case SuneKeys.KEY_KP_DECIMAL: return "Num .";
            case SuneKeys.KEY_KP_DIVIDE: return "Num /";
            case SuneKeys.KEY_KP_MULTIPLY: return "Num *";
            case SuneKeys.KEY_KP_SUBTRACT: return "Num -";
            case SuneKeys.KEY_KP_ADD: return "Num +";
            case SuneKeys.KEY_KP_EQUAL: return "Num =";
            default:
                return null;
        }
    }
}
