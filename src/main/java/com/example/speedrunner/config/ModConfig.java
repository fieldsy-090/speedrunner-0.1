package com.example.speedrunner.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/** All SpeedRunner settings. Saved to config/speedrunner.json. Colours are ARGB ints. */
public class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig instance = new ModConfig();

    // ---- Timer
    public boolean timerEnabled = true;
    public TimerStyle timerStyle = TimerStyle.SPEEDRUN;
    public boolean linkColors = true;
    public int colorAll = 0xFF00FF00;
    public int colorHours = 0xFF00FF00;
    public int colorMinutes = 0xFF00FF00;
    public int colorSeconds = 0xFF00FF00;
    public int colorMillis = 0xFF00FF00;
    public int colorSeparators = 0xFF00FF00;
    public boolean showMillis = true;
    public int millisDigits = 2;
    public boolean hideHoursWhenZero = true;
    public boolean timerBackground = true;
    public int timerBgOpacity = 50;
    public boolean textShadow = true;
    public float timerScale = 1.5f;
    public float timerX = 0.0f; // 0 = left edge, 1 = right edge
    public float timerY = 0.0f; // 0 = top edge, 1 = bottom edge
    public boolean showSplits = true;
    public boolean autoStartOnJoin = false;

    // ---- Money tracker
    public boolean moneyEnabled = false;
    public List<String> trackedPlayers = new ArrayList<>(List.of("me"));
    public String objectiveName = "";
    public String sidebarKeyword = "balance,money,coins";
    public String currencySymbol = "$";
    public boolean showNames = true;
    public boolean compactNumbers = false;
    public boolean showMoneyChange = true;
    public boolean showPerMinute = false;
    public boolean moneyBackground = false;
    public int moneyBgOpacity = 35;
    public int moneyColor = 0xFFFFD700;
    public int moneyGainColor = 0xFF55FF55;
    public int moneyLossColor = 0xFFFF5555;
    public float moneyScale = 1.0f;
    public float moneyX = 1.0f;
    public float moneyY = 0.45f;

    public static ModConfig get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("speedrunner.json");
    }

    public static void load() {
        Path f = file();
        if (Files.exists(f)) {
            try {
                ModConfig loaded = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), ModConfig.class);
                if (loaded != null) {
                    instance = loaded;
                }
            } catch (Exception e) {
                System.err.println("[SpeedRunner] Could not read config, using defaults: " + e);
            }
        }
        instance.sanitize();
        save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[SpeedRunner] Could not save config: " + e);
        }
    }

    private void sanitize() {
        if (timerStyle == null) timerStyle = TimerStyle.SPEEDRUN;
        if (trackedPlayers == null) trackedPlayers = new ArrayList<>();
        if (objectiveName == null) objectiveName = "";
        if (sidebarKeyword == null) sidebarKeyword = "";
        if (currencySymbol == null) currencySymbol = "";
        millisDigits = Math.max(1, Math.min(3, millisDigits));
        timerScale = Math.max(0.5f, Math.min(4f, timerScale));
        moneyScale = Math.max(0.5f, Math.min(4f, moneyScale));
        timerX = Math.max(0f, Math.min(1f, timerX));
        timerY = Math.max(0f, Math.min(1f, timerY));
        moneyX = Math.max(0f, Math.min(1f, moneyX));
        moneyY = Math.max(0f, Math.min(1f, moneyY));
        timerBgOpacity = Math.max(0, Math.min(100, timerBgOpacity));
        moneyBgOpacity = Math.max(0, Math.min(100, moneyBgOpacity));
    }

    /** Stored colour for a target (ignores the "link" setting). */
    public int getColor(ColorTarget t) {
        return switch (t) {
            case ALL -> colorAll;
            case HOURS -> colorHours;
            case MINUTES -> colorMinutes;
            case SECONDS -> colorSeconds;
            case MILLIS -> colorMillis;
            case SEPARATORS -> colorSeparators;
            case MONEY -> moneyColor;
            case GAIN -> moneyGainColor;
            case LOSS -> moneyLossColor;
        };
    }

    public void setColor(ColorTarget t, int argb) {
        int c = 0xFF000000 | (argb & 0xFFFFFF);
        switch (t) {
            case ALL -> colorAll = c;
            case HOURS -> colorHours = c;
            case MINUTES -> colorMinutes = c;
            case SECONDS -> colorSeconds = c;
            case MILLIS -> colorMillis = c;
            case SEPARATORS -> colorSeparators = c;
            case MONEY -> moneyColor = c;
            case GAIN -> moneyGainColor = c;
            case LOSS -> moneyLossColor = c;
        }
    }

    /** Colour actually used when drawing: respects "link all colours". */
    public int drawColor(ColorTarget t) {
        if (linkColors && t.isSegment()) {
            return colorAll;
        }
        return getColor(t);
    }
}
