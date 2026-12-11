package com.forge3d.studio.plus;

import com.forge3d.studio.engine.Mesh;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Arboles con ramas recursivas y hojas, helechos, hierba alta y maleza (espacio local con altura 1). */
public final class Organic {
    private Organic() {}

    static final class Sp {
        float trunkLen, trunkR, lenDecay, radDecay, angleDeg, droop, tropism, curl, leafSize, cluster; int depth, kids, leaves; boolean hanging, dead, pine;
    }
    static Sp species(String t) {
        Sp s = new Sp();
        if (t.equals("arbol_pino")) { s.pine = true; s.trunkLen = 1f; s.trunkR = 0.022f; s.lenDecay = 0.7f; s.radDecay = 0.5f; s.angleDeg = 80f; s.droop = 0.12f; s.tropism = 0.05f; s.curl = 0.02f; s.depth = 1; s.kids = 0; s.leafSize = 0.05f; s.cluster = 0.05f; s.leaves = 0; }
        else if (t.equals("arbol_abedul")) { s.trunkLen = 0.42f; s.trunkR = 0.017f; s.lenDecay = 0.7f; s.radDecay = 0.6f; s.angleDeg = 28f; s.droop = 0.08f; s.tropism = 0.1f; s.curl = 0.1f; s.depth = 3; s.kids = 3; s.leafSize = 0.05f; s.cluster = 0.07f; s.leaves = 6; }
        else if (t.equals("arbol_sauce")) { s.trunkLen = 0.3f; s.trunkR = 0.035f; s.lenDecay = 0.78f; s.radDecay = 0.6f; s.angleDeg = 55f; s.droop = 0.5f; s.tropism = 0.0f; s.curl = 0.1f; s.depth = 3; s.kids = 4; s.leafSize = 0.12f; s.cluster = 0.05f; s.leaves = 5; s.hanging = true; }
        else if (t.equals("arbol_cerezo")) { s.trunkLen = 0.34f; s.trunkR = 0.03f; s.lenDecay = 0.74f; s.radDecay = 0.62f; s.angleDeg = 44f; s.droop = 0.06f; s.tropism = 0.12f; s.curl = 0.14f; s.depth = 3; s.kids = 3; s.leafSize = 0.07f; s.cluster = 0.09f; s.leaves = 9; }
        else if (t.equals("arbol_seco")) { s.dead = true; s.trunkLen = 0.42f; s.trunkR = 0.03f; s.lenDecay = 0.66f; s.radDecay = 0.58f; s.angleDeg = 52f; s.droop = 0.0f; s.tropism = 0.02f; s.curl = 0.2f; s.depth = 4; s.kids = 3; s.leafSize = 0f; s.cluster = 0f; s.leaves = 0; }
        else { s.trunkLen = 0.36f; s.trunkR = 0.036f; s.lenDecay = 0.72f; s.radDecay = 0.62f; s.angleDeg = 42f; s.droop = 0.05f; s.tropism = 0.15f; s.curl = 0.12f; s.depth = 3; s.kids = 3; s.leafSize = 0.1f; s.cluster = 0.11f; s.leaves = 9; }
        return s;
    }

    static final class Ctx { Mesh trunk, leaf; Flora.X x; Random r; Sp sp; int q, sides; float[] center = {0, 0.6f, 0}; String tipo; }

