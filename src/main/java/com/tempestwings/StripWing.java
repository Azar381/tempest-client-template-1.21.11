package com.tempestwings;

/** The original flat strip-style wing (used for the insect-like Fairy wings). */
public final class StripWing implements WingModel {
    private final WingGeometry.Shape shape;

    public StripWing(WingGeometry.Shape shape) {
        this.shape = shape;
    }

    @Override
    public float reach() {
        return shape.span() * 0.9f;
    }

    @Override
    public void build(WingGeometry.Pose pose, WingGeometry.Layer layer, int side, float scale, float inflate,
                      Part part, WingGeometry.QuadSink sink) {
        if (part != Part.MAIN) {
            return;
        }
        float dih = pose.dihedral();
        if (dih < 1e-4f) {
            WingGeometry.build(pose, shape, layer, side, scale, inflate, sink);
            return;
        }
        float ph = pose.phase() + layer.phaseOffset();
        WingGeometry.build(pose, shape, layer, side, scale, inflate, (p, uv, sd) -> {
            for (int i = 0; i < 4; i++) {
                p[i * 3 + 2] += WingFrame.lift(ph, dih, Math.abs(p[i * 3]) - WingGeometry.ROOT_X);
            }
            sink.quad(p, uv, sd);
        });
    }

    /** Two-faced membrane plus a round vein along the leading edge. */
    @Override
    public void build3d(WingGeometry.Pose pose, WingGeometry.Layer layer, int side, float scale, float thickness,
                        Part part, WingGeometry.QuadSink sink) {
        if (part == Part.MAIN) {
            WingModel.super.build3d(pose, layer, side, scale, thickness, part, sink);
            return;
        }
        float[] a = new float[3];
        float[] b = new float[3];
        int segments = 8;
        point(pose, layer, side, scale, 0f, 0f, a);
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            point(pose, layer, side, scale, u1, 0f, b);
            float r = 0.030f * scale * layer.scaleMul();
            Solid.tube(a[0], a[1], a[2], r * (1f - 0.8f * u0), b[0], b[1], b[2], r * (1f - 0.8f * u1),
                    u0, u1, 0.02f, 0.08f, sink);
            float[] t = a;
            a = b;
            b = t;
        }
    }

    @Override
    public void point(WingGeometry.Pose pose, WingGeometry.Layer layer, int side, float scale, float u, float r,
                      float[] out) {
        WingGeometry.point(pose, shape, layer, side, scale, u, r, out);
        out[2] += WingFrame.lift(pose.phase() + layer.phaseOffset(), pose.dihedral(),
                Math.abs(out[0]) - WingGeometry.ROOT_X);
    }
}
