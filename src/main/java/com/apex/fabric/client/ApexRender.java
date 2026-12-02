package com.apex.fabric.client;

import com.apex.core.VisualConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Random;

/**
 * World-space rendering of the eye glow, light trails and the Aura.
 * Everything is drawn with the vanilla "lightning" render layer (additive glow, no custom shaders),
 * so shader packs such as Mellow treat it like any other emissive vanilla effect.
 */
public final class ApexRender {
    private ApexRender() {}

    private static final float DEG = 0.017453292F;
    private static final float TWO_PI = 6.2831855F;

    // ------------------------------------------------------------------ entry point

    public static void render(AbstractClientPlayerEntity pl, float td, MatrixStack ms, VertexConsumerProvider vcp) {
        ClientState.Visual v = ClientState.VISUALS.get(pl.getUuid());
        if (v == null || pl.isInvisible() || !(v.eyes || v.trails || v.aura)) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        double px = MathHelper.lerp((double) td, pl.prevX, pl.getX());
        double py = MathHelper.lerp((double) td, pl.prevY, pl.getY());
        double pz = MathHelper.lerp((double) td, pl.prevZ, pl.getZ());
        Vec3d cam = mc.gameRenderer.getCamera().getPos();
        float cx = (float) (cam.x - px), cy = (float) (cam.y - py), cz = (float) (cam.z - pz);

        VertexConsumer b = vcp.getBuffer(RenderLayer.getLightning());
        Matrix4f m = ms.peek().getModel();
        float time = pl.age + td;

        if (v.eyes) drawEyes(b, m, pl, td, v.cfg);
        if (v.trails) drawTrails(b, m, pl, td, v.cfg, px, py, pz, cx, cy, cz);
        if (v.aura) {
            Vec3d vel = pl.getVelocity();
            float speed = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            drawAura(b, m, v.cfg, time, cx, cy, cz, speed);
        }
    }

    // ------------------------------------------------------------------ geometry helpers

    private static float lerpAngle(float a, float b, float t) {
        float d = MathHelper.wrapDegrees(b - a);
        return a + d * t;
    }

    /** Head orientation: {fx,fy,fz, rx,ry,rz, ux,uy,uz} (forward, right, up). */
    private static float[] basis(AbstractClientPlayerEntity pl, float td) {
        float yaw = lerpAngle(pl.prevHeadYaw, pl.headYaw, td) * DEG;
        float pitch = MathHelper.lerp(td, pl.prevPitch, pl.pitch) * DEG;
        float cp = MathHelper.cos(pitch), sp = MathHelper.sin(pitch);
        float fx = -MathHelper.sin(yaw) * cp, fy = -sp, fz = MathHelper.cos(yaw) * cp;
        float rx = -MathHelper.cos(yaw), ry = 0.0F, rz = -MathHelper.sin(yaw);
        float ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
        return new float[] {fx, fy, fz, rx, ry, rz, ux, uy, uz};
    }

    private static float eyeHeight(AbstractClientPlayerEntity pl) {
        return pl.getEyeHeight(pl.getPose());
    }

