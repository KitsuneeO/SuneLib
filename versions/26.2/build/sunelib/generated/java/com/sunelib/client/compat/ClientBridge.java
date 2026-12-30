package com.sunelib.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Small version bridge for switching screens. */
public final class ClientBridge {
    private ClientBridge() {}

    public static void setScreen(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }
}
