package com.tempestwings;

import java.util.List;
import java.util.Locale;

/** Builds the /summon command for the practice bot. Pure string code, no Minecraft classes. */
public final class BotCommand {
    private BotCommand() {}

    public static final List<String> LEVELS = List.of("Easy", "Normal", "Hard", "Hacker");
    public static final List<String> KITS = List.of("Sword", "Axe");

    private static final String[] GEAR = {"iron", "diamond", "netherite", "netherite"};
    private static final int[] HEALTH = {20, 30, 40, 60};
    private static final double[] SPEED = {0.20, 0.25, 0.30, 0.38};
    private static final double[] DAMAGE = {1, 2, 3, 4};
    private static final double[] RANGE = {24, 32, 48, 64};

    public static final String TAG = "tw_bot";

    private static String item(String id) {
        return "{id:\"minecraft:" + id + "\",count:1}";
    }

    public static String summon(int level, int kit) {
        int l = Math.max(0, Math.min(LEVELS.size() - 1, level));
        String g = GEAR[l];
        String weapon = g + (kit == 1 ? "_axe" : "_sword");
        return String.format(Locale.ROOT,
                "summon minecraft:zombie ~ ~ ~ {CustomName:\"PvP Bot (%s)\",CustomNameVisible:1b,Tags:[\"%s\"],"
                        + "PersistenceRequired:1b,IsBaby:0b,CanPickUpLoot:0b,Health:%df,"
                        + "equipment:{mainhand:%s,head:%s,chest:%s,legs:%s,feet:%s},"
                        + "drop_chances:{mainhand:0f,head:0f,chest:0f,legs:0f,feet:0f},"
                        + "attributes:[{id:\"minecraft:max_health\",base:%d.0d},{id:\"minecraft:movement_speed\",base:%.2fd},"
                        + "{id:\"minecraft:attack_damage\",base:%.1fd},{id:\"minecraft:follow_range\",base:%.1fd}]}",
                LEVELS.get(l), TAG, HEALTH[l], item(weapon), item(g + "_helmet"), item(g + "_chestplate"),
                item(g + "_leggings"), item(g + "_boots"), HEALTH[l], SPEED[l], DAMAGE[l], RANGE[l]);
    }

    public static String remove() {
        return "kill @e[tag=" + TAG + "]";
    }
}
