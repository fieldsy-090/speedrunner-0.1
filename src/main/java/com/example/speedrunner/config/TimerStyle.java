package com.example.speedrunner.config;

public enum TimerStyle {
    SPEEDRUN("Speedrun"),
    MINECRAFT("Minecraft font"),
    DIGITAL("Digital");

    public final String label;

    TimerStyle(String label) {
        this.label = label;
    }

    public TimerStyle next() {
        TimerStyle[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
