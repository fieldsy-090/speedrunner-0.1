package com.example.speedrunner.config;

public enum ColorTarget {
    ALL("All (linked)"),
    HOURS("Hours"),
    MINUTES("Minutes"),
    SECONDS("Seconds"),
    MILLIS("Milliseconds"),
    SEPARATORS("Separators"),
    MONEY("Money text"),
    GAIN("Money gain"),
    LOSS("Money loss");

    public final String label;

    ColorTarget(String label) {
        this.label = label;
    }

    /** True for the five individual parts of the timer (not "All", not money). */
    public boolean isSegment() {
        return ordinal() >= HOURS.ordinal() && ordinal() <= SEPARATORS.ordinal();
    }
}
