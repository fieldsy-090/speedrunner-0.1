package com.example.speedrunner.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.example.speedrunner.config.ColorTarget;
import com.example.speedrunner.config.ModConfig;
import com.example.speedrunner.config.TimerStyle;
import com.example.speedrunner.timer.RunTimer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class TimerHud {
    /** Where the timer was last drawn (screen pixels). Used by the layout editor for dragging. */
    public static int bx, by, bw, bh;

    private static final int PAD = 3;
    // 7-segment bit order: 1 top, 2 top-left, 4 top-right, 8 middle, 16 bottom-left, 32 bottom-right, 64 bottom
    private static final int[] SEG = {119, 36, 93, 109, 46, 107, 123, 37, 127, 111};
    private static final long SAMPLE_MS = 3_723_450L; // 1:02:03.45, used for previews

    private record Glyph(char c, int color) {}

    private record Layout(List<Glyph> glyphs, int[] cells, int timeW, int timeH,
                          List<String> splitLines, int width, int height) {}

    private TimerHud() {}

    /** Draws the timer at its configured position. preview = draw even when disabled/idle. */
    public static void render(GuiGraphicsExtractor g, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        ModConfig cfg = ModConfig.get();
        if (!preview && (!cfg.timerEnabled || mc.player == null || mc.gui.hud.isHidden())) {
            return;
        }
        long ms = (preview && RunTimer.state() == RunTimer.State.IDLE) ? SAMPLE_MS : RunTimer.elapsedMs();
        Layout lay = layout(mc, cfg, ms);
        float s = cfg.timerScale;
        int sw = Math.round(lay.width() * s);
        int sh = Math.round(lay.height() * s);
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int sx = Mth.clamp(Math.round(cfg.timerX * (screenW - sw)), 0, Math.max(0, screenW - sw));
        int sy = Mth.clamp(Math.round(cfg.timerY * (screenH - sh)), 0, Math.max(0, screenH - sh));
        bx = sx;
        by = sy;
        bw = sw;
        bh = sh;
        draw(g, mc, cfg, lay, sx, sy, s);
    }

    /** Draws a sample timer at a fixed spot (used by the colour menu). */
    public static void renderSample(GuiGraphicsExtractor g, int x, int y, float scale) {
        Minecraft mc = Minecraft.getInstance();
        ModConfig cfg = ModConfig.get();
        draw(g, mc, cfg, layout(mc, cfg, SAMPLE_MS), x, y, scale);
    }

    // ---------------------------------------------------------------- layout

    private static Layout layout(Minecraft mc, ModConfig cfg, long ms) {
        Font font = mc.font;
        TimerStyle style = cfg.timerStyle;

        long h = ms / 3_600_000L;
        long m = (ms / 60_000L) % 60;
        long s = (ms / 1000L) % 60;
        long frac = ms % 1000L;
        boolean showH = h > 0 || !cfg.hideHoursWhenZero;

        int cHours = cfg.drawColor(ColorTarget.HOURS);
        int cMin = cfg.drawColor(ColorTarget.MINUTES);
        int cSec = cfg.drawColor(ColorTarget.SECONDS);
        int cMs = cfg.drawColor(ColorTarget.MILLIS);
        int cSep = cfg.drawColor(ColorTarget.SEPARATORS);

        List<Glyph> glyphs = new ArrayList<>();
        if (showH) {
            add(glyphs, Long.toString(h), cHours);
            add(glyphs, ":", cSep);
        }
        add(glyphs, String.format(Locale.US, showH ? "%02d" : "%d", m), cMin);
        add(glyphs, ":", cSep);
        add(glyphs, String.format(Locale.US, "%02d", s), cSec);
        if (cfg.showMillis) {
            add(glyphs, ".", cSep);
            add(glyphs, String.format(Locale.US, "%03d", frac).substring(0, cfg.millisDigits), cMs);
        }

        int[] cells = new int[glyphs.size()];
        int timeW = 0;
        for (int i = 0; i < cells.length; i++) {
            cells[i] = cellWidth(font, glyphs.get(i).c(), style);
            timeW += cells[i];
        }
        int timeH = style == TimerStyle.DIGITAL ? 14 : font.lineHeight;

        List<String> splitLines = new ArrayList<>();
        if (cfg.showSplits) {
            List<Long> all = RunTimer.splits();
            int from = Math.max(0, all.size() - 4);
            for (int i = from; i < all.size(); i++) {
                splitLines.add("S" + (i + 1) + "  " + RunTimer.format(all.get(i), cfg.showMillis ? cfg.millisDigits : 0));
            }
        }
        int innerW = timeW;
        for (String line : splitLines) {
            innerW = Math.max(innerW, font.width(line));
        }
        int innerH = timeH + (splitLines.isEmpty() ? 0 : 3 + splitLines.size() * (font.lineHeight + 1));
        return new Layout(glyphs, cells, timeW, timeH, splitLines, innerW + PAD * 2, innerH + PAD * 2);
    }

    private static void add(List<Glyph> out, String s, int color) {
        for (char ch : s.toCharArray()) {
            out.add(new Glyph(ch, color));
        }
    }

    private static Component glyphComponent(char c, boolean bold) {
        Component base = Component.literal(String.valueOf(c));
        return bold ? Component.literal(String.valueOf(c)).withStyle(ChatFormatting.BOLD) : base;
    }

    private static int cellWidth(Font font, char c, TimerStyle style) {
        if (style == TimerStyle.DIGITAL) {
            return Character.isDigit(c) ? 10 : 4;
        }
        boolean bold = style == TimerStyle.SPEEDRUN;
        // All digits share one width so the timer does not jitter as numbers change
        char measure = Character.isDigit(c) ? '0' : c;
        return font.width(glyphComponent(measure, bold));
    }

    // ---------------------------------------------------------------- drawing

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, ModConfig cfg, Layout lay,
                             int sx, int sy, float scale) {
        Font font = mc.font;
        TimerStyle style = cfg.timerStyle;
        GfxUtil.push(g, sx, sy, scale);

        if (cfg.timerBackground) {
            g.fill(0, 0, lay.width(), lay.height(), GfxUtil.blackWithOpacity(cfg.timerBgOpacity));
        }

        int x = PAD;
        int y = PAD;
        for (int i = 0; i < lay.glyphs().size(); i++) {
            Glyph gl = lay.glyphs().get(i);
            int color = GfxUtil.opaque(gl.color());
            if (style == TimerStyle.DIGITAL) {
                if (Character.isDigit(gl.c())) {
                    drawDigit(g, x, y, gl.c() - '0', color);
                } else if (gl.c() == ':') {
                    g.fill(x + 1, y + 3, x + 3, y + 5, color);
                    g.fill(x + 1, y + 9, x + 3, y + 11, color);
                } else {
                    g.fill(x + 1, y + 12, x + 3, y + 14, color);
                }
            } else {
                g.text(font, glyphComponent(gl.c(), style == TimerStyle.SPEEDRUN), x, y, color, cfg.textShadow);
            }
            x += lay.cells()[i];
        }

        int ly = PAD + lay.timeH() + 3;
        int splitColor = GfxUtil.opaque(cfg.drawColor(ColorTarget.SECONDS));
        for (String line : lay.splitLines()) {
            g.text(font, line, PAD, ly, splitColor, cfg.textShadow);
            ly += font.lineHeight + 1;
        }
        GfxUtil.pop(g);
    }

    private static void drawDigit(GuiGraphicsExtractor g, int x, int y, int digit, int color) {
        int mask = SEG[digit];
        int w = 8, h = 14, t = 2;
        if ((mask & 1) != 0) g.fill(x + 1, y, x + w - 1, y + t, color);
        if ((mask & 2) != 0) g.fill(x, y + 1, x + t, y + 7, color);
        if ((mask & 4) != 0) g.fill(x + w - t, y + 1, x + w, y + 7, color);
        if ((mask & 8) != 0) g.fill(x + 1, y + 6, x + w - 1, y + 8, color);
        if ((mask & 16) != 0) g.fill(x, y + 7, x + t, y + h - 1, color);
        if ((mask & 32) != 0) g.fill(x + w - t, y + 7, x + w, y + h - 1, color);
        if ((mask & 64) != 0) g.fill(x + 1, y + h - t, x + w - 1, y + h, color);
    }
}
