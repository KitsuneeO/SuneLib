package com.sunelib.client.compat;

import com.sunelib.api.SuneKeys;

/**
 * Translates the SDL scancodes and button/modifier masks used by Minecraft 26.3+ into SuneLib's
 * canonical GLFW-compatible codes ({@link SuneKeys}).
 */
public final class SdlKeyMap {
    private SdlKeyMap() {}

    public static int key(int scancode) {
        if (scancode >= 4 && scancode <= 29) return SuneKeys.KEY_A + (scancode - 4);
        if (scancode >= 30 && scancode <= 38) return SuneKeys.KEY_1 + (scancode - 30);
        if (scancode >= 58 && scancode <= 69) return SuneKeys.KEY_F1 + (scancode - 58);
        if (scancode >= 89 && scancode <= 97) return SuneKeys.KEY_KP_1 + (scancode - 89);
        if (scancode >= 104 && scancode <= 115) return SuneKeys.KEY_F13 + (scancode - 104);
        switch (scancode) {
            case 39: return SuneKeys.KEY_0;
            case 40: return SuneKeys.KEY_ENTER;
            case 41: return SuneKeys.KEY_ESCAPE;
            case 42: return SuneKeys.KEY_BACKSPACE;
            case 43: return SuneKeys.KEY_TAB;
            case 44: return SuneKeys.KEY_SPACE;
            case 45: return SuneKeys.KEY_MINUS;
            case 46: return SuneKeys.KEY_EQUAL;
            case 47: return SuneKeys.KEY_LEFT_BRACKET;
            case 48: return SuneKeys.KEY_RIGHT_BRACKET;
            case 49: return SuneKeys.KEY_BACKSLASH;
            case 51: return SuneKeys.KEY_SEMICOLON;
            case 52: return SuneKeys.KEY_APOSTROPHE;
            case 53: return SuneKeys.KEY_GRAVE_ACCENT;
            case 54: return SuneKeys.KEY_COMMA;
            case 55: return SuneKeys.KEY_PERIOD;
            case 56: return SuneKeys.KEY_SLASH;
            case 57: return SuneKeys.KEY_CAPS_LOCK;
            case 70: return SuneKeys.KEY_PRINT_SCREEN;
            case 71: return SuneKeys.KEY_SCROLL_LOCK;
            case 72: return SuneKeys.KEY_PAUSE;
            case 73: return SuneKeys.KEY_INSERT;
            case 74: return SuneKeys.KEY_HOME;
            case 75: return SuneKeys.KEY_PAGE_UP;
            case 76: return SuneKeys.KEY_DELETE;
            case 77: return SuneKeys.KEY_END;
            case 78: return SuneKeys.KEY_PAGE_DOWN;
            case 79: return SuneKeys.KEY_RIGHT;
            case 80: return SuneKeys.KEY_LEFT;
            case 81: return SuneKeys.KEY_DOWN;
            case 82: return SuneKeys.KEY_UP;
            case 83: return SuneKeys.KEY_NUM_LOCK;
            case 84: return SuneKeys.KEY_KP_DIVIDE;
            case 85: return SuneKeys.KEY_KP_MULTIPLY;
            case 86: return SuneKeys.KEY_KP_SUBTRACT;
            case 87: return SuneKeys.KEY_KP_ADD;
            case 88: return SuneKeys.KEY_KP_ENTER;
            case 98: return SuneKeys.KEY_KP_0;
            case 99: return SuneKeys.KEY_KP_DECIMAL;
            case 101: return SuneKeys.KEY_MENU;
            case 103: return SuneKeys.KEY_KP_EQUAL;
            case 224: return SuneKeys.KEY_LEFT_CONTROL;
            case 225: return SuneKeys.KEY_LEFT_SHIFT;
            case 226: return SuneKeys.KEY_LEFT_ALT;
            case 227: return SuneKeys.KEY_LEFT_SUPER;
            case 228: return SuneKeys.KEY_RIGHT_CONTROL;
            case 229: return SuneKeys.KEY_RIGHT_SHIFT;
            case 230: return SuneKeys.KEY_RIGHT_ALT;
            case 231: return SuneKeys.KEY_RIGHT_SUPER;
            default: return SuneKeys.KEY_UNKNOWN;
        }
    }

    public static int mouseButton(int sdlButton) {
        switch (sdlButton) {
            case 1: return SuneKeys.MOUSE_LEFT;
            case 2: return SuneKeys.MOUSE_MIDDLE;
            case 3: return SuneKeys.MOUSE_RIGHT;
            case 4: return SuneKeys.MOUSE_4;
            case 5: return SuneKeys.MOUSE_5;
            case 6: return SuneKeys.MOUSE_6;
            case 7: return SuneKeys.MOUSE_7;
            case 8: return SuneKeys.MOUSE_8;
            default: return -1;
        }
    }

    public static int modifiers(int sdlModifiers) {
        int out = 0;
        if ((sdlModifiers & 0x0003) != 0) out |= SuneKeys.MOD_SHIFT;
        if ((sdlModifiers & 0x00C0) != 0) out |= SuneKeys.MOD_CONTROL;
        if ((sdlModifiers & 0x0300) != 0) out |= SuneKeys.MOD_ALT;
        if ((sdlModifiers & 0x0C00) != 0) out |= SuneKeys.MOD_SUPER;
        if ((sdlModifiers & 0x1000) != 0) out |= SuneKeys.MOD_NUM_LOCK;
        if ((sdlModifiers & 0x2000) != 0) out |= SuneKeys.MOD_CAPS_LOCK;
        return out;
    }
}
