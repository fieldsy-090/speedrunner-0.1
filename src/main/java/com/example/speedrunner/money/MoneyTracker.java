package com.example.speedrunner.money;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.speedrunner.config.ModConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

/**
 * Reads money ONLY from information the server already sends to your client for display:
 * the scoreboard (any objective) and the sidebar text. It never sends anything to the server.
 * If a server does not show a player's balance in its scoreboard, there is nothing to read.
 */
public final class MoneyTracker {
    public static final class Entry {
        public final String configName;
        public String shownName;
        public Double value;
        public double start;
        public boolean hasStart;
        public long startMs;
        public double delta;
        public long deltaMs;

        Entry(String configName) {
            this.configName = configName;
            this.shownName = configName;
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static final Pattern NUMBER =
            Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)\\s*([kKmMbB])?(?![a-zA-Z])");
    private static final String[] MONEY_WORDS =
            {"money", "bal", "coin", "cash", "eco", "gold", "gem", "token", "$"};

    private MoneyTracker() {}

    public static Collection<Entry> entries() {
        return ENTRIES.values();
    }

    public static void resetSession() {
        for (Entry e : ENTRIES.values()) {
            e.hasStart = false;
            e.delta = 0;
        }
    }

    public static void tick(Minecraft mc) {
        ModConfig cfg = ModConfig.get();

        // Keep entries in sync with the configured list
        List<String> keys = new ArrayList<>();
        for (String n : cfg.trackedPlayers) {
            String k = n.toLowerCase(Locale.ROOT);
            keys.add(k);
            ENTRIES.computeIfAbsent(k, kk -> new Entry(n));
        }
        ENTRIES.keySet().retainAll(keys);

        if (mc.level == null || mc.player == null) {
            return;
        }

        Scoreboard sb = mc.level.getScoreboard();
        String self = mc.player.getName().getString();
        long now = System.currentTimeMillis();
        Double sidebarValue = null;
        boolean sidebarRead = false;

        for (Entry e : ENTRIES.values()) {
            boolean me = e.configName.equalsIgnoreCase("me");
            String lookup = me ? self : e.configName;
            e.shownName = lookup;

            Double v = readObjective(sb, lookup, cfg.objectiveName.trim());
            if (v == null && (me || lookup.equalsIgnoreCase(self))) {
                if (!sidebarRead) {
                    sidebarValue = readSidebar(sb, cfg.sidebarKeyword);
                    sidebarRead = true;
                }
                v = sidebarValue;
            }
            if (v == null) {
                continue;
            }
            if (e.value != null && v.doubleValue() != e.value.doubleValue()) {
                double change = v - e.value;
                e.delta = (now - e.deltaMs < 3000) ? e.delta + change : change;
                e.deltaMs = now;
            }
            e.value = v;
            if (!e.hasStart) {
                e.hasStart = true;
                e.start = v;
                e.startMs = now;
            }
        }
    }

    private static Double readObjective(Scoreboard sb, String name, String wanted) {
        ScoreHolder holder = ScoreHolder.forNameOnly(name);
        for (Objective o : sb.getObjectives()) {
            if (!wanted.isEmpty()) {
                if (!o.getName().equalsIgnoreCase(wanted)) {
                    continue;
                }
            } else if (!looksLikeMoney(o)) {
                continue; // auto mode: only objectives that look like money, never health/kills/etc.
            }
            ReadOnlyScoreInfo info = sb.getPlayerScoreInfo(holder, o);
            if (info != null) {
                return (double) info.value();
            }
        }
        return null;
    }

    private static boolean looksLikeMoney(Objective o) {
        String text = (o.getName() + " " + o.getDisplayName().getString()).toLowerCase(Locale.ROOT);
        for (String w : MONEY_WORDS) {
            if (text.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private static Double readSidebar(Scoreboard sb, String keywordList) {
        Objective side = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (side == null || keywordList == null || keywordList.isBlank()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        List<Integer> scores = new ArrayList<>();
        for (PlayerScoreEntry e : sb.listPlayerScores(side)) {
            Component c = e.display();
            if (c == null) {
                c = PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), Component.literal(e.owner()));
            }
            lines.add(ChatFormatting.stripFormatting(c.getString()));
            scores.add(e.value());
        }
        String[] words = keywordList.toLowerCase(Locale.ROOT).split(",");
        for (int i = 0; i < lines.size(); i++) {
            String low = lines.get(i).toLowerCase(Locale.ROOT);
            boolean hit = false;
            for (String w : words) {
                if (!w.isBlank() && low.contains(w.trim())) {
                    hit = true;
                    break;
                }
            }
            if (!hit) {
                continue;
            }
            Double v = parseNumber(lines.get(i));
            if (v == null && i + 1 < lines.size()) {
                v = parseNumber(lines.get(i + 1));
            }
            if (v == null) {
                v = (double) scores.get(i);
            }
            return v;
        }
        return null;
    }

    static Double parseNumber(String s) {
        Matcher m = NUMBER.matcher(s);
        if (!m.find()) {
            return null;
        }
        try {
            double v = Double.parseDouble(m.group(1).replace(",", ""));
            String suffix = m.group(2);
            if (suffix != null) {
                switch (Character.toLowerCase(suffix.charAt(0))) {
                    case 'k' -> v *= 1_000d;
                    case 'm' -> v *= 1_000_000d;
                    case 'b' -> v *= 1_000_000_000d;
                    default -> { }
                }
            }
            return v;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String formatMoney(double v, ModConfig c) {
        double a = Math.abs(v);
        String num;
        if (c.compactNumbers && a >= 1_000d) {
            if (a >= 1_000_000_000d) num = trim(a / 1_000_000_000d) + "B";
            else if (a >= 1_000_000d) num = trim(a / 1_000_000d) + "M";
            else num = trim(a / 1_000d) + "K";
        } else if (a == Math.floor(a)) {
            num = String.format(Locale.US, "%,d", (long) a);
        } else {
            num = String.format(Locale.US, "%,.2f", a);
        }
        return (v < 0 ? "-" : "") + c.currencySymbol + num;
    }

    private static String trim(double d) {
        String s = String.format(Locale.US, "%.2f", d);
        if (s.contains(".")) {
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return s;
    }
}