    private static float[] v(float a, float b, float c) { return new float[]{a, b, c}; }
    private static float[] nrm(float[] a) { return MB.nrm(a); }
    private static float[] rotAbout(float[] d, float ang, float az, Random r) {
        float[] ref = Math.abs(d[1]) > 0.9f ? v(1, 0, 0) : v(0, 1, 0); float[] u = nrm(MB.cross(ref, d)), w = nrm(MB.cross(d, u));
        float[] perp = {u[0] * (float) Math.cos(az) + w[0] * (float) Math.sin(az), u[1] * (float) Math.cos(az) + w[1] * (float) Math.sin(az), u[2] * (float) Math.cos(az) + w[2] * (float) Math.sin(az)};
        float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang); return nrm(v(d[0] * ca + perp[0] * sa, d[1] * ca + perp[1] * sa, d[2] * ca + perp[2] * sa));
    }
    private static void tube(Ctx c, float[][] pts, float[] radii) {
        int n = pts.length, S = c.sides; float[][][] ring = new float[n][S][], nr = new float[n][S][]; float[] up = v(0, 1, 0); float[] prevS = null;
        for (int i = 0; i < n; i++) {
            float[] t = nrm(new float[]{pts[Math.min(n - 1, i + 1)][0] - pts[Math.max(0, i - 1)][0], pts[Math.min(n - 1, i + 1)][1] - pts[Math.max(0, i - 1)][1], pts[Math.min(n - 1, i + 1)][2] - pts[Math.max(0, i - 1)][2]});
            float[] s = MB.cross(up, t); if (MB.dot(s, s) < 1e-6f) s = prevS != null ? prevS : v(1, 0, 0); s = nrm(s); prevS = s; float[] nn = nrm(MB.cross(t, s));
            for (int k = 0; k < S; k++) { double a = k * 2 * Math.PI / S; float ca = (float) Math.cos(a), sa = (float) Math.sin(a); float[] d = {s[0] * ca + nn[0] * sa, s[1] * ca + nn[1] * sa, s[2] * ca + nn[2] * sa};
                ring[i][k] = v(pts[i][0] + d[0] * radii[i], pts[i][1] + d[1] * radii[i], pts[i][2] + d[2] * radii[i]); nr[i][k] = d; }
        }
        for (int i = 0; i < n - 1; i++) for (int k = 0; k < S; k++) { int k2 = (k + 1) % S; Flora.smoothTri(c.trunk, c.x, ring[i][k], ring[i + 1][k], ring[i + 1][k2], nr[i][k], nr[i + 1][k], nr[i + 1][k2]); Flora.smoothTri(c.trunk, c.x, ring[i][k], ring[i + 1][k2], ring[i][k2], nr[i][k], nr[i + 1][k2], nr[i][k2]); }
    }
    private static void leafCard(Ctx c, float[] cen, float size, float[] nrmv, float[] along, boolean narrow) {
        float[] n = nrm(nrmv); float[] t = nrm(MB.cross(n, along)); if (MB.dot(t, t) < 1e-6f) t = v(1, 0, 0); float[] b = nrm(MB.cross(t, n));
        float tw = narrow ? 0.22f : 0.5f, bl = narrow ? 1.5f : 1f;
        float[] top = v(cen[0] + b[0] * size * bl, cen[1] + b[1] * size * bl, cen[2] + b[2] * size * bl), bot = v(cen[0] - b[0] * size * 0.5f * bl, cen[1] - b[1] * size * 0.5f * bl, cen[2] - b[2] * size * 0.5f * bl);
        float[] l = v(cen[0] - t[0] * size * tw, cen[1] - t[1] * size * tw, cen[2] - t[2] * size * tw), r = v(cen[0] + t[0] * size * tw, cen[1] + t[1] * size * tw, cen[2] + t[2] * size * tw);
        float[] rad = nrm(v(cen[0] - c.center[0], cen[1] - c.center[1] + 0.15f, cen[2] - c.center[2])); float[] sn = nrm(v(n[0] * 0.55f + rad[0] * 0.45f, n[1] * 0.55f + rad[1] * 0.45f, n[2] * 0.55f + rad[2] * 0.45f));
        Flora.smoothTri(c.leaf, c.x, l, top, r, sn, sn, sn); Flora.smoothTri(c.leaf, c.x, l, r, bot, sn, sn, sn);
    }
    private static void tipLeaves(Ctx c, float[] p, float[] d) {
        Sp s = c.sp; if (s.leaves <= 0) return; int n = c.q == 0 ? Math.max(3, s.leaves / 2) : (c.q == 1 ? Math.round(s.leaves * 1.7f) : s.leaves * 3);
        for (int i = 0; i < n; i++) {
            float[] o = v((c.r.nextFloat() - 0.5f) * 2f * s.cluster, (c.r.nextFloat() - 0.5f) * 2f * s.cluster * 0.8f, (c.r.nextFloat() - 0.5f) * 2f * s.cluster); float[] cen = v(p[0] + o[0], Math.max(s.hanging ? 0.3f : -9f, p[1] + o[1]), p[2] + o[2]);
            float[] nv = nrm(v((c.r.nextFloat() - 0.5f) * 2f + d[0] * 0.6f, (c.r.nextFloat() - 0.2f) * 1.2f, (c.r.nextFloat() - 0.5f) * 2f + d[2] * 0.6f));
            if (s.hanging) { leafCard(c, cen, s.leafSize * (0.8f + 0.5f * c.r.nextFloat()), v(c.r.nextFloat() - 0.5f, 0.2f, c.r.nextFloat() - 0.5f), v(0.1f * (c.r.nextFloat() - 0.5f), -1f, 0.1f * (c.r.nextFloat() - 0.5f)), true); }
            else leafCard(c, cen, s.leafSize * (0.75f + 0.5f * c.r.nextFloat()), nv, v(c.r.nextFloat() - 0.5f, c.r.nextFloat() - 0.5f, c.r.nextFloat() - 0.5f), false);
        }
    }
    private static void branch(Ctx c, float[] p0, float[] d0, float len, float r0, int depth) {
        Sp s = c.sp; c.sides = Math.max(3, (c.q == 0 ? 3 : (c.q == 1 ? 5 : 7)) - depth * 2); int segs = c.q == 0 ? 2 : (depth == 0 ? 4 : 3); float taper = depth >= s.depth ? 0.25f : 0.62f; float r1 = Math.max(0.0015f, r0 * taper);
        float[][] pts = new float[segs + 1][]; float[] radii = new float[segs + 1]; float[] d = nrm(d0); float[] p = p0.clone(); pts[0] = p.clone(); radii[0] = r0;
        for (int i = 1; i <= segs; i++) {
            float u = i / (float) segs; d = nrm(v(d[0] + (c.r.nextFloat() - 0.5f) * s.curl * 2f, d[1] + (c.r.nextFloat() - 0.5f) * s.curl * 2f + s.tropism * 0.25f - s.droop * u * 0.5f, d[2] + (c.r.nextFloat() - 0.5f) * s.curl * 2f));
            if (p[1] < 0.12f && d[1] < 0f) d = nrm(v(d[0], Math.abs(d[1]) * 0.2f, d[2]));
            p = v(p[0] + d[0] * len / segs, Math.max(0.04f, p[1] + d[1] * len / segs), p[2] + d[2] * len / segs); pts[i] = p.clone(); radii[i] = r0 + (r1 - r0) * u;
        }
        tube(c, pts, radii);
        if (depth < s.depth) {
            int kids = depth == 0 ? s.kids + 1 : Math.max(2, s.kids); float az = c.r.nextFloat() * 6.2832f;
            for (int k = 0; k < kids; k++) {
                int idx = k == kids - 1 ? segs : Math.max(1, Math.round(segs * (0.5f + 0.5f * (k + 1f) / kids))); float[] pp = pts[Math.min(idx, segs)]; az += 2.4f + c.r.nextFloat() * 0.5f;
                float ang = (float) Math.toRadians(s.angleDeg * (0.75f + 0.5f * c.r.nextFloat())); float[] dd = (k == kids - 1) ? rotAbout(d, ang * 0.35f, az, c.r) : rotAbout(d, ang, az, c.r);
                branch(c, pp, dd, len * s.lenDecay * (0.8f + 0.3f * c.r.nextFloat()), Math.max(0.002f, radii[Math.min(idx, segs)] * s.radDecay), depth + 1);
            }
        } else tipLeaves(c, p, d);
    }
    private static void spray(Ctx c, float[] a, float[] b, float w) {
        float[] dir = nrm(v(b[0] - a[0], b[1] - a[1], b[2] - a[2])); float[] side = nrm(MB.cross(dir, v(0, 1, 0))); if (MB.dot(side, side) < 1e-6f) side = v(1, 0, 0);
        float[] l = v(a[0] - side[0] * w, a[1] - side[1] * w - 0.01f, a[2] - side[2] * w), r = v(a[0] + side[0] * w, a[1] + side[1] * w - 0.01f, a[2] + side[2] * w), l2 = v(b[0] - side[0] * w * 0.4f, b[1] - 0.02f, b[2] - side[2] * w * 0.4f), r2 = v(b[0] + side[0] * w * 0.4f, b[1] - 0.02f, b[2] + side[2] * w * 0.4f);
        float[] n = nrm(v(0, 1, 0)); float[] rad = nrm(v(a[0], 0.2f, a[2])); float[] sn = nrm(v(n[0] * 0.5f + rad[0] * 0.5f, n[1] * 0.5f + rad[1] * 0.5f, n[2] * 0.5f + rad[2] * 0.5f));
        Flora.smoothTri(c.leaf, c.x, l, r, r2, sn, sn, sn); Flora.smoothTri(c.leaf, c.x, l, r2, l2, sn, sn, sn);
    }
    private static void pine(Ctx c) {
        Sp s = c.sp; int segs = 8; float[][] pts = new float[segs + 1][]; float[] radii = new float[segs + 1];
        for (int i = 0; i <= segs; i++) { float u = i / (float) segs; pts[i] = v((c.r.nextFloat() - 0.5f) * 0.01f, u * 0.97f, (c.r.nextFloat() - 0.5f) * 0.01f); radii[i] = s.trunkR * (1f - u * 0.9f) + 0.002f; }
        tube(c, pts, radii);
        float step = c.q == 0 ? 0.11f : (c.q == 1 ? 0.07f : 0.05f); int per = c.q == 0 ? 4 : 5; float az0 = c.r.nextFloat() * 6.28f;
        for (float h = 0.16f; h < 0.96f; h += step) {
            float L = 0.3f * (float) Math.pow(1f - h, 0.9) + 0.05f; az0 += 0.6f;
            for (int k = 0; k < per; k++) {
                float az = az0 + k * 6.2832f / per + (c.r.nextFloat() - 0.5f) * 0.4f; float[] dir = nrm(v((float) Math.cos(az), 0.2f - s.droop * 0.4f, (float) Math.sin(az))); float[] a = v(0, h, 0); float[] prev = a;
                int n = c.q == 0 ? 2 : 3; float[][] bp = new float[n + 1][]; float[] br = new float[n + 1]; bp[0] = a; br[0] = 0.006f;
                for (int i = 1; i <= n; i++) { float u = i / (float) n; float[] pn = v(a[0] + dir[0] * L * u, a[1] + dir[1] * L * u - u * u * L * 0.18f, a[2] + dir[2] * L * u); bp[i] = pn; br[i] = 0.006f * (1f - u * 0.8f); }
                int sd = c.sides; c.sides = 3; tube(c, bp, br); c.sides = sd;
                for (int i = 0; i < n; i++) spray(c, bp[i], bp[i + 1], L * 0.28f * (1f - i * 0.25f));
            }
        }
        // copa superior
        spray(c, v(0, 0.93f, 0), v(0.0f, 1.0f, 0.0f), 0.02f);
    }
    private static float[] sub(float[] a, float[] b) { return v(a[0] - b[0], a[1] - b[1], a[2] - b[2]); }

    // ---------------- helecho / hierba alta / maleza ----------------
    private static void fern(Ctx c, float scale) {
        int fronds = c.q == 0 ? 5 : (c.q == 1 ? 7 : 10); float az = c.r.nextFloat() * 6.28f;
        for (int f = 0; f < fronds; f++) {
            az += 6.2832f / fronds + (c.r.nextFloat() - 0.5f) * 0.4f; float L = scale * (0.8f + 0.4f * c.r.nextFloat()); float ca = (float) Math.cos(az), sa = (float) Math.sin(az); int n = c.q == 0 ? 5 : 8; float[] prev = v(0, 0.02f, 0);
            for (int i = 1; i <= n; i++) {
                float u = i / (float) n; float out = L * u * 0.85f, h = L * (0.9f * u - 0.95f * u * u + 0.12f); float[] cur = v(ca * out, Math.max(0.01f, h + 0.08f), sa * out); float w = L * 0.17f * (float) Math.sin(Math.PI * Math.min(1f, u * 0.9f + 0.05f)) + 0.01f;
                float[] sd = v(-sa, 0, ca); float[] a = v(prev[0] - sd[0] * w, prev[1] - 0.01f, prev[2] - sd[2] * w), b = v(prev[0] + sd[0] * w, prev[1] - 0.01f, prev[2] + sd[2] * w), cc = v(cur[0] - sd[0] * w * 0.6f, cur[1], cur[2] - sd[2] * w * 0.6f), dd = v(cur[0] + sd[0] * w * 0.6f, cur[1], cur[2] + sd[2] * w * 0.6f);
                float[] nUp = nrm(v(0.15f * ca, 1f, 0.15f * sa)); Flora.smoothTri(c.leaf, c.x, a, b, dd, nUp, nUp, nUp); Flora.smoothTri(c.leaf, c.x, a, dd, cc, nUp, nUp, nUp); prev = cur;
            }
        }
    }
    private static void tallGrass(Ctx c, float scale) {
        int blades = c.q == 0 ? 6 : (c.q == 1 ? 10 : 15);
        for (int b = 0; b < blades; b++) {
            float ang = c.r.nextFloat() * 6.2832f, off = 0.06f * c.r.nextFloat() * scale, h = (0.75f + 0.5f * c.r.nextFloat()) * scale, lean = (0.12f + 0.3f * c.r.nextFloat()) * scale, w = 0.03f * scale;
            float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang); float[] prevL = v(ca * off - sa * w, 0, sa * off + ca * w), prevR = v(ca * off + sa * w, 0, sa * off - ca * w); int n = 3;
            for (int i = 1; i <= n; i++) { float u = i / (float) n; float ww = w * (1f - u * 0.9f); float ox = off + lean * u * u; float[] cl = v(ca * ox - sa * ww, h * u, sa * ox + ca * ww), cr = v(ca * ox + sa * ww, h * u, sa * ox - ca * ww);
                float[] nUp = nrm(v(ca * 0.3f, 1f, sa * 0.3f)); Flora.smoothTri(c.leaf, c.x, prevL, prevR, cr, nUp, nUp, nUp); Flora.smoothTri(c.leaf, c.x, prevL, cr, cl, nUp, nUp, nUp); prevL = cl; prevR = cr; }
        }
    }

    public static int emit(String tipo, int q, Mesh trunk, Mesh leaf, Flora.X xf, Random rnd, int seed) {
        int s0 = (trunk != null ? trunk.getTriangleCount() : 0) + leaf.getTriangleCount();
        Ctx c = new Ctx(); c.trunk = trunk != null ? trunk : leaf; c.leaf = leaf; c.x = xf; c.r = rnd; c.q = q; c.tipo = tipo; c.sides = q == 0 ? 4 : (q == 1 ? 5 : 7);
        if (tipo.startsWith("arbol_")) {
            c.sp = species(tipo);
            if (c.sp.pine) pine(c);
            else { c.center = v(0, c.sp.trunkLen + 0.25f, 0); branch(c, v(0, 0, 0), v(0, 1, 0), c.sp.trunkLen, c.sp.trunkR, 0); }
        } else if (tipo.equals("helecho")) fern(c, 1f);
        else if (tipo.equals("hierba_alta")) tallGrass(c, 1f);
        else if (tipo.equals("maleza")) {
            c.center = v(0, 0.3f, 0); // arbusto bajo + helecho + hierba
            for (int i = 0; i < 2; i++) { Flora.X x2 = xf; }
            Mesh m = leaf; float[] cc = v(0, 0.28f, 0);
            tallGrass(c, 0.9f); fern(c, 0.7f);
            int sd = c.q == 0 ? 0 : 1; // blob de ramas bajas
            c.sp = species("arbol_roble"); c.sp.trunkLen = 0.22f; c.sp.depth = 2; c.sp.kids = 3; c.sp.leaves = 6; c.sp.leafSize = 0.07f; c.sp.cluster = 0.09f; branch(c, v(0.1f, 0, -0.05f), v(0.2f, 1f, 0.1f), 0.22f, 0.012f, 0);
        }
        return (trunk != null ? trunk.getTriangleCount() : 0) + leaf.getTriangleCount() - s0 + 0;
    }
}
