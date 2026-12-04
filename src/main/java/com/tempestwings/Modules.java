package com.tempestwings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Every on/off module, grouped by category. The Home page lists these and counts them. */
public final class Modules {
    private Modules() {}

    public record Mod(String name, String category, BooleanSupplier on, Consumer<Boolean> set) {}

    public static final String[] CATEGORIES = {"Wings", "Combat", "Movement", "Player", "Visuals", "World", "HUD"};
    public static final List<Mod> ALL = new ArrayList<>();

    static {
        add("Wings", "Wings", () -> WingConfig.enabled, v -> WingConfig.enabled = v);
        add("Hit effect", "Combat", () -> WingConfig.hitFx, v -> WingConfig.hitFx = v);
        add("Kill effect", "Combat", () -> WingConfig.killFx, v -> WingConfig.killFx = v);
        add("Jump circle", "Movement", () -> WingConfig.jumpFx, v -> WingConfig.jumpFx = v);
        add("Drift", "Movement", () -> WingConfig.driftFx, v -> WingConfig.driftFx = v);
        add("Zoom", "Player", () -> WingConfig.zoomOn, v -> WingConfig.zoomOn = v);
        add("Custom crosshair", "Player", () -> WingConfig.xhOn, v -> WingConfig.xhOn = v);
        add("Motion blur", "Visuals", () -> WingConfig.motionBlur, v -> WingConfig.motionBlur = v);
        add("Hide weather", "World", () -> WingConfig.hideWeather, v -> WingConfig.hideWeather = v);
        for (int i = 0; i < HudOverlay.NAMES.length; i++) {
            int n = i;
            add("HUD: " + HudOverlay.NAMES[i], "HUD", () -> WingConfig.hudOn[n], v -> WingConfig.hudOn[n] = v);
        }
    }

    private static void add(String name, String category, BooleanSupplier on, Consumer<Boolean> set) {
        ALL.add(new Mod(name, category, on, set));
    }

    public static int enabled() {
        int n = 0;
        for (Mod m : ALL) {
            if (m.on().getAsBoolean()) {
                n++;
            }
        }
        return n;
    }
}
