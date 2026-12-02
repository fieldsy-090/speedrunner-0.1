package com.example.speedrunner.timer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A plain real-time stopwatch. Purely client-side and cosmetic. */
public final class RunTimer {
    public enum State { IDLE, RUNNING, PAUSED }

    private static State state = State.IDLE;
    private static long startNanos;
    private static long accumulatedMs;
    private static final List<Long> SPLITS = new ArrayList<>();

    private RunTimer() {}

    public static State state() {
        return state;
    }

    public static long elapsedMs() {
        if (state == State.RUNNING) {
            return accumulatedMs + (System.nanoTime() - startNanos) / 1_000_000L;
        }
        return accumulatedMs;
    }

    public static void toggle() {
        switch (state) {
            case IDLE, PAUSED -> {
                startNanos = System.nanoTime();
                state = State.RUNNING;
            }
            case RUNNING -> {
                accumulatedMs = elapsedMs();
                state = State.PAUSED;
            }
        }
    }

    public static void start() {
        if (state != State.RUNNING) {
            toggle();
        }
    }

    public static void reset() {
        state = State.IDLE;
        accumulatedMs = 0;
        SPLITS.clear();
    }

    public static void split() {
        if (state != State.IDLE) {
            SPLITS.add(elapsedMs());
        }
    }

    public static List<Long> splits() {
        return SPLITS;
    }

    /** "1:02:03.45" or "2:03.45" depending on size. digits = 0..3 decimal places. */
    public static String format(long ms, int digits) {
        long h = ms / 3_600_000L;
        long m = (ms / 60_000L) % 60;
        long s = (ms / 1000L) % 60;
        String base = h > 0
                ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.US, "%d:%02d", m, s);
        if (digits > 0) {
            base += "." + String.format(Locale.US, "%03d", ms % 1000L).substring(0, digits);
        }
        return base;
    }
}
