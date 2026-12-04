package com.tempestwings;

import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/**
 * Hit effect, kill effect, jump circle and drift, drawn with {@link TempestParticles} on your own client, so
 * nothing is sent to a server. Only the Dust style takes a colour; the other styles have a fixed one.
 */
public final class VisualFx {
    private VisualFx() {}

    public static final String[] COLORS = {"Crimson", "Violet", "Cyan", "Gold", "Mint", "White", "Rose"};
    private static final int[] RGB = {0xE3263A, 0x8B7CFF, 0x5CC8FF, 0xFFD166, 0x3DDC97, 0xFFFFFF, 0xFF6B9A};
    public static final String[] STYLES = {"Dust (colored)", "Crit", "Magic hit", "Flame", "Soul fire", "End rod"};

    /** How long after a swing a death still counts as your kill. */
    private static final int KILL_WINDOW_TICKS = 40;

    private static Entity target;
    private static int targetTicks;
    private static boolean wasOnGround = true;
    private static int driftClock;

    public static int rgb(int color) {
        return RGB[Math.max(0, Math.min(RGB.length - 1, color))];
    }

    private record Look(TempestParticles.Sprite sprite, int rgb, float size, float gravity) {}

    private static Look look(int style, int color) {
        return switch (style) {
            case 1 -> new Look(TempestParticles.Sprite.STREAK, 0xFFD9A0, 0.24f, 0.012f);
            case 2 -> new Look(TempestParticles.Sprite.SPARK, 0x7FD6FF, 0.24f, 0f);
            case 3 -> new Look(TempestParticles.Sprite.FLAME, 0xFF8A2A, 0.24f, -0.002f);
            case 4 -> new Look(TempestParticles.Sprite.FLAME, 0x4FE3F0, 0.24f, -0.002f);
            case 5 -> new Look(TempestParticles.Sprite.GLOW, 0xF4F1FF, 0.28f, 0.003f);
            default -> new Look(TempestParticles.Sprite.MOTE, rgb(color), 0.15f, 0.008f);
        };
    }

    /** Called when you swing at an entity (Fabric AttackEntityCallback, client side only). */
    public static void onAttack(Entity entity) {
        if (!(entity instanceof LivingEntity)) {
            return;
        }
        target = entity;
        targetTicks = KILL_WINDOW_TICKS;
        if (WingConfig.hitFx) {
            burst(entity, look(WingConfig.hitStyle, WingConfig.hitColor), WingConfig.hitAmount, 0.12);
        }
    }

    public static void tick(MinecraftClient mc) {
        ClientWorld world = mc.world;
        ClientPlayerEntity me = mc.player;
        if (world == null || me == null) {
            target = null;
            return;
        }
        if (target != null) {
            if (!target.isAlive()) {
                if (WingConfig.killFx) {
                    Look kill = look(WingConfig.killStyle, WingConfig.killColor);
                    TempestParticles.spawn(TempestParticles.Sprite.GLOW, target.getX(), target.getBodyY(0.5), target.getZ(),
                            0, 0, 0, kill.rgb(), 2.2f, 10, 0f, 1f);
                    burst(target, kill, WingConfig.killAmount, 0.22);
                }
                target = null;
            } else if (--targetTicks <= 0) {
                target = null;
            }
        }

        boolean ground = me.isOnGround();
        if (WingConfig.jumpFx && wasOnGround && !ground && me.getVelocity().y > 0.1) {
            ring(me.getX(), me.getY() + 0.05, me.getZ(), rgb(WingConfig.jumpColor), WingConfig.jumpSize);
        }
        wasOnGround = ground;

        if (WingConfig.driftFx && (++driftClock & 1) == 0) {
            drift(me);
        }
    }

    private static void burst(Entity e, Look fx, int amount, double speed) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double x = e.getX();
        double y = e.getBodyY(0.5);
        double z = e.getZ();
        for (int i = 0; i < TempestParticles.scaled(amount); i++) {
            TempestParticles.spawn(fx.sprite(), x + r.nextDouble(-0.3, 0.3), y + r.nextDouble(-0.3, 0.3),
                    z + r.nextDouble(-0.3, 0.3), r.nextDouble(-speed, speed), r.nextDouble(0, speed),
                    r.nextDouble(-speed, speed), fx.rgb(), fx.size(), 16, fx.gravity(), 0.88f);
        }
    }

    /** A flat ring on the ground that spreads out, with a few motes thrown off its edge. */
    private static void ring(double x, double y, double z, int rgb, float radius) {
        TempestParticles.shockwave(x, y, z, rgb, radius);
        int n = TempestParticles.scaled(14);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * i / n;
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            TempestParticles.spawn(TempestParticles.Sprite.MOTE, x + cos * radius * 0.5, y, z + sin * radius * 0.5,
                    cos * 0.07, 0.01, sin * 0.07, rgb, 0.10f, 12, 0f, 0.86f);
        }
    }

    /** Slow particles floating around you. */
    private static void drift(ClientPlayerEntity me) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int rgb = rgb(WingConfig.driftColor);
        for (int i = 0; i < TempestParticles.scaled(WingConfig.driftAmount); i++) {
            double a = r.nextDouble(Math.PI * 2.0);
            double d = r.nextDouble(0.7, 1.4);
            TempestParticles.spawn(TempestParticles.Sprite.MOTE, me.getX() + Math.cos(a) * d,
                    me.getY() + r.nextDouble(0.0, 1.9), me.getZ() + Math.sin(a) * d,
                    -Math.sin(a) * 0.01, r.nextDouble(0.0, 0.012), Math.cos(a) * 0.01, rgb, 0.09f, 30, 0f, 0.99f);
        }
    }
}
