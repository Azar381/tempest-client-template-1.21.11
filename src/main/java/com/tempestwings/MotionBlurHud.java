package com.tempestwings;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * Lightweight "motion blur": soft speed streaks along the screen edges that grow with how fast you turn
 * your camera and how fast you move. It is a HUD overlay (a handful of translucent rectangles per
 * frame) - it does not blend previous frames, so it costs next to nothing.
 */
public final class MotionBlurHud {
    private MotionBlurHud() {}

    private static float lastYaw = Float.NaN;
    private static float lastPitch;
    /** smoothed 0..1 strengths */
    private static float sideways;
    private static float vertical;
    private static float speedy;
    private static float yawSign = 1f;

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || !WingConfig.motionBlur) {
            sideways = 0f;
            vertical = 0f;
            speedy = 0f;
            lastYaw = Float.NaN;
            return;
        }
        float yaw = p.getYaw();
        float pitch = p.getPitch();
        float dYaw = Float.isNaN(lastYaw) ? 0f : wrap(yaw - lastYaw);
        float dPitch = Float.isNaN(lastYaw) ? 0f : pitch - lastPitch;
        lastYaw = yaw;
        lastPitch = pitch;
        if (Math.abs(dYaw) > 0.5f) {
            yawSign = Math.signum(dYaw);
        }
        double v = p.getVelocity().length();

        float tSide = clamp01(Math.abs(dYaw) / 28f);
        float tVert = clamp01(Math.abs(dPitch) / 20f);
        // sprinting is ~0.28 blocks/tick, a gliding / diving player is well above 1
        float tSpeed = clamp01((float) (v - 0.45) / 1.1f);
        sideways += (tSide - sideways) * 0.45f;
        vertical += (tVert - vertical) * 0.45f;
        speedy += (tSpeed - speedy) * 0.20f;
    }

    public static void render(DrawContext ctx) {
        if (!WingConfig.motionBlur) {
            return;
        }
        float k = WingConfig.blurStrength;
        float s = sideways * k;
        float v = vertical * k;
        float f = speedy * k;
        if (s < 0.02f && v < 0.02f && f < 0.02f) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        // flickers about 20 times a second so the lines look like they rush past
        long seed = (System.currentTimeMillis() / 50L) * 7919L;

        if (s >= 0.02f) {
            // horizontal streaks, longer on the side the view is moving away from
            int lines = 6 + Math.round(18 * s);
            for (int i = 0; i < lines; i++) {
                int y = (int) (hash(seed + i * 31L) * h);
                int len = (int) (w * (0.06f + 0.22f * s) * (0.4f + hash(seed + i * 17L)));
                int a = Math.round(255 * (0.06f + 0.22f * s) * (0.5f + 0.5f * hash(seed + i * 5L)));
                boolean left = (i & 1) == 0 ? yawSign > 0 : yawSign < 0;
                int x1 = left ? 0 : w - len;
                ctx.fill(x1, y, x1 + len, y + 1, (a << 24) | 0xFFFFFF);
            }
            edgeFade(ctx, w, h, true, s * 0.35f);
        }
        if (v >= 0.02f) {
            int lines = 4 + Math.round(12 * v);
            for (int i = 0; i < lines; i++) {
                int x = (int) (hash(seed + i * 43L + 9L) * w);
                int len = (int) (h * (0.05f + 0.18f * v) * (0.4f + hash(seed + i * 13L + 3L)));
                int a = Math.round(255 * (0.06f + 0.20f * v) * (0.5f + 0.5f * hash(seed + i * 11L + 1L)));
                int y1 = (i & 1) == 0 ? 0 : h - len;
                ctx.fill(x, y1, x + 1, y1 + len, (a << 24) | 0xFFFFFF);
            }
        }
        if (f >= 0.02f) {
            // speed lines rushing towards the centre from all four edges
            int lines = 8 + Math.round(22 * f);
            for (int i = 0; i < lines; i++) {
                float t = hash(seed + i * 101L + 7L);
                int a = Math.round(255 * (0.08f + 0.30f * f) * (0.5f + 0.5f * hash(seed + i * 3L + 2L)));
                int color = (a << 24) | 0xFFFFFF;
                int side = i & 3;
                if (side < 2) {
                    int y = (int) (t * h);
                    int len = (int) (w * (0.05f + 0.16f * f) * (0.5f + hash(seed + i * 19L)));
                    int x1 = side == 0 ? 0 : w - len;
                    ctx.fill(x1, y, x1 + len, y + 1, color);
                } else {
                    int x = (int) (t * w);
                    int len = (int) (h * (0.05f + 0.16f * f) * (0.5f + hash(seed + i * 23L)));
                    int y1 = side == 2 ? 0 : h - len;
                    ctx.fill(x, y1, x + 1, y1 + len, color);
                }
            }
            edgeFade(ctx, w, h, false, f * 0.30f);
        }
    }

    /** A thin dark smear on the left/right (or all) edges, built from a few translucent columns/rows. */
    private static void edgeFade(DrawContext ctx, int w, int h, boolean sidesOnly, float strength) {
        int band = Math.max(6, w / 14);
        int steps = 6;
        for (int i = 0; i < steps; i++) {
            float t = 1f - i / (float) steps;
            int a = Math.round(255 * strength * 0.5f * t * t);
            if (a <= 0) {
                continue;
            }
            int x = i * band / steps;
            int xe = (i + 1) * band / steps;
            int color = a << 24;
            ctx.fill(x, 0, xe, h, color);
            ctx.fill(w - xe, 0, w - x, h, color);
            if (!sidesOnly) {
                int bandH = Math.max(4, h / 14);
                int y = i * bandH / steps;
                int ye = (i + 1) * bandH / steps;
                ctx.fill(0, y, w, ye, color);
                ctx.fill(0, h - ye, w, h - y, color);
            }
        }
    }

    private static float hash(long n) {
        n ^= n << 13;
        n ^= n >>> 7;
        n ^= n << 17;
        return ((n & 0xFFFFFFL) / (float) 0x1000000);
    }

    private static float wrap(float d) {
        while (d > 180f) {
            d -= 360f;
        }
        while (d < -180f) {
            d += 360f;
        }
        return d;
    }

    private static float clamp01(float x) {
        return x < 0f ? 0f : Math.min(x, 1f);
    }
}
