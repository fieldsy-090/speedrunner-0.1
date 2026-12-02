package com.example.speedrunner.gui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

import com.example.speedrunner.config.ColorTarget;
import com.example.speedrunner.config.ModConfig;
import com.example.speedrunner.hud.GfxUtil;
import com.example.speedrunner.hud.MoneyHud;
import com.example.speedrunner.hud.TimerHud;
import com.example.speedrunner.money.MoneyTracker;
import com.example.speedrunner.timer.RunTimer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public class ConfigScreen extends Screen {
    private enum Tab {
        TIMER("Timer"), COLORS("Colors"), MONEY("Money"), LAYOUT("Layout");
        final String label;
        Tab(String label) { this.label = label; }
    }

    private static final int WHEEL_R = 56;

    private final Screen parent;
    private Tab tab = Tab.TIMER;
    private ColorTarget target = ColorTarget.ALL;
    private float hue = 0f, sat = 0f, val = 1f;
    private boolean wheelDrag = false;
    private boolean updatingHex = false;
    private EditBox hexBox;
    private ConfigSlider valSlider;
    private int wheelCx, wheelCy;
    private int dragWhat = 0; // 0 none, 1 timer, 2 money
    private double grabX, grabY;
    private int x0;

    public ConfigScreen(Screen parent) {
        super(Component.literal("SpeedRunner"));
        this.parent = parent;
    }

    // ------------------------------------------------------------ building

    @Override
    protected void init() {
        x0 = this.width / 2 - 160;
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            Tab t = tabs[i];
            Button b = Button.builder(Component.literal(t.label), btn -> {
                tab = t;
                rebuildWidgets();
            }).bounds(x0 + i * 80, 18, 76, 20).build();
            b.active = t != tab;
            addRenderableWidget(b);
        }
        switch (tab) {
            case TIMER -> initTimer();
            case COLORS -> initColors();
            case MONEY -> initMoney();
            case LAYOUT -> initLayout();
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(this.width / 2 - 50, this.height - 26, 100, 20).build());
    }

    private int colX(int i) { return x0 + (i % 2) * 170; }
    private int rowY(int i) { return 46 + (i / 2) * 24; }

    private void toggle(int x, int y, String label, BooleanSupplier get, Consumer<Boolean> set) {
        Button b = Button.builder(Component.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")), btn -> {
            set.accept(!get.getAsBoolean());
            btn.setMessage(Component.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")));
        }).bounds(x, y, 150, 20).build();
        addRenderableWidget(b);
    }

    private void initTimer() {
        ModConfig c = ModConfig.get();
        int i = 0;
        toggle(colX(i), rowY(i), "Timer HUD", () -> c.timerEnabled, v -> c.timerEnabled = v); i++;
        addRenderableWidget(Button.builder(Component.literal("Style: " + c.timerStyle.label), btn -> {
            c.timerStyle = c.timerStyle.next();
            btn.setMessage(Component.literal("Style: " + c.timerStyle.label));
        }).bounds(colX(i), rowY(i), 150, 20).build()); i++;
        toggle(colX(i), rowY(i), "Milliseconds", () -> c.showMillis, v -> c.showMillis = v); i++;
        addRenderableWidget(new ConfigSlider(colX(i), rowY(i), 150, 20, 1, 3, c.millisDigits,
                v -> "Decimals: " + (int) Math.round(v), v -> c.millisDigits = (int) Math.round(v))); i++;
        toggle(colX(i), rowY(i), "Hide hours at 0", () -> c.hideHoursWhenZero, v -> c.hideHoursWhenZero = v); i++;
        toggle(colX(i), rowY(i), "Background", () -> c.timerBackground, v -> c.timerBackground = v); i++;
        addRenderableWidget(new ConfigSlider(colX(i), rowY(i), 150, 20, 0, 100, c.timerBgOpacity,
                v -> "BG opacity: " + (int) Math.round(v) + "%", v -> c.timerBgOpacity = (int) Math.round(v))); i++;
        toggle(colX(i), rowY(i), "Text shadow", () -> c.textShadow, v -> c.textShadow = v); i++;
        addRenderableWidget(new ConfigSlider(colX(i), rowY(i), 150, 20, 0.5, 4, c.timerScale,
                v -> String.format("Size: %.1fx", v), v -> c.timerScale = (float) (Math.round(v * 10) / 10.0))); i++;
        toggle(colX(i), rowY(i), "Show splits", () -> c.showSplits, v -> c.showSplits = v); i++;
        toggle(colX(i), rowY(i), "Auto-start on join", () -> c.autoStartOnJoin, v -> c.autoStartOnJoin = v); i++;
        addRenderableWidget(Button.builder(Component.literal("Reset timer"), btn -> RunTimer.reset())
                .bounds(colX(i), rowY(i), 150, 20).build());
    }

    private void initColors() {
        ModConfig c = ModConfig.get();
        if (c.linkColors && target.isSegment()) {
            target = ColorTarget.ALL;
        }
        int y = 46;
        toggle(x0, y, "Link all colors", () -> c.linkColors, v -> {
            c.linkColors = v;
            rebuildWidgets();
        });
        y += 22;
        for (ColorTarget t : ColorTarget.values()) {
            String text = (t == target ? "> " : "") + t.label;
            Button b = Button.builder(Component.literal(text), btn -> {
                target = t;
                rebuildWidgets();
            }).bounds(x0, y, 150, 20).build();
            b.active = !(c.linkColors && t.isSegment());
            addRenderableWidget(b);
            y += 22;
        }
        wheelCx = x0 + 245;
        wheelCy = 46 + WHEEL_R + 4;
        int bottom = wheelCy + WHEEL_R + 8;

        float[] hsv = rgbToHsv(c.getColor(target));
        hue = hsv[0];
        sat = hsv[1];
        val = hsv[2];

        valSlider = new ConfigSlider(wheelCx - 70, bottom, 140, 20, 0, 1, val,
                v -> "Brightness: " + (int) Math.round(v * 100) + "%", v -> {
                    val = (float) v;
                    applyColor();
                });
        addRenderableWidget(valSlider);

        hexBox = new EditBox(this.font, wheelCx - 40, bottom + 24, 80, 20, Component.literal("Hex"));
        hexBox.setMaxLength(7);
        hexBox.setValue(String.format("#%06X", c.getColor(target) & 0xFFFFFF));
        hexBox.setResponder(s -> {
            if (updatingHex) return;
            String t = s.startsWith("#") ? s.substring(1) : s;
            if (t.length() != 6) return;
            try {
                int rgb = Integer.parseInt(t, 16);
                c.setColor(target, rgb);
                float[] h2 = rgbToHsv(rgb);
                hue = h2[0];
                sat = h2[1];
                val = h2[2];
                valSlider.set(val);
            } catch (NumberFormatException ignored) {
                // not valid hex yet
            }
        });
        addRenderableWidget(hexBox);
    }

    private void initMoney() {
        ModConfig c = ModConfig.get();
        int y = 46;
        toggle(x0, y, "Money panel", () -> c.moneyEnabled, v -> c.moneyEnabled = v); y += 24;
        toggle(x0, y, "Show names", () -> c.showNames, v -> c.showNames = v); y += 24;
        toggle(x0, y, "Compact (1.2K)", () -> c.compactNumbers, v -> c.compactNumbers = v); y += 24;
        toggle(x0, y, "Show +/- changes", () -> c.showMoneyChange, v -> c.showMoneyChange = v); y += 24;
        toggle(x0, y, "Show per minute", () -> c.showPerMinute, v -> c.showPerMinute = v); y += 24;
        toggle(x0, y, "Background", () -> c.moneyBackground, v -> c.moneyBackground = v); y += 24;
        addRenderableWidget(new ConfigSlider(x0, y, 150, 20, 0, 100, c.moneyBgOpacity,
                v -> "BG opacity: " + (int) Math.round(v) + "%", v -> c.moneyBgOpacity = (int) Math.round(v))); y += 24;
        addRenderableWidget(new ConfigSlider(x0, y, 150, 20, 0.5, 4, c.moneyScale,
                v -> String.format("Size: %.1fx", v), v -> c.moneyScale = (float) (Math.round(v * 10) / 10.0))); y += 24;
        addRenderableWidget(Button.builder(Component.literal("Reset session"), btn -> MoneyTracker.resetSession())
                .bounds(x0, y, 150, 20).build());

        int rx = x0 + 170;
        int ry = 46;
        EditBox nameBox = new EditBox(this.font, rx, ry, 100, 20, Component.literal("Player"));
        nameBox.setMaxLength(32);
        nameBox.setHint(Component.literal("Player name"));
        addRenderableWidget(nameBox);
        addRenderableWidget(Button.builder(Component.literal("Add"), btn -> {
            String n = nameBox.getValue().trim();
            if (n.isEmpty()) return;
            for (String existing : c.trackedPlayers) {
                if (existing.equalsIgnoreCase(n)) return;
            }
            c.trackedPlayers.add(n);
            rebuildWidgets();
        }).bounds(rx + 104, ry, 46, 20).build());
        ry += 24;

        EditBox objBox = new EditBox(this.font, rx, ry, 150, 20, Component.literal("Objective"));
        objBox.setMaxLength(64);
        objBox.setHint(Component.literal("Objective (blank = auto)"));
        objBox.setValue(c.objectiveName);
        objBox.setResponder(s -> c.objectiveName = s);
        addRenderableWidget(objBox);
        ry += 24;

        EditBox kwBox = new EditBox(this.font, rx, ry, 150, 20, Component.literal("Sidebar words"));
        kwBox.setMaxLength(64);
        kwBox.setHint(Component.literal("Sidebar words"));
        kwBox.setValue(c.sidebarKeyword);
        kwBox.setResponder(s -> c.sidebarKeyword = s);
        addRenderableWidget(kwBox);
        ry += 24;

        EditBox symBox = new EditBox(this.font, rx, ry, 150, 20, Component.literal("Currency"));
        symBox.setMaxLength(4);
        symBox.setHint(Component.literal("Currency symbol"));
        symBox.setValue(c.currencySymbol);
        symBox.setResponder(s -> c.currencySymbol = s);
        addRenderableWidget(symBox);
        ry += 28;

        int shown = 0;
        for (String name : new java.util.ArrayList<>(c.trackedPlayers)) {
            if (shown++ >= 6) break;
            addRenderableWidget(Button.builder(Component.literal("- " + name), btn -> {
                c.trackedPlayers.remove(name);
                rebuildWidgets();
            }).bounds(rx, ry, 150, 20).build());
            ry += 22;
        }
    }

    private void initLayout() {
        ModConfig c = ModConfig.get();
        String[] names = {"Top-left", "Top-right", "Bottom-left", "Bottom-right"};
        float[][] pos = {{0f, 0f}, {1f, 0f}, {0f, 1f}, {1f, 1f}};
        for (int i = 0; i < 4; i++) {
            final float px = pos[i][0], py = pos[i][1];
            addRenderableWidget(Button.builder(Component.literal("Timer: " + names[i]), btn -> {
                c.timerX = px;
                c.timerY = py;
            }).bounds(x0, 46 + i * 22, 150, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Money: " + names[i]), btn -> {
                c.moneyX = px;
                c.moneyY = py;
            }).bounds(x0 + 170, 46 + i * 22, 150, 20).build());
        }
    }

    // ------------------------------------------------------------ colour logic

    private void applyColor() {
        ModConfig c = ModConfig.get();
        int rgb = hsvToRgb(hue, sat, val);
        c.setColor(target, rgb);
        if (hexBox != null) {
            updatingHex = true;
            hexBox.setValue(String.format("#%06X", rgb & 0xFFFFFF));
            updatingHex = false;
        }
    }

    static int hsvToRgb(float h, float s, float v) {
        float hh = (h - (float) Math.floor(h)) * 6f;
        int i = (int) Math.floor(hh);
        float f = hh - i;
        float p = v * (1f - s);
        float q = v * (1f - s * f);
        float t = v * (1f - s * (1f - f));
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }

    static float[] rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        float h;
        if (d == 0) h = 0;
        else if (max == r) h = ((g - b) / d) % 6f;
        else if (max == g) h = (b - r) / d + 2f;
        else h = (r - g) / d + 4f;
        h /= 6f;
        if (h < 0) h += 1f;
        float s = max == 0 ? 0 : d / max;
        return new float[] {h, s, max};
    }

    private void pickFromWheel(double mx, double my) {
        double dx = mx - wheelCx;
        double dy = my - wheelCy;
        double dist = Math.sqrt(dx * dx + dy * dy);
        hue = (float) ((Math.atan2(dy, dx) / (2 * Math.PI) + 1.0) % 1.0);
        sat = (float) Math.min(1.0, dist / WHEEL_R);
        applyColor();
    }

    // ------------------------------------------------------------ rendering

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);

        g.text(this.font, "SpeedRunner", 6, 6, 0xFFFFFFFF, true);

        if (tab == Tab.COLORS) {
            drawWheel(g);
            int sx = wheelCx - 70;
            int sy = wheelCy + WHEEL_R + 8 + 48;
            g.fill(sx, sy, sx + 140, sy + 10, GfxUtil.opaque(ModConfig.get().getColor(target)));
            TimerHud.renderSample(g, sx, sy + 14, 1f);
            MoneyHud.renderSample(g, sx, sy + 40, 1f);
        } else if (tab == Tab.LAYOUT) {
            TimerHud.render(g, true);
            MoneyHud.render(g, true);
            String hint = "Drag the timer and money panel with your mouse";
            g.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, 46 + 4 * 22 + 6, 0xFFFFFFFF, true);
        } else if (tab == Tab.MONEY) {
            g.text(this.font, "Tracked players", x0 + 170, 46 + 24 * 4 + 4 - 2, 0xFFAAAAAA, true);
            g.text(this.font, "Use \"me\" for yourself", x0 + 170, 46 + 24 * 4 + 14, 0xFF777777, true);
        }
    }

    private void drawWheel(GuiGraphicsExtractor g) {
        for (int py = -WHEEL_R; py < WHEEL_R; py += 2) {
            for (int px = -WHEEL_R; px < WHEEL_R; px += 2) {
                double cx = px + 1, cy = py + 1;
                double d = Math.sqrt(cx * cx + cy * cy);
                if (d > WHEEL_R) continue;
                float h = (float) ((Math.atan2(cy, cx) / (2 * Math.PI) + 1.0) % 1.0);
                float s = (float) (d / WHEEL_R);
                int rgb = hsvToRgb(h, s, val);
                g.fill(wheelCx + px, wheelCy + py, wheelCx + px + 2, wheelCy + py + 2, GfxUtil.opaque(rgb));
            }
        }
        double ang = hue * 2 * Math.PI;
        int mx = (int) Math.round(wheelCx + Math.cos(ang) * sat * WHEEL_R);
        int my = (int) Math.round(wheelCy + Math.sin(ang) * sat * WHEEL_R);
        g.outline(mx - 3, my - 3, 7, 7, 0xFFFFFFFF);
        g.outline(mx - 2, my - 2, 5, 5, 0xFF000000);
    }

    // ------------------------------------------------------------ mouse

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        if (tab == Tab.COLORS) {
            double dx = mx - wheelCx, dy = my - wheelCy;
            if (dx * dx + dy * dy <= (WHEEL_R + 2) * (WHEEL_R + 2)) {
                wheelDrag = true;
                pickFromWheel(mx, my);
                return true;
            }
        } else if (tab == Tab.LAYOUT) {
            if (inside(mx, my, MoneyHud.bx, MoneyHud.by, MoneyHud.bw, MoneyHud.bh)) {
                dragWhat = 2;
                grabX = mx - MoneyHud.bx;
                grabY = my - MoneyHud.by;
                return true;
            }
            if (inside(mx, my, TimerHud.bx, TimerHud.by, TimerHud.bw, TimerHud.bh)) {
                dragWhat = 1;
                grabX = mx - TimerHud.bx;
                grabY = my - TimerHud.by;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (wheelDrag) {
            pickFromWheel(event.x(), event.y());
            return true;
        }
        if (dragWhat != 0) {
            ModConfig c = ModConfig.get();
            if (dragWhat == 1) {
                c.timerX = fraction(event.x() - grabX, this.width - TimerHud.bw);
                c.timerY = fraction(event.y() - grabY, this.height - TimerHud.bh);
            } else {
                c.moneyX = fraction(event.x() - grabX, this.width - MoneyHud.bw);
                c.moneyY = fraction(event.y() - grabY, this.height - MoneyHud.bh);
            }
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        wheelDrag = false;
        dragWhat = 0;
        return super.mouseReleased(event);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static float fraction(double pos, int range) {
        if (range <= 0) return 0f;
        return Mth.clamp((float) (pos / range), 0f, 1f);
    }

    @Override
    public void onClose() {
        ModConfig.save();
        this.minecraft.gui.setScreen(parent);
    }

    // ------------------------------------------------------------ slider widget

    private static class ConfigSlider extends AbstractSliderButton {
        private final double min;
        private final double max;
        private final DoubleFunction<String> label;
        private final DoubleConsumer onChange;

        ConfigSlider(int x, int y, int w, int h, double min, double max, double current,
                     DoubleFunction<String> label, DoubleConsumer onChange) {
            super(x, y, w, h, Component.empty(), (current - min) / (max - min));
            this.min = min;
            this.max = max;
            this.label = label;
            this.onChange = onChange;
            updateMessage();
        }

        private double mapped() {
            return min + this.value * (max - min);
        }

        void set(double v) {
            this.value = Mth.clamp(v, 0.0, 1.0);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (label == null) return;
            setMessage(Component.literal(label.apply(mapped())));
        }

        @Override
        protected void applyValue() {
            onChange.accept(mapped());
        }
    }
}