    /**
     * Left eye, right eye and chest positions. If {@code world} they are absolute, otherwise relative
     * to the (interpolated) entity origin.
     */
    public static double[] bodyPoints(AbstractClientPlayerEntity pl, float td, VisualConfig c, boolean world) {
        float[] bs = basis(pl, td);
        float eh = eyeHeight(pl) - 0.06F;
        float spread = 0.117F + (c.eyeX / 10.0F) * 0.0586F;
        float dy = (c.eyeY / 10.0F) * 0.0586F;
        double ox = 0.0, oy = 0.0, oz = 0.0;
        if (world) {
            ox = MathHelper.lerp((double) td, pl.prevX, pl.getX());
            oy = MathHelper.lerp((double) td, pl.prevY, pl.getY());
            oz = MathHelper.lerp((double) td, pl.prevZ, pl.getZ());
        }
        double[] out = new double[9];
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -spread : spread;
            out[s * 3]     = ox + bs[0] * 0.238F + bs[3] * side + bs[6] * dy;
            out[s * 3 + 1] = oy + eh + bs[1] * 0.238F + bs[4] * side + bs[7] * dy;
            out[s * 3 + 2] = oz + bs[2] * 0.238F + bs[5] * side + bs[8] * dy;
        }
        out[6] = ox;
        out[7] = oy + eh - 0.45F;
        out[8] = oz;
        return out;
    }

    private static void vtx(VertexConsumer b, Matrix4f m, float x, float y, float z, float r, float g, float bl, float a) {
        b.vertex(m, x, y, z).color(r, g, bl, a).next();
    }

    /** Emits a quad twice (both windings) so it is visible from any side regardless of culling. */
    private static void quad(VertexConsumer b, Matrix4f m,
                             float x0, float y0, float z0, float r0, float g0, float b0, float a0,
                             float x1, float y1, float z1, float r1, float g1, float b1, float a1,
                             float x2, float y2, float z2, float r2, float g2, float b2, float a2,
                             float x3, float y3, float z3, float r3, float g3, float b3, float a3) {
        vtx(b, m, x0, y0, z0, r0, g0, b0, a0);
        vtx(b, m, x1, y1, z1, r1, g1, b1, a1);
        vtx(b, m, x2, y2, z2, r2, g2, b2, a2);
        vtx(b, m, x3, y3, z3, r3, g3, b3, a3);
        vtx(b, m, x3, y3, z3, r3, g3, b3, a3);
        vtx(b, m, x2, y2, z2, r2, g2, b2, a2);
        vtx(b, m, x1, y1, z1, r1, g1, b1, a1);
        vtx(b, m, x0, y0, z0, r0, g0, b0, a0);
    }

    /**
     * A camera-facing ribbon through n points (arrays are relative to the entity origin).
     * Width and colour/alpha are interpolated from the first to the last point.
     */
    private static void ribbon(VertexConsumer b, Matrix4f m, float[] xs, float[] ys, float[] zs, int n,
                               float cx, float cy, float cz, float w0, float w1,
                               float[] c0, float[] c1, float a0, float a1) {
        for (int i = 0; i < n - 1; i++) {
            float t0 = i / (float) (n - 1), t1 = (i + 1) / (float) (n - 1);
            float dx = xs[i + 1] - xs[i], dy = ys[i + 1] - ys[i], dz = zs[i + 1] - zs[i];
            float vx = (xs[i] + xs[i + 1]) * 0.5F - cx, vy = (ys[i] + ys[i + 1]) * 0.5F - cy, vz = (zs[i] + zs[i + 1]) * 0.5F - cz;
            float sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
            float len = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (len < 1.0E-6F) continue;
            sx /= len; sy /= len; sz /= len;
            float wa = MathHelper.lerp(t0, w0, w1), wb = MathHelper.lerp(t1, w0, w1);
            float ra = MathHelper.lerp(t0, c0[0], c1[0]), ga = MathHelper.lerp(t0, c0[1], c1[1]), ba = MathHelper.lerp(t0, c0[2], c1[2]);
            float rb = MathHelper.lerp(t1, c0[0], c1[0]), gb = MathHelper.lerp(t1, c0[1], c1[1]), bb = MathHelper.lerp(t1, c0[2], c1[2]);
            float aa = MathHelper.lerp(t0, a0, a1), ab = MathHelper.lerp(t1, a0, a1);
            quad(b, m,
                xs[i] - sx * wa, ys[i] - sy * wa, zs[i] - sz * wa, ra, ga, ba, aa,
                xs[i] + sx * wa, ys[i] + sy * wa, zs[i] + sz * wa, ra, ga, ba, aa,
                xs[i + 1] + sx * wb, ys[i + 1] + sy * wb, zs[i + 1] + sz * wb, rb, gb, bb, ab,
                xs[i + 1] - sx * wb, ys[i + 1] - sy * wb, zs[i + 1] - sz * wb, rb, gb, bb, ab);
        }
    }

    private static float[] rgb(int r, int g, int b) {
        return new float[] {r / 255.0F, g / 255.0F, b / 255.0F};
    }

    // ------------------------------------------------------------------ eyes

    private static void drawEyes(VertexConsumer b, Matrix4f m, AbstractClientPlayerEntity pl, float td, VisualConfig c) {
        float[] bs = basis(pl, td);
        double[] pts = bodyPoints(pl, td, c, false);
        float k = c.eyeSize / 100.0F;
        float hw = 0.0586F * k, hh = 0.0293F * k;
        float r = c.eyeR / 255.0F, g = c.eyeG / 255.0F, bl = c.eyeB / 255.0F;
        for (int s = 0; s < 2; s++) {
            float x = (float) pts[s * 3], y = (float) pts[s * 3 + 1], z = (float) pts[s * 3 + 2];
            // soft halo, then bright core
            eyeQuad(b, m, bs, x, y, z, hw * 2.2F, hh * 3.0F, r, g, bl, 0.22F);
            eyeQuad(b, m, bs, x, y, z, hw * 1.35F, hh * 1.7F, r, g, bl, 0.55F);
            eyeQuad(b, m, bs, x, y, z, hw, hh, Math.min(1.0F, r + 0.35F), Math.min(1.0F, g + 0.35F), Math.min(1.0F, bl + 0.35F), 0.98F);
        }
    }

    private static void eyeQuad(VertexConsumer b, Matrix4f m, float[] bs, float x, float y, float z,
                                float hw, float hh, float r, float g, float bl, float a) {
        float rx = bs[3] * hw, ry = bs[4] * hw, rz = bs[5] * hw;
        float ux = bs[6] * hh, uy = bs[7] * hh, uz = bs[8] * hh;
        quad(b, m,
            x - rx - ux, y - ry - uy, z - rz - uz, r, g, bl, a,
            x + rx - ux, y + ry - uy, z + rz - uz, r, g, bl, a,
            x + rx + ux, y + ry + uy, z + rz + uz, r, g, bl, a,
            x - rx + ux, y - ry + uy, z - rz + uz, r, g, bl, a);
    }

    // ------------------------------------------------------------------ light trails

    private static void drawTrails(VertexConsumer b, Matrix4f m, AbstractClientPlayerEntity pl, float td, VisualConfig c,
                                   double ex, double ey, double ez, float cx, float cy, float cz) {
        ArrayDeque<double[]> hist = TrailHistory.get(pl.getUuid());
        if (hist == null || hist.size() < 2) return;
        double[] now = bodyPoints(pl, td, c, true);

        float[] col = rgb(c.eyeR, c.eyeG, c.eyeB);
        float[] white = new float[] {Math.min(1.0F, col[0] + 0.5F), Math.min(1.0F, col[1] + 0.5F), Math.min(1.0F, col[2] + 0.5F)};

        int n = hist.size() + 1;
        for (int line = 0; line < 3; line++) {
            float[] xs = new float[n], ys = new float[n], zs = new float[n];
            xs[0] = (float) (now[line * 3] - ex);
            ys[0] = (float) (now[line * 3 + 1] - ey);
            zs[0] = (float) (now[line * 3 + 2] - ez);
            int i = 1;
            Iterator<double[]> it = hist.iterator();
            while (it.hasNext() && i < n) {
                double[] s = it.next();
                xs[i] = (float) (s[line * 3] - ex);
                ys[i] = (float) (s[line * 3 + 1] - ey);
                zs[i] = (float) (s[line * 3 + 2] - ez);
                i++;
            }
            if (line < 2) {
                ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.12F, 0.0F, col, col, 0.25F, 0.0F);   // glow
                ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.035F, 0.0F, white, col, 0.95F, 0.0F); // core
            } else {
                ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.22F, 0.0F, col, col, 0.18F, 0.0F);
            }
        }
    }

    // ------------------------------------------------------------------ aura

    private static void drawAura(VertexConsumer b, Matrix4f m, VisualConfig c, float time,
                                 float cx, float cy, float cz, float speed) {
        float size = c.auraSize / 100.0F;
        float inten = c.auraIntensity / 100.0F;
        float pulse = 1.0F + Math.min(0.5F, speed * 1.5F);
        float[] ca = rgb(c.aR, c.aG, c.aB);
        float[] cb = rgb(c.bR, c.bG, c.bB);

        switch (c.auraStyle) {
            case 1: auraLightning(b, m, ca, cb, size, inten, time, cx, cy, cz); break;
            case 2: auraSpiral(b, m, ca, cb, size, inten, pulse, time, cx, cy, cz); break;
            case 3: auraWisp(b, m, ca, cb, size, inten, pulse, time, cx, cy, cz); break;
            case 4: auraCrown(b, m, ca, cb, size, inten, time, cx, cy, cz); break;
            default: auraFlame(b, m, ca, cb, size, inten, pulse, time, cx, cy, cz); break;
        }
    }

    private static void auraFlame(VertexConsumer b, Matrix4f m, float[] ca, float[] cb, float size, float inten,
                                  float pulse, float time, float cx, float cy, float cz) {
        int count = 10;
        int n = 6;
        for (int i = 0; i < count; i++) {
            float ang = i * TWO_PI / count + time * 0.015F;
            float radius = 0.45F * size;
            float bx = MathHelper.cos(ang) * radius, bz = MathHelper.sin(ang) * radius;
            float h = size * pulse * (1.1F + 0.7F * (0.5F + 0.5F * MathHelper.sin(time * 0.31F + i * 1.7F)));
            for (int layer = 0; layer < 2; layer++) {
                float hl = layer == 0 ? h : h * 0.6F;
                float[] xs = new float[n], ys = new float[n], zs = new float[n];
                for (int k = 0; k < n; k++) {
                    float t = k / (float) (n - 1);
                    float sway = MathHelper.sin(time * 0.23F + i * 2.1F + t * 4.0F) * 0.10F * t * size;
                    float sway2 = MathHelper.cos(time * 0.19F + i * 1.3F + t * 4.0F) * 0.10F * t * size;
                    xs[k] = bx * (1.0F - 0.4F * t) + sway;
                    zs[k] = bz * (1.0F - 0.4F * t) + sway2;
                    ys[k] = 0.02F + t * hl;
                }
                if (layer == 0) {
                    ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.20F * size, 0.0F, ca, cb, 0.55F * inten, 0.0F);
                } else {
                    ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.09F * size, 0.0F, cb, cb, 0.65F * inten, 0.0F);
                }
            }
        }
        groundRing(b, m, ca, 0.75F * size, 0.12F * size, 0.35F * inten, cx, cy, cz);
    }

    private static void auraLightning(VertexConsumer b, Matrix4f m, float[] ca, float[] cb, float size, float inten,
                                      float time, float cx, float cy, float cz) {
        int bolts = 7, n = 8;
        long frame = (long) (time / 2.0F);
        for (int i = 0; i < bolts; i++) {
            Random rnd = new Random(i * 7919L + frame * 104729L);
            if (rnd.nextFloat() < 0.25F) continue;      // flicker
            float ang = i * TWO_PI / bolts + rnd.nextFloat() * 0.5F;
            float[] xs = new float[n], ys = new float[n], zs = new float[n];
            for (int k = 0; k < n; k++) {
                float t = k / (float) (n - 1);
                float rad = (0.45F + 0.35F * t) * size;
                xs[k] = MathHelper.cos(ang) * rad + (rnd.nextFloat() - 0.5F) * 0.35F * size;
                zs[k] = MathHelper.sin(ang) * rad + (rnd.nextFloat() - 0.5F) * 0.35F * size;
                ys[k] = 0.05F + t * 2.3F * size;
            }
            ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.09F * size, 0.05F * size, ca, ca, 0.35F * inten, 0.05F * inten);
            ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.03F * size, 0.015F * size, cb, cb, 0.95F * inten, 0.3F * inten);
        }
        groundRing(b, m, ca, 0.7F * size, 0.08F * size, 0.3F * inten, cx, cy, cz);
    }

    private static void auraSpiral(VertexConsumer b, Matrix4f m, float[] ca, float[] cb, float size, float inten,
                                   float pulse, float time, float cx, float cy, float cz) {
        int n = 30;
        for (int strand = 0; strand < 2; strand++) {
            float phase = strand * (float) Math.PI;
            float[] xs = new float[n], ys = new float[n], zs = new float[n];
            for (int k = 0; k < n; k++) {
                float t = k / (float) (n - 1);
                float ang = phase + t * 3.2F * TWO_PI + time * 0.12F;
                float rad = (0.55F - 0.1F * t) * size * (0.9F + 0.1F * pulse);
                xs[k] = MathHelper.cos(ang) * rad;
                zs[k] = MathHelper.sin(ang) * rad;
                ys[k] = t * 2.3F * size;
            }
            ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.12F * size, 0.03F * size, ca, cb, 0.35F * inten, 0.0F);
            ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.04F * size, 0.015F * size, cb, cb, 0.9F * inten, 0.0F);
        }
        groundRing(b, m, ca, 0.8F * size, 0.1F * size, 0.3F * inten, cx, cy, cz);
    }

    private static void auraWisp(VertexConsumer b, Matrix4f m, float[] ca, float[] cb, float size, float inten,
                                 float pulse, float time, float cx, float cy, float cz) {
        int strands = 6, n = 10;
        for (int i = 0; i < strands; i++) {
            float a0 = i * TWO_PI / strands;
            float[] xs = new float[n], ys = new float[n], zs = new float[n];
            for (int k = 0; k < n; k++) {
                float t = k / (float) (n - 1);
                float ang = a0 + t * 1.5F + time * 0.02F;
                float rad = (0.28F + 0.3F * t) * size;
                xs[k] = MathHelper.cos(ang) * rad + MathHelper.sin(time * 0.1F + i + t * 3.0F) * 0.08F;
                zs[k] = MathHelper.sin(ang) * rad + MathHelper.cos(time * 0.1F + i + t * 3.0F) * 0.08F;
                ys[k] = 0.05F + t * 2.1F * size * pulse;
            }
            ribbon(b, m, xs, ys, zs, n, cx, cy, cz, 0.16F * size, 0.02F * size, ca, cb, 0.35F * inten, 0.0F);
        }
        groundRing(b, m, ca, 0.7F * size, 0.1F * size, 0.25F * inten, cx, cy, cz);
    }

    private static void auraCrown(VertexConsumer b, Matrix4f m, float[] ca, float[] cb, float size, float inten,
                                  float time, float cx, float cy, float cz) {
        float y = 2.28F;
        int spikes = 12, ringN = 25;
        float r = 0.30F;
        float[] rx = new float[ringN], ry = new float[ringN], rz = new float[ringN];
        for (int k = 0; k < ringN; k++) {
            float ang = k * TWO_PI / (ringN - 1) + time * 0.03F;
            rx[k] = MathHelper.cos(ang) * r; rz[k] = MathHelper.sin(ang) * r; ry[k] = y;
        }
        ribbon(b, m, rx, ry, rz, ringN, cx, cy, cz, 0.035F, 0.035F, cb, cb, 0.9F * inten, 0.9F * inten);
        for (int i = 0; i < spikes; i++) {
            float ang = i * TWO_PI / spikes + time * 0.03F;
            float bx = MathHelper.cos(ang) * r, bz = MathHelper.sin(ang) * r;
            float hgt = 0.32F + 0.1F * MathHelper.sin(time * 0.2F + i);
            float[] xs = {bx, bx * 1.12F}, ys = {y, y + hgt}, zs = {bz, bz * 1.12F};
            ribbon(b, m, xs, ys, zs, 2, cx, cy, cz, 0.06F, 0.0F, ca, cb, 0.85F * inten, 0.0F);
        }
        groundRing(b, m, ca, 0.9F * size, 0.07F * size, 0.35F * inten, cx, cy, cz);
    }

    private static void groundRing(VertexConsumer b, Matrix4f m, float[] col, float radius, float width, float alpha,
                                   float cx, float cy, float cz) {
        int n = 25;
        float[] xs = new float[n], ys = new float[n], zs = new float[n];
        for (int k = 0; k < n; k++) {
            float ang = k * TWO_PI / (n - 1);
            xs[k] = MathHelper.cos(ang) * radius; zs[k] = MathHelper.sin(ang) * radius; ys[k] = 0.03F;
        }
        ribbon(b, m, xs, ys, zs, n, cx, cy, cz, width, width, col, col, alpha, alpha);
    }
}
