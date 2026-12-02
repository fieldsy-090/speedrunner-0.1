package com.example.speedrunner.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.example.speedrunner.config.ModConfig;
import com.example.speedrunner.money.MoneyTracker;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** The "money tab": transparent by default, slides in from the screen edge when toggled. */
public final class MoneyHud {
    /** Where the panel rests (screen pixels). Used by the layout editor for dragging. */
    public static int bx, by, bw, bh;

    private static final int PAD = 3;
    private static final int GRAY = 0xFFAAAAAA;
    private static float slide = 0f;
    private static long lastMs = 0L;

    private record Row(String name, String value, String delta, int deltaColor, String rate) {}

    private MoneyHud() {}

    public static void render(GuiGraphicsExtractor g, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        ModConfig cfg = ModConfig.get();

        long now = Util.getMillis();
        float dt = lastMs == 0 ? 0 : (now - lastMs);
        lastMs = now;
        float target = cfg.moneyEnabled ? 1f : 0f;
        slide += Mth.clamp(target - slide, -dt / 250f, dt / 250f);

        if (!preview) {
            if (mc.player == null || mc.options.hideGui || slide <= 0.001f) {
                return;
            }
        }

        List<Row> rows = buildRows(cfg, false);
        if (rows.isEmpty()) {
            if (!preview) {
                return;
            }
            rows = buildRows(cfg, true);
        }

        int[] size = measure(mc.font, cfg, rows);
        float s = cfg.moneyScale;
        int sw = Math.round(size[0] * s);
        int sh = Math.round(size[1] * s);
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int sx = Mth.clamp(Math.round(cfg.moneyX * (screenW - sw)), 0, Math.max(0, screenW - sw));
        int sy = Mth.clamp(Math.round(cfg.moneyY * (screenH - sh)), 0, Math.max(0, screenH - sh));
        bx = sx;
        by = sy;
        bw = sw;
        bh = sh;

        int drawY = sy;
        if (!preview) {
            // Slide toward the nearest top/bottom edge
            if (cfg.moneyY > 0.5f) {
                drawY = Math.round(sy + (1f - slide) * (screenH - sy));
            } else {
                drawY = Math.round(sy - (1f - slide) * (sy + sh));
            }
        }
        draw(g, mc, cfg, rows, size, sx, drawY, s);
    }

    /** Sample panel at a fixed spot (used by the colour menu). */
    public static void renderSample(GuiGraphicsExtractor g, int x, int y, float scale) {
        Minecraft mc = Minecraft.getInstance();
        ModConfig cfg = ModConfig.get();
        List<Row> rows = buildRows(cfg, true);
        draw(g, mc, cfg, rows, measure(mc.font, cfg, rows), x, y, scale);
    }

    private static List<Row> buildRows(ModConfig cfg, boolean sample) {
        List<Row> rows = new ArrayList<>();
        if (sample) {
            rows.add(new Row("Steve", MoneyTracker.formatMoney(12345, cfg),
                    cfg.showMoneyChange ? "+250" : "", cfg.moneyGainColor, cfg.showPerMinute ? "+90/min" : ""));
            rows.add(new Row("Alex", MoneyTracker.formatMoney(9800, cfg),
                    cfg.showMoneyChange ? "-75" : "", cfg.moneyLossColor, ""));
            return rows;
        }
        long now = System.currentTimeMillis();
        for (MoneyTracker.Entry e : MoneyTracker.entries()) {
            String value = e.value == null ? "--" : MoneyTracker.formatMoney(e.value, cfg);
            String delta = "";
            int deltaColor = cfg.moneyGainColor;
            if (cfg.showMoneyChange && e.value != null && now - e.deltaMs < 4000 && e.delta != 0) {
                delta = (e.delta > 0 ? "+" : "-") + MoneyTracker.formatMoney(Math.abs(e.delta), cfg);
                deltaColor = e.delta > 0 ? cfg.moneyGainColor : cfg.moneyLossColor;
            }
            String rate = "";
            if (cfg.showPerMinute && e.value != null && e.hasStart && now - e.startMs >= 15_000L) {
                double perMin = (e.value - e.start) / ((now - e.startMs) / 60_000d);
                rate = (perMin >= 0 ? "+" : "-")
                        + MoneyTracker.formatMoney(Math.abs(perMin), cfg).replace("-", "")
                        + "/min";
            }
            rows.add(new Row(e.shownName, value, delta, deltaColor, rate));
        }
        return rows;
    }

    private static int[] measure(Font font, ModConfig cfg, List<Row> rows) {
        int w = 0;
        for (Row r : rows) {
            w = Math.max(w, rowWidth(font, cfg, r));
        }
        int h = rows.size() * (font.lineHeight + 2) - 2;
        return new int[] {w + PAD * 2, h + PAD * 2};
    }

    private static int rowWidth(Font font, ModConfig cfg, Row r) {
        int w = cfg.showNames ? font.width(r.name() + ": ") : 0;
        w += font.width(r.value());
        if (!r.delta().isEmpty()) w += 4 + font.width(r.delta());
        if (!r.rate().isEmpty()) w += 4 + font.width(r.rate());
        return w;
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, ModConfig cfg, List<Row> rows,
                             int[] size, int sx, int sy, float scale) {
        Font font = mc.font;
        GfxUtil.push(g, sx, sy, scale);
        if (cfg.moneyBackground) {
            g.fill(0, 0, size[0], size[1], GfxUtil.blackWithOpacity(cfg.moneyBgOpacity));
        }
        int y = PAD;
        for (Row r : rows) {
            int x = PAD;
            if (cfg.showNames) {
                String label = r.name() + ": ";
                g.text(font, label, x, y, GRAY, true);
                x += font.width(label);
            }
            g.text(font, r.value(), x, y, GfxUtil.opaque(cfg.moneyColor), true);
            x += font.width(r.value());
            if (!r.delta().isEmpty()) {
                x += 4;
                g.text(font, r.delta(), x, y, GfxUtil.opaque(r.deltaColor()), true);
                x += font.width(r.delta());
            }
            if (!r.rate().isEmpty()) {
                x += 4;
                g.text(font, r.rate(), x, y, GRAY, true);
            }
            y += font.lineHeight + 2;
        }
        GfxUtil.pop(g);
    }
}
