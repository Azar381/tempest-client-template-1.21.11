package com.tempestwings;

/**
 * Pure-math helpers for the 3D Wings geometry (no Minecraft imports). In every quad handed on here,
 * {@code side} = +1 means cross(C - A, D - B) points out of the surface, -1 means the opposite.
 */
final class Solid {
    private Solid() {}

    private static final int SIDES = 6;

    /** Passes a face on, saying which way its outside is: {@code wantZ} > 0 means it faces behind the player. */
    static void face(float[] p, float[] uv, float wantZ, WingGeometry.QuadSink sink) {
        float cz = (p[6] - p[0]) * (p[10] - p[4]) - (p[7] - p[1]) * (p[9] - p[3]);
        sink.quad(p, uv, (cz >= 0f) == (wantZ > 0f) ? 1 : -1);
    }

    /** Turns one flat quad into two faces {@code thickness} apart. */
    static void slab(float[] p, float[] uv, float thickness, WingGeometry.QuadSink sink) {
        float[] q = p.clone();
        for (int k = 0; k < 4; k++) {
            q[k * 3 + 2] = p[k * 3 + 2] - thickness * 0.5f;
        }
        face(q, uv, -1f, sink);
        for (int k = 0; k < 4; k++) {
            q[k * 3 + 2] = p[k * 3 + 2] + thickness * 0.5f;
        }
        face(q, uv, 1f, sink);
    }

    /** A tapered six-sided bar from a (radius ar) to b (radius br); texture u0..u1 runs along it. */
    static void tube(float ax, float ay, float az, float ar, float bx, float by, float bz, float br,
                     float u0, float u1, float v0, float v1, WingGeometry.QuadSink sink) {
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-5f) {
            return;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        // two unit vectors across the bar
        float px = -dy;
        float py = dx;
        float pl = (float) Math.sqrt(px * px + py * py);
        if (pl < 1e-4f) {
            px = 1f;
            py = 0f;
            pl = 1f;
        }
        px /= pl;
        py /= pl;
        float qx = -dz * py;
        float qy = dz * px;
        float qz = dx * py - dy * px;
        float[] p = new float[12];
        float[] uv = new float[8];
        for (int i = 0; i < SIDES; i++) {
            double a0 = Math.PI * 2 * i / SIDES;
            double a1 = Math.PI * 2 * (i + 1) / SIDES;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            float x0 = px * c0 + qx * s0;
            float y0 = py * c0 + qy * s0;
            float z0 = qz * s0;
            float x1 = px * c1 + qx * s1;
            float y1 = py * c1 + qy * s1;
            float z1 = qz * s1;
            p[0] = ax + x0 * ar; p[1] = ay + y0 * ar; p[2] = az + z0 * ar;
            p[3] = ax + x1 * ar; p[4] = ay + y1 * ar; p[5] = az + z1 * ar;
            p[6] = bx + x1 * br; p[7] = by + y1 * br; p[8] = bz + z1 * br;
            p[9] = bx + x0 * br; p[10] = by + y0 * br; p[11] = bz + z0 * br;
            float w0 = v0 + (v1 - v0) * i / SIDES;
            float w1 = v0 + (v1 - v0) * (i + 1) / SIDES;
            uv[0] = u0; uv[1] = w0;
            uv[2] = u0; uv[3] = w1;
            uv[4] = u1; uv[5] = w1;
            uv[6] = u1; uv[7] = w0;
            sink.quad(p, uv, 1);
        }
    }

    /** A rounded joint. */
    static void knuckle(float x, float y, float z, float r, float u0, float u1, float v0, float v1,
                        WingGeometry.QuadSink sink) {
        tube(x, y - r, z, 0f, x, y, z, r, u0, u1, v0, v1, sink);
        tube(x, y, z, r, x, y + r, z, 0f, u0, u1, v0, v1, sink);
    }
}
