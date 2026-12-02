package com.example.speedrunner.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * The only place that opens/reads screens. Minecraft 26.2+ moved this to Minecraft#gui
 * (older versions used Minecraft#setScreen / Minecraft#screen). If a build error mentions
 * setScreen or screen, fix it here.
 */
public final class ScreenAccess {
    private ScreenAccess() {}

    public static void open(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    public static Screen current() {
        return Minecraft.getInstance().gui.screen();
    }
}
