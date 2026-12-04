package com.tempestwings;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

/**
 * Draws the big animated wings, the reveal aura and the rune circle on your own character after the
 * wings key was pressed. The vanilla elytra layer is skipped meanwhile (ElytraFeatureRendererMixin), and
 * is back to its normal vanilla look as soon as the wings are folded away.
 */
public class WingsFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final int FULL_BRIGHT = 0xF000F0;
    /** Wings are two-sided: the second face sits this far (in blocks) behind the first. */
    private static final float EPS = 0.003f;

    public WingsFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                       PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        if (!WingConfig.anyWings() || state.invisible) {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        // the wings are only ever yours: nobody else sees them, and they stay hidden until the wings key
        if (mc.player == null || state.id != mc.player.getId()) {
            return;
        }
        // while the menu is open the wings are forced out (live preview, see them in third person)
        boolean preview = WingVisibility.previewing(state.id);

        ItemStack chest = state.equippedChestStack;
        boolean elytra = chest != null && !chest.isEmpty()
                && (chest.isOf(Items.ELYTRA) || chest.contains(DataComponentTypes.GLIDER));
        boolean wearing = preview || (WingConfig.wingsActive && (elytra || !WingConfig.requireElytra));
        if (!wearing && !WingVisibility.lingering(state.id)) {
            return;
        }

        boolean onGround = preview || mc.player.isOnGround();
        float speed = preview ? 0f : (float) mc.player.getVelocity().length();

        // the reveal is started by the wings key / Reveal button (WingAnimator.trigger), never automatically
        WingAnimator.State anim = WingAnimator.INSTANCE.update(state.id, state.age,
                new WingAnimator.Input(wearing, state.isGliding, state.isInSneakingPose, state.isSwimming,
                        state.limbSwingAmplitude, onGround, false, speed, WingConfig.flapSpeed,
                        mc.player.getBodyYaw()));

        boolean showWings = anim.open >= 0.02f;
        boolean showRing = WingConfig.ring && anim.ring > 0.02f;
        boolean showAura = anim.aura > 0.02f;
        if (!showWings && !showRing && !showAura) {
            return;
        }

        WingStyle style = WingConfig.style;
        WingModel model = style.model;
        float scale = WingConfig.scale * anim.grow;

        if (showAura) {
            float half = model.reach() * WingConfig.scale * (0.30f + 0.95f * anim.aura);
            float angle = state.age * 0.03f;
            int a = Math.round(255f * Math.min(1f, anim.aura) * 0.85f);
            int color = (a << 24) | style.accent;
            queue.submitCustom(matrices, RenderLayers.eyes(WingStyle.AURA_TEXTURE),
                    (entry, vc) -> emitAura(vc, entry, half, angle, color));
        }

        if (showWings) {
            WingGeometry.Pose pose = anim.pose();
            int alpha = Math.round(255f * Math.min(1f, anim.open * 2f));
            boolean solid = WingConfig.wings3d;
            if (solid) {
                pose = new WingGeometry.Pose(pose.open() * WingConfig.wings3dSpread, pose.glide(), pose.phase(),
                        pose.amp() * WingConfig.wings3dIdle, pose.emerge(), pose.dihedral() * WingConfig.wings3dIdle);
                // solid parts have depth: move them clear of the back, and further over a chestplate
                matrices.push();
                matrices.translate(0f, 0f, !elytra && chest != null && !chest.isEmpty() ? 0.11f : 0.05f);
            }
            // the smaller lower pair goes first so the main pair is drawn over it
            if (WingConfig.secondPair && style.lowerScale > 0f) {
                drawPair(queue, matrices, style, model, WingGeometry.Layer.lower(style.lowerScale), pose, scale,
                        (alpha << 24) | 0xC4C4C4, anim.phase);
            }
            drawPair(queue, matrices, style, model, WingGeometry.Layer.MAIN, pose, scale,
                    (alpha << 24) | 0xFFFFFF, anim.phase);
            if (solid) {
                matrices.pop();
            }
        }

        // rune circle on the ground while standing still
        if (showRing) {
            float ring = anim.ring;
            float radius = 0.58f * model.reach() * scale * (0.55f + 0.45f * ring);
            float angle = state.age * 0.0175f;
            int ringColor = (Math.round(240f * ring) << 24) | 0xFFFFFF;
            queue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(style.ringTexture),
                    (entry, vc) -> emitRing(vc, entry, radius, angle, ringColor));
        }
    }

    /**
     * One pair of wings: the solid self-lit wing (plus its bones, for bone-and-skin wings), and a
     * slightly bigger pulsing additive halo.
     */
    private static void drawPair(OrderedRenderCommandQueue queue, MatrixStack matrices, WingStyle style,
                                 WingModel model, WingGeometry.Layer layer, WingGeometry.Pose pose,
                                 float scale, int argb, float phase) {
        if (WingConfig.wings3d) {
            drawSolid(queue, matrices, style.wingTexture, model, WingModel.Part.MAIN, layer, pose, scale, argb);
            drawSolid(queue, matrices, model.hasBones() ? style.armTexture : style.wingTexture, model,
                    WingModel.Part.BONE, layer, pose, scale, argb);
        } else {
            drawPart(queue, matrices, RenderLayers.entityTranslucentEmissive(style.wingTexture), model,
                    WingModel.Part.MAIN, layer, pose, scale, 1.0f, argb);
            if (model.hasBones()) {
                drawPart(queue, matrices, RenderLayers.entityTranslucentEmissive(style.armTexture), model,
                        WingModel.Part.BONE, layer, pose, scale, 1.0f, argb);
            }
        }

        float glow = WingConfig.glow;
        if (glow > 0.02f) {
            float pulse = 0.75f + 0.25f * (float) Math.sin(phase * 1.7f + layer.phaseOffset());
            int baseAlpha = argb >>> 24;
            // feathers overlap a lot, so their additive halo has to be much fainter than a bat wing's
            float haloK = model instanceof FeatherWing ? 0.20f : 0.50f;
            int haloAlpha = Math.round(baseAlpha * haloK * glow * pulse);
            int haloColor = (haloAlpha << 24) | (argb & 0xFFFFFF);
            drawPart(queue, matrices, RenderLayers.eyes(style.wingTexture), model, WingModel.Part.MAIN, layer, pose,
                    scale, 1.10f, haloColor);
        }
    }

    /**
     * Solid geometry: depth-writing translucent layer (sorted by the game) with real surface normals, so the
     * game's own entity lighting shades the faces.
     */
    private static void drawSolid(OrderedRenderCommandQueue queue, MatrixStack matrices, Identifier texture,
                                  WingModel model, WingModel.Part part, WingGeometry.Layer layer,
                                  WingGeometry.Pose pose, float scale, int argb) {
        float thickness = 0.035f * WingConfig.wings3dThickness * scale * layer.scaleMul();
        queue.submitCustom(matrices, RenderLayers.entityTranslucent(texture), (entry, vc) -> {
            WingGeometry.QuadSink sink = (p, uv, side) -> emitSolid(vc, entry, p, uv, side, argb);
            model.build3d(pose, layer, -1, scale, thickness, part, sink);
            model.build3d(pose, layer, 1, scale, thickness, part, sink);
        });
    }

    private static void emitSolid(VertexConsumer vc, MatrixStack.Entry entry, float[] p, float[] uv, int side,
                                  int argb) {
        float ax = p[6] - p[0], ay = p[7] - p[1], az = p[8] - p[2];
        float bx = p[9] - p[3], by = p[10] - p[4], bz = p[11] - p[5];
        float nx = (ay * bz - az * by) * side;
        float ny = (az * bx - ax * bz) * side;
        float nz = (ax * by - ay * bx) * side;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-9f) {
            return;
        }
        nx /= len;
        ny /= len;
        nz /= len;
        for (int i = 0; i < 4; i++) {
            vc.vertex(entry, p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
                    .color(argb)
                    .texture(uv[i * 2], uv[i * 2 + 1])
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(FULL_BRIGHT)
                    .normal(entry, nx, ny, nz);
        }
    }

    private static void drawPart(OrderedRenderCommandQueue queue, MatrixStack matrices,
                                 net.minecraft.client.render.RenderLayer layer, WingModel model, WingModel.Part part,
                                 WingGeometry.Layer wingLayer, WingGeometry.Pose pose, float scale, float inflate,
                                 int argb) {
        queue.submitCustom(matrices, layer, (entry, vc) -> {
            WingGeometry.QuadSink sink = (p, uv, side) -> emitQuad(vc, entry, p, uv, side, argb);
            model.build(pose, wingLayer, -1, scale, inflate, part, sink);
            model.build(pose, wingLayer, 1, scale, inflate, part, sink);
        });
    }

    /** Emits one wing quad as two faces (front and back) so it is visible from both sides. */
    private static void emitQuad(VertexConsumer vc, MatrixStack.Entry entry, float[] p, float[] uv,
                                 int side, int argb) {
        for (int pass = 0; pass < 2; pass++) {
            float dz = pass == 0 ? -side * EPS : side * EPS;
            float nz = pass == 0 ? -side : side;
            for (int k = 0; k < 4; k++) {
                int i = pass == 0 ? k : 3 - k;
                vc.vertex(entry, p[i * 3], p[i * 3 + 1], p[i * 3 + 2] + dz)
                        .color(argb)
                        .texture(uv[i * 2], uv[i * 2 + 1])
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(FULL_BRIGHT)
                        .normal(entry, 0f, 0f, nz);
            }
        }
    }

    /** A flat, slowly turning square just above the feet (y = +1.5 is ground level in model space). */
    private static void emitRing(VertexConsumer vc, MatrixStack.Entry entry, float radius, float angle, int argb) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        float[] cx = {-1f, 1f, 1f, -1f};
        float[] cz = {-1f, -1f, 1f, 1f};
        float[] us = {0f, 1f, 1f, 0f};
        float[] vs = {0f, 0f, 1f, 1f};
        for (int pass = 0; pass < 2; pass++) {
            float y = 1.48f + (pass == 0 ? -EPS : EPS);
            float ny = pass == 0 ? -1f : 1f;
            for (int k = 0; k < 4; k++) {
                int i = pass == 0 ? k : 3 - k;
                float x = cx[i] * radius;
                float z = cz[i] * radius;
                vc.vertex(entry, x * c - z * s, y, x * s + z * c)
                        .color(argb)
                        .texture(us[i], vs[i])
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(FULL_BRIGHT)
                        .normal(entry, 0f, ny, 0f);
            }
        }
    }

    /** The glow / ray sprite standing upright behind the back, slowly turning. */
    private static void emitAura(VertexConsumer vc, MatrixStack.Entry entry, float half, float angle, int argb) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        float[] cx = {-1f, 1f, 1f, -1f};
        float[] cy = {-1f, -1f, 1f, 1f};
        float[] us = {0f, 1f, 1f, 0f};
        float[] vs = {0f, 0f, 1f, 1f};
        for (int pass = 0; pass < 2; pass++) {
            float z = 0.10f + (pass == 0 ? -EPS : EPS);
            float nz = pass == 0 ? -1f : 1f;
            for (int k = 0; k < 4; k++) {
                int i = pass == 0 ? k : 3 - k;
                float x = cx[i] * half;
                float y = cy[i] * half;
                vc.vertex(entry, x * c - y * s, 0.45f + x * s + y * c, z)
                        .color(argb)
                        .texture(us[i], vs[i])
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(FULL_BRIGHT)
                        .normal(entry, 0f, 0f, nz);
            }
        }
    }
}
