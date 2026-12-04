package com.tempestwings;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Camera motion blur on the 3D scene. Runs after the world is drawn and before the hand, HUD and menus, so
 * those stay sharp. Each pixel is averaged along the path it travelled since the previous frame, worked out
 * from the camera's rotation (plus a small radial part for fast forward movement).
 *
 * <p>shortcut: no per-object blur and no depth parallax when strafing; add a velocity buffer if that is wanted.
 */
public final class MotionBlur {
    private MotionBlur() {}

    public static final String[] QUALITY = {"Low", "Medium", "High"};
    private static final int[] SAMPLES = {6, 10, 16};
    private static final float[] MAX_LENGTH = {0.025f, 0.04f, 0.055f};
    private static final int UNIFORM_BYTES = 64 + 16 + 16;
    private static final Logger LOG = LoggerFactory.getLogger("tempest/motionblur");

    /** Vertical field of view of the world, recorded by GameRendererMixin. */
    public static float worldFov = 70f;
    /** Game tests only: pretend the camera turned this many degrees since the last frame. */
    public static float testTurn;
    private static int passes;

    private static RenderPipeline pipeline;
    private static GpuBuffer uniforms;
    private static GpuTexture copy;
    private static GpuTextureView copyView;
    private static int width;
    private static int height;
    private static boolean broken;

    private static final Quaternionf previous = new Quaternionf();
    private static Vec3d previousPos;
    private static long previousNanos;

    private static final Quaternionf current = new Quaternionf();
    private static final Quaternionf delta = new Quaternionf();
    private static final Matrix4f deltaMatrix = new Matrix4f();

    /** How many frames have been blurred; for tests. */
    public static int passes() {
        return passes;
    }

    public static void performancePreset() {
        WingConfig.blurQuality = 0;
        WingConfig.blurStrength = 0.3f;
        WingConfig.save();
    }

    public static void render() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (broken || !WingConfig.motionBlur || WingConfig.blurStrength <= 0f || mc.world == null) {
            previousPos = null;
            return;
        }
        Camera camera = mc.gameRenderer.getCamera();
        long now = System.nanoTime();
        float seconds = (now - previousNanos) / 1.0e9f;
        previousNanos = now;
        current.set(camera.getRotation());
        Vec3d pos = camera.getCameraPos();
        boolean haveHistory = previousPos != null && seconds > 0f && seconds < 0.1f;
        Vec3d moved = haveHistory ? pos.subtract(previousPos) : Vec3d.ZERO;
        // delta = previous⁻¹ · current
        delta.set(previous).conjugate().mul(current);
        previous.set(current);
        previousPos = pos;

        float strength = WingConfig.blurStrength;
        // exposure of 4..21 ms, so the look does not depend on the frame rate
        float scale = Math.min(4f, (0.25f + strength) / 60f / Math.max(seconds, 1e-4f));
        float radial = 0f;
        if (testTurn != 0f) {
            delta.rotationY((float) Math.toRadians(testTurn));
            scale = 1f;
        } else {
            if (!haveHistory || moved.lengthSquared() > 25.0) {
                return; // first frame, a hitch or a teleport: nothing to blur from
            }
            float angle = 2f * (float) Math.acos(Math.min(1f, Math.abs(delta.w)));
            if (angle > 1.0f) {
                return; // a camera cut, not a turn
            }
            Vector3f forward = new Vector3f(0f, 0f, -1f).rotate(current);
            double speed = (moved.x * forward.x + moved.y * forward.y + moved.z * forward.z) / seconds;
            // sprinting is about 5.6 m/s; only clearly faster movement blurs
            radial = (float) Math.max(0.0, Math.min(1.0, (speed - 8.0) / 30.0)) * 0.05f * strength;
            if (angle * scale < 0.002f && radial < 0.001f) {
                return; // camera (nearly) still: skip the pass entirely
            }
        }

        try {
            draw(mc, scale, radial);
        } catch (RuntimeException e) {
            broken = true;
            LOG.warn("Motion blur switched off for this session", e);
        }
    }

    private static void draw(MinecraftClient mc, float scale, float radial) {
        Framebuffer main = mc.getFramebuffer();
        int w = main.textureWidth;
        int h = main.textureHeight;
        if (w <= 0 || h <= 0) {
            return;
        }
        GpuDevice device = RenderSystem.getDevice();
        if (pipeline == null) {
            pipeline = RenderPipeline.builder()
                    .withLocation(Identifier.of(TempestWingsClient.MOD_ID, "pipeline/motion_blur"))
                    .withVertexShader("core/screenquad")
                    .withFragmentShader(Identifier.of(TempestWingsClient.MOD_ID, "core/motion_blur"))
                    .withSampler("InSampler")
                    .withUniform("MotionBlur", UniformType.UNIFORM_BUFFER)
                    .withoutBlend()
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .build();
            uniforms = device.createBuffer(() -> "Tempest motion blur uniforms",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM_BYTES);
        }
        if (copy == null || w != width || h != height) {
            if (copy != null) {
                copyView.close();
                copy.close();
            }
            width = w;
            height = h;
            copy = device.createTexture(() -> "Tempest motion blur copy",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, h, 1, 1);
            copyView = device.createTextureView(copy);
        }

        int quality = Math.max(0, Math.min(2, WingConfig.blurQuality));
        float tanY = (float) Math.tan(Math.toRadians(worldFov) * 0.5);
        boolean thirdPerson = !mc.options.getPerspective().isFirstPerson();
        CommandEncoder encoder = device.createCommandEncoder();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_BYTES)
                    .putMat4f(deltaMatrix.rotation(delta))
                    .putVec4(tanY * w / h, tanY, scale, MAX_LENGTH[quality])
                    .putVec4(radial, thirdPerson ? 1f : 0f, SAMPLES[quality], 0f)
                    .get();
            encoder.writeToBuffer(uniforms.slice(), data);
        }
        encoder.copyTextureToTexture(main.getColorAttachment(), copy, 0, 0, 0, 0, 0, w, h);
        try (RenderPass pass = encoder.createRenderPass(() -> "Tempest motion blur",
                main.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("MotionBlur", uniforms);
            pass.bindTexture("InSampler", copyView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
        passes++;
    }
}
