package com.example.speedrunner.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** Small drawing helpers. If a Minecraft update changes the pose API, only this file needs fixing. */
public final class GfxUtil {
    private GfxUtil() {}

    public static void push(GuiGraphicsExtractor g, float x, float y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
    }

    public static void pop(GuiGraphicsExtractor g) {
        g.pose().popMatrix();
    }

    /** Black with the given opacity percent (0-100), as ARGB. */
    public static int blackWithOpacity(int percent) {
        int a = Math.round(Mth.clamp(percent, 0, 100) / 100f * 255f);
        return a << 24;
    }

    public static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }
}
