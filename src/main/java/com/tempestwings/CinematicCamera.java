package com.tempestwings;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;

/**
 * Cinematic camera. It only overrides the render camera (see CameraMixin); the player's own yaw/pitch and the mouse
 * input are never touched. Every way out (stop key, pause menu, death, world unload, end of the sequence) fades the
 * camera back to the normal one and then restores the perspective the player had before.
 */
public final class CinematicCamera {
    private CinematicCamera() {}

    public enum Mode { OFF, ORBIT, SEQUENCE }

    private static final float INTERRUPT_FADE = 0.4f;

    private static Mode mode = Mode.OFF;
    private static boolean ending;
    private static float fadeOutRate;
    private static float blend;
    private static float time;
    private static float angle;
    private static float dist;
    private static float height;
    private static float baseYaw;
    private static boolean lowAngle;
    private static long lastNs;
    private static Perspective savedPerspective;
    private static CameraPath path = CameraPath.DEFAULT;
    private static final float[] EV = new float[3];

    /** Result of {@link #apply}; read by the mixin right after it returns true. */
    public static double outX;
    public static double outY;
    public static double outZ;
    public static float outYaw;
    public static float outPitch;

    public static boolean active() {
        return mode != Mode.OFF;
    }

    public static Mode mode() {
        return mode;
    }

    /** Starts a shot, or fades out the one that is running when the same shot is requested again. */
    public static void toggle(MinecraftClient mc, Mode wanted) {
        if (mode == wanted && !ending) {
            interrupt();
        } else {
            start(mc, wanted);
        }
    }

    public static void start(MinecraftClient mc, Mode wanted) {
        if (mc.player == null || mc.options == null || wanted == Mode.OFF) {
            return;
        }
        if (mode == Mode.OFF) {
            savedPerspective = mc.options.getPerspective();
            // the player model is only drawn from a third-person camera
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            blend = 0f;
        }
        mode = wanted;
        ending = false;
        time = 0f;
        angle = 0f;
        dist = WingConfig.camDistance;
        height = WingConfig.camHeight;
        lowAngle = false;
        baseYaw = mc.player.getYaw();
        path = CameraPath.parse(WingConfig.camSequence);
        lastNs = System.nanoTime();
    }

    /** Fades back to the normal camera (about 0.4 s), then restores the perspective. Safe to call any time. */
    public static void interrupt() {
        if (mode != Mode.OFF && !ending) {
            ending = true;
            fadeOutRate = 1f / INTERRUPT_FADE;
        }
    }

    public static void toggleLowAngle(MinecraftClient mc) {
        if (mode == Mode.OFF) {
            start(mc, Mode.ORBIT);
        }
        if (mode == Mode.ORBIT) {
            lowAngle = !lowAngle;
        }
    }

    /** Client tick: drops the camera immediately when there is no player/world, the player died or the pause menu opens. */
    public static void tick(MinecraftClient mc) {
        if (mode == Mode.OFF) {
            return;
        }
        if (mc.player == null || mc.world == null || !mc.player.isAlive()) {
            finish(mc);
        } else if (mc.currentScreen instanceof GameMenuScreen) {
            interrupt();
        }
    }

    private static void finish(MinecraftClient mc) {
        mode = Mode.OFF;
        ending = false;
        blend = 0f;
        lowAngle = false;
        if (savedPerspective != null && mc.options != null) {
            mc.options.setPerspective(savedPerspective);
        }
        savedPerspective = null;
    }

    private static float lerpAngle(float from, float to, float f) {
        float d = to - from;
        while (d > 180f) {
            d -= 360f;
        }
        while (d < -180f) {
            d += 360f;
        }
        return from + d * f;
    }

    /**
     * Computes the camera for this frame from the normal camera (cx..cpitch). Returns false when nothing should be
     * overridden. Allocation-free.
     */
    public static boolean apply(float tickProgress, double cx, double cy, double cz, float cyaw, float cpitch) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Entity p = mc.player;
        if (mode == Mode.OFF || p == null) {
            return false;
        }
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNs) / 1.0e9f);
        lastNs = now;

        if (ending) {
            blend -= dt * fadeOutRate;
            if (blend <= 0f) {
                finish(mc);
                return false;
            }
        } else {
            blend = Math.min(1f, blend + dt / Math.max(0.2f, WingConfig.camBlendSec));
        }

        float a;
        float d;
        float h;
        if (mode == Mode.ORBIT) {
            angle += WingConfig.camSpeed * dt;
            float k = 1f - (float) Math.exp(-3f * dt);
            dist += (WingConfig.camDistance - dist) * k;
            height += ((lowAngle ? -3.2f : WingConfig.camHeight) - height) * k;
            a = angle;
            d = dist;
            h = height;
        } else {
            time += dt;
            path.eval(time, WingConfig.camEase, EV);
            a = EV[0];
            d = EV[1];
            h = EV[2];
            if (!ending && time >= path.duration()) {
                ending = true;
                fadeOutRate = 1f / Math.max(0.5f, WingConfig.camBlendSec);
            }
        }

        // focus point: the middle of the player's body, interpolated like the renderer does
        double fx = p.lastRenderX + (p.getX() - p.lastRenderX) * tickProgress;
        double fy = p.lastRenderY + (p.getY() - p.lastRenderY) * tickProgress + 1.0;
        double fz = p.lastRenderZ + (p.getZ() - p.lastRenderZ) * tickProgress;
        double rad = Math.toRadians(baseYaw + a);
        double camX = fx + Math.sin(rad) * d;
        double camZ = fz - Math.cos(rad) * d;
        double camY = fy + h;
        float yaw = (float) Math.toDegrees(Math.atan2(camX - fx, fz - camZ));
        float pitch = (float) -Math.toDegrees(Math.atan2(fy - camY, d));

        float e = CameraPath.ease(blend, WingConfig.camEase);
        outX = cx + (camX - cx) * e;
        outY = cy + (camY - cy) * e;
        outZ = cz + (camZ - cz) * e;
        outYaw = lerpAngle(cyaw, yaw, e);
        outPitch = cpitch + (pitch - cpitch) * e;
        return true;
    }
}
