package com.tempestwings;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Real usage numbers for the Home page: how long the client has been open this session, today and in total,
 * and how often it was launched. Kept in its own file so "Reset all settings" and profiles never touch it.
 */
public final class PlayStats {
    private PlayStats() {}

    private static final long START = System.currentTimeMillis();
    private static long baseTotal;
    private static long baseToday;
    private static int launches;
    private static long lastSave = START;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("tempestclient-stats.properties");
    }

    public static void load() {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file())) {
            p.load(in);
        } catch (IOException e) {
            // first launch: all zeros
        }
        baseTotal = num(p, "totalSeconds");
        launches = (int) num(p, "launches") + 1;
        // shortcut: a session running across midnight keeps counting into the day it started on
        baseToday = LocalDate.now().toString().equals(p.getProperty("day")) ? num(p, "todaySeconds") : 0L;
        save();
    }

    private static long num(Properties p, String key) {
        try {
            return Math.max(0L, Long.parseLong(p.getProperty(key, "0").trim()));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /** Saves about once a minute; call every tick. */
    public static void tick() {
        if (System.currentTimeMillis() - lastSave > 60_000L) {
            save();
        }
    }

    public static void save() {
        lastSave = System.currentTimeMillis();
        Properties p = new Properties();
        p.setProperty("totalSeconds", Long.toString(total()));
        p.setProperty("todaySeconds", Long.toString(today()));
        p.setProperty("day", LocalDate.now().toString());
        p.setProperty("launches", Integer.toString(launches));
        try (Writer out = Files.newBufferedWriter(file())) {
            p.store(out, "TEMPEST CLIENT usage stats (time the client has been open)");
        } catch (IOException ignored) {
            // stats just won't persist
        }
    }

    public static long session() {
        return (System.currentTimeMillis() - START) / 1000L;
    }

    public static long today() {
        return baseToday + session();
    }

    public static long total() {
        return baseTotal + session();
    }

    public static int launches() {
        return launches;
    }

    public static String fmt(long seconds) {
        long h = seconds / 3600L;
        long m = seconds / 60L % 60L;
        return h > 0 ? h + "h " + m + "m" : m + "m " + seconds % 60L + "s";
    }
}
