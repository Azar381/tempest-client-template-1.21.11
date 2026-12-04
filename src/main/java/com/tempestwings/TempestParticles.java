package com.tempestwings;

import java.util.concurrent.ThreadLocalRandom;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * The client's own particles: a fixed pool drawn as camera-facing sprites from one atlas.
 *
 * <p>They deliberately do not go through the vanilla particle engine. Particle mods and options (Sodium Extra's
 * particle switches, the vanilla "Particles" setting) act on that engine, so they keep working on vanilla
 * particles without hiding these. Turn these off with the client's own settings.
 */
public final class TempestParticles {
    private TempestParticles() {}

    /** Cell order matches tools/gen_particles.py. */
    public enum Sprite {
        GLOW(true), SPARK(true), STREAK(true), RING(true), FLAME(true), SMOKE(false), SNOW(false), FEATHER(false),
        RUNE(true), PETAL(false), MOTE(true);

        final boolean glowing;

        Sprite(boolean glowing) {
            this.glowing = glowing;
        }
    }

    private static final Identifier ATLAS = Identifier.of(TempestWingsClient.MOD_ID, "textures/particle/atlas.png");
    private static final int MAX = 1500;
    private static final double MAX_DISTANCE_SQ = 48.0 * 48.0;

    private static final class P {
        Sprite sprite;
        boolean flat;
        double x, y, z, ox, oy, oz, vx, vy, vz;
        float size, gravity, drag, rot, spin;
        int rgb, age, life;
    }

    private static final P[] POOL = new P[MAX];
    private static int count;
    private static ClientWorld owner;

    static {
        for (int i = 0; i < MAX; i++) {
            POOL[i] = new P();
        }
    }

    public static int count() {
        return count;
    }

    /** Scales a requested number of particles by the "Particle amount" setting. */
    public static int scaled(int n) {
        return Math.max(1, Math.round(n * WingConfig.particleAmount / 100f));
    }

    public static void spawn(Sprite sprite, double x, double y, double z, double vx, double vy, double vz,
                             int rgb, float size, int life, float gravity, float drag) {
        if (count >= MAX) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        P p = POOL[count++];
        p.sprite = sprite;
        p.flat = false;
        p.x = p.ox = x;
        p.y = p.oy = y;
        p.z = p.oz = z;
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.rgb = rgb & 0xFFFFFF;
        p.size = size * (0.8f + 0.4f * r.nextFloat());
        p.life = Math.max(2, Math.round(life * (0.8f + 0.4f * r.nextFloat())));
        p.age = 0;
        p.gravity = gravity;
        p.drag = drag;
        boolean tumbles = sprite == Sprite.SNOW || sprite == Sprite.FEATHER || sprite == Sprite.PETAL
                || sprite == Sprite.SMOKE || sprite == Sprite.RUNE;
        p.rot = tumbles ? r.nextFloat() * 6.283f : 0f;
        p.spin = tumbles ? (r.nextFloat() - 0.5f) * 0.18f : 0f;
    }

    /** A ring lying flat on the ground that widens to {@code radius} blocks and fades. */
    public static void shockwave(double x, double y, double z, int rgb, float radius) {
        if (count >= MAX) {
            return;
        }
        spawn(Sprite.RING, x, y, z, 0, 0, 0, rgb, 1f, 12, 0f, 1f);
        P p = POOL[count - 1];
        p.flat = true;
        p.size = radius / 0.66f; // the ring sits at 0.66 of its cell
        p.life = 12;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != owner) {
            owner = mc.world;
            count = 0;
        }
        if (mc.world == null || mc.isPaused()) {
            return;
        }
        for (int i = count - 1; i >= 0; i--) {
            P p = POOL[i];
            if (++p.age >= p.life) {
                POOL[i] = POOL[--count];
                POOL[count] = p;
                continue;
            }
            p.ox = p.x;
            p.oy = p.y;
            p.oz = p.z;
            p.vy -= p.gravity;
            p.vx *= p.drag;
            p.vy *= p.drag;
            p.vz *= p.drag;
            p.x += p.vx;
            p.y += p.vy;
            p.z += p.vz;
        }
    }

    public static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (count == 0 || mc.world == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        Quaternionf q = camera.getRotation();
        Vector3f right = new Vector3f(1f, 0f, 0f).rotate(q);
        Vector3f up = new Vector3f(0f, 1f, 0f).rotate(q);
        float partial = mc.getRenderTickCounter().getTickProgress(false);

        MatrixStack.Entry entry = context.matrices().peek();
        VertexConsumerProvider consumers = context.consumers();
        // END_MAIN runs before vanilla's last flush, so these buffers are drawn over water and glass too
        draw(consumers.getBuffer(RenderLayers.entityTranslucentEmissive(ATLAS)), entry, false, cam, right, up, partial);
        draw(consumers.getBuffer(RenderLayers.eyes(ATLAS)), entry, true, cam, right, up, partial);
    }

    private static void draw(VertexConsumer vc, MatrixStack.Entry entry, boolean glowing, Vec3d cam,
                             Vector3f right, Vector3f up, float partial) {
        for (int i = 0; i < count; i++) {
            P p = POOL[i];
            if (p.sprite.glowing == glowing) {
                emit(vc, entry, p, cam, right, up, partial);
            }
        }
    }

    private static void emit(VertexConsumer vc, MatrixStack.Entry entry, P p, Vec3d cam, Vector3f right,
                             Vector3f up, float partial) {
        float x = (float) (p.ox + (p.x - p.ox) * partial - cam.x);
        float y = (float) (p.oy + (p.y - p.oy) * partial - cam.y);
        float z = (float) (p.oz + (p.z - p.oz) * partial - cam.z);
        if (x * x + y * y + z * z > MAX_DISTANCE_SQ) {
            return;
        }
        float t = Math.min(1f, (p.age + partial) / p.life);
        float alpha = Math.min(1f, t * 6f) * (1f - t * t);
        float half = p.size * 0.5f;
        if (p.flat) {
            half *= 0.25f + 0.75f * (1f - (1f - t) * (1f - t));
        } else if (p.sprite == Sprite.SMOKE) {
            half *= 0.6f + 0.9f * t;
            alpha *= 0.6f;
        } else if (p.sprite == Sprite.FLAME) {
            half *= 1f - 0.65f * t;
        } else {
            half *= Math.min(1f, 0.5f + t * 3f) * (1f - 0.4f * t * t);
        }
        int a = Math.round(255f * alpha);
        if (a < 4) {
            return;
        }
        int argb = (a << 24) | p.rgb;

        float ax, ay, az, bx, by, bz;
        float angle = p.rot + p.spin * (p.age + partial);
        float c = (float) Math.cos(angle) * half;
        float s = (float) Math.sin(angle) * half;
        if (p.flat) {
            ax = half; ay = 0f; az = 0f;
            bx = 0f; by = 0f; bz = half;
        } else {
            ax = right.x * c + up.x * s; ay = right.y * c + up.y * s; az = right.z * c + up.z * s;
            bx = up.x * c - right.x * s; by = up.y * c - right.y * s; bz = up.z * c - right.z * s;
        }

        int cell = p.sprite.ordinal();
        float u0 = (cell % 4) / 4f;
        float v0 = (cell / 4) / 3f;
        float u1 = u0 + 0.25f;
        float v1 = v0 + 1f / 3f;
        // both windings, so a culling layer shows the sprite from either side
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < 4; k++) {
                int j = pass == 0 ? k : 3 - k;
                float sa = j == 0 || j == 1 ? -1f : 1f;
                float sb = j == 0 || j == 3 ? 1f : -1f;
                vc.vertex(entry, x + ax * sa + bx * sb, y + ay * sa + by * sb, z + az * sa + bz * sb)
                        .color(argb)
                        .texture(sa < 0 ? u0 : u1, sb > 0 ? v0 : v1)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(0xF000F0)
                        .normal(entry, 0f, 1f, 0f);
            }
        }
    }
}
