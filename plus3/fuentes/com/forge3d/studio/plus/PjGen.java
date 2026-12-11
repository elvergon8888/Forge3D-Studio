package com.forge3d.studio.plus;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Genera las partes del personaje: piel, rostro, pelo, ropa, calzado y accesorios. */
public final class PjGen {
    private PjGen() {}

    public static final class Part { public String name, color, preset; public MB mb; public float rough = 0.6f, metal = 0f, opac = 1f, scale = 1f; public float[] emis; public boolean skin; }

    static Part part(String name, MB mb, String color, float rough, float metal) { Part p = new Part(); p.name = name; p.mb = mb; p.color = color; p.rough = rough; p.metal = metal; return p; }
    static float[] P(float x, float y, float z) { return new float[]{x, y, z}; }
    static float distSeg(float px, float py, float pz, float[] a, float[] b) {
        float bx = b[0] - a[0], by = b[1] - a[1], bz = b[2] - a[2], wx = px - a[0], wy = py - a[1], wz = pz - a[2]; float l2 = bx * bx + by * by + bz * bz;
        float t = l2 < 1e-12f ? 0f : U.clamp((wx * bx + wy * by + wz * bz) / l2, 0f, 1f); float dx = wx - bx * t, dy = wy - by * t, dz = wz - bz * t; return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
    static float[] lerp3(float[] a, float[] b, float t) { return P(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t); }
    static float[] grad(Sdf.Fn f, float x, float y, float z, float e) {
        float gx = f.d(x + e, y, z) - f.d(x - e, y, z), gy = f.d(x, y + e, z) - f.d(x, y - e, z), gz = f.d(x, y, z + e) - f.d(x, y, z - e); return MB.nrm(new float[]{gx, gy, gz});
    }
    /** Proyecta (x,y) sobre la superficie marchando en z desde zFrom hacia zTo; NaN si no corta. */
    static float surfZ(Sdf.Fn f, float x, float y, float zFrom, float zTo) {
        int n = 60; float prevZ = zFrom, prev = f.d(x, y, zFrom); if (prev <= 0f) return Float.NaN;
        for (int i = 1; i <= n; i++) { float z = zFrom + (zTo - zFrom) * i / n; float d = f.d(x, y, z);
            if (d <= 0f) { float a = prevZ, b = z; for (int k = 0; k < 14; k++) { float m = (a + b) / 2f; if (f.d(x, y, m) > 0f) a = m; else b = m; } return (a + b) / 2f; }
            prevZ = z; prev = d; }
        return Float.NaN;
    }

    // ===================================================================== ROSTRO
    static void face(Pj.Spec s, Pj.Rig r, Pj.Body body, JSONObject rj, MB skin, MB[] feat, float yawHead) {
        float u = s.u, hs = s.cabeza, hc = r.headC; float zS = 0.4f * u; float eyeY = hc + 0.010f * u * hs, eyeX = 0.034f * u * hs;
        // feat: 0 ojos(blanco) 1 iris 2 pupilas 3 labios 4 cejas
        for (int sd = -1; sd <= 1; sd += 2) {
            float z = surfZ(body, sd * eyeX, eyeY, zS, -0.1f * u); if (Float.isNaN(z)) continue; float er = 0.0125f * u * hs;
            feat[0].blob(sd * eyeX, eyeY, z - er * 0.35f, er, er * 0.92f, er, 0f, 1, false);
            feat[1].blob(sd * eyeX, eyeY, z + er * 0.52f, er * 0.62f, er * 0.62f, er * 0.28f, 0f, 2, false);
            feat[2].blob(sd * eyeX, eyeY, z + er * 0.68f, er * 0.30f, er * 0.30f, er * 0.12f, 0f, 3, false);
            // cejas
            List<float[]> br = new ArrayList<float[]>(); for (int i = 0; i <= 8; i++) { float t = i / 8f; float bx = sd * (0.018f + 0.042f * t) * u * hs; float by = eyeY + (0.026f + 0.012f * (float) Math.sin(Math.PI * t * 0.9f)) * u * hs - 0.006f * t * u; float bz = surfZ(body, bx, by, zS, -0.1f * u); if (!Float.isNaN(bz)) br.add(P(bx, by, bz + 0.0012f * u)); }
            if (br.size() > 2) feat[4].tube(br, new float[]{0.0026f * u, 0.0032f * u, 0.0030f * u, 0.0028f * u, 0.0024f * u, 0.002f * u, 0.0016f * u, 0.0014f * u, 0.001f * u}, 4, true);
            // orejas
            skin.blob(sd * 0.087f * u * hs, hc - 0.004f * u, 0.0f, 0.0075f * u, 0.022f * u, 0.016f * u, 0.05f, 4, false);
        }
        // nariz
        float nz = surfZ(body, 0, hc - 0.028f * u * hs, zS, -0.1f * u); if (!Float.isNaN(nz)) { skin.blob(0, hc - 0.03f * u * hs, nz + 0.003f * u, 0.0105f * u, 0.016f * u, 0.016f * u, 0.03f, 5, false); skin.blob(0, hc - 0.045f * u * hs, nz + 0.0f, 0.016f * u, 0.0095f * u, 0.0125f * u, 0.03f, 6, false); }
        // labios
        float my = hc - 0.072f * u * hs; List<float[]> up = new ArrayList<float[]>(), lo = new ArrayList<float[]>();
        for (int i = 0; i <= 14; i++) { float t = i / 14f; float x = (t - 0.5f) * 0.05f * u * hs; float cup = 0.0045f * u * (float) Math.sin(Math.PI * t) * 0.9f; float dip = Math.abs(t - 0.5f) < 0.07f ? 0.0018f * u : 0f;
            float yu = my + cup - dip, yl = my - 0.0065f * u * (float) Math.sin(Math.PI * t); float zu = surfZ(body, x, yu, zS, -0.1f * u), zl = surfZ(body, x, yl, zS, -0.1f * u); if (!Float.isNaN(zu)) up.add(P(x, yu, zu + 0.0016f * u)); if (!Float.isNaN(zl)) lo.add(P(x, yl, zl + 0.0016f * u)); }
        float[] ru = new float[up.size()], rl = new float[lo.size()]; for (int i = 0; i < ru.length; i++) { float t = i / (float) Math.max(1, ru.length - 1); ru[i] = 0.0038f * u * (0.4f + 0.6f * (float) Math.sin(Math.PI * t)); } for (int i = 0; i < rl.length; i++) { float t = i / (float) Math.max(1, rl.length - 1); rl[i] = 0.0048f * u * (0.4f + 0.6f * (float) Math.sin(Math.PI * t)); }
        if (up.size() > 2) feat[3].tube(up, ru, 6, true); if (lo.size() > 2) feat[3].tube(lo, rl, 6, true);
    }

    // ===================================================================== PELO
    static void hair(Pj.Spec s, Pj.Rig r, Pj.Body body, JSONObject hj, MB mb, float vox) {
        String estilo = U.strOr(hj, "largo_suelto", "estilo"); if (estilo.equals("ninguno") || estilo.equals("calvo")) return;
        float u = s.u, hs = s.cabeza, hc = r.headC; float cz = 0.012f * u; float rx = 0.088f * u * hs + 0.004f * u, ry = 0.116f * u * hs + 0.004f * u, rz = 0.1f * u * hs + 0.004f * u;
        float len = U.num(hj, estilo.equals("corto") ? 0.11f : (estilo.equals("bob") ? 0.22f : (estilo.equals("coleta") ? 0.42f : 0.52f)), "largo") * (U.has(hj, "largo") ? 1f : u);
        int n = Math.max(40, Math.min(700, U.integer(hj, 260, "mechones"))); String raya = U.strOr(hj, "izq", "raya"); float drift = raya.equals("izq") ? 1f : (raya.equals("der") ? -1f : 0f);
        Random rnd = new Random(U.integer(hj, 5, "semilla") * 977L + 3); float st = 0.02f * u; int steps = Math.max(3, Math.round(len / st)); boolean tail = estilo.equals("coleta"); float[] knot = P(0, hc + 0.01f * u, -0.115f * u * hs);
        for (int i = 0; i < n; i++) {
            float phi = (float) (0.12 + rnd.nextFloat() * 1.85), th = rnd.nextFloat() * 6.2832f; float x = rx * (float) (Math.sin(phi) * Math.cos(th)), zz = cz + rz * (float) (Math.sin(phi) * Math.sin(th)), y = hc + ry * (float) Math.cos(phi);
            boolean frontHalf = zz > cz + rz * 0.10f; if (frontHalf && Math.abs(x) < rx * 0.62f) continue; // el pelo no cae por delante de la cara; solo mechones laterales
            float[] nn = MB.nrm(new float[]{x / (rx * rx), (y - hc) / (ry * ry), (zz - cz) / (rz * rz)}); float[] p = P(x + nn[0] * 0.002f * u, y + nn[1] * 0.002f * u, zz + nn[2] * 0.002f * u);
            List<float[]> pts = new ArrayList<float[]>(); pts.add(p); float[] v = MB.nrm(new float[]{nn[0] * 0.55f, nn[1] * 0.3f - 0.25f, nn[2] * 0.55f}); if (frontHalf) v = MB.nrm(new float[]{Math.signum(x) * 0.9f, -0.35f, -0.35f});
            float w0 = (0.016f + 0.005f * rnd.nextFloat()) * u; float sideBias = (zz > cz ? drift * 0.22f * (zz - cz) / rz : 0f);
            for (int k = 0; k < steps; k++) {
                float prog = k / (float) steps; float[] g = P(0, -1f, tail ? -0.12f : 0f);
                if (tail && k < 9) { float[] to = MB.nrm(new float[]{knot[0] - p[0], knot[1] - p[1], knot[2] - p[2]}); v = MB.nrm(new float[]{v[0] * 0.4f + to[0] * 0.6f, v[1] * 0.4f + to[1] * 0.6f, v[2] * 0.4f + to[2] * 0.6f}); }
                else v = MB.nrm(new float[]{v[0] * 0.6f + g[0] * 0.4f + sideBias * 0.1f + (rnd.nextFloat() - 0.5f) * 0.05f, v[1] * 0.6f + g[1] * 0.4f, v[2] * 0.6f + g[2] * 0.4f + (rnd.nextFloat() - 0.5f) * 0.05f});
                p = P(p[0] + v[0] * st, p[1] + v[1] * st, p[2] + v[2] * st);
                float clear = 0.008f * u; float dd = body.d(p[0], p[1], p[2]);
                if (dd < clear) { float[] gr = grad(body, p[0], p[1], p[2], 0.004f * u); float push = clear - dd; p = P(p[0] + gr[0] * push, p[1] + gr[1] * push, p[2] + gr[2] * push); v = MB.nrm(new float[]{v[0] + gr[0] * 0.25f, v[1] + gr[1] * 0.1f, v[2] + gr[2] * 0.25f}); }
                pts.add(p);
                if (tail && k >= 9) { /* los mechones de la coleta convergen */ }
            }
            // cinta
            List<float[]> L = new ArrayList<float[]>(), R = new ArrayList<float[]>(); int m = pts.size(); float[] outA = null;
            for (int a = 0; a < m; a++) {
                float[] q = pts.get(a), q0 = pts.get(Math.max(0, a - 1)), q1 = pts.get(Math.min(m - 1, a + 1)); float[] dir = MB.nrm(new float[]{q1[0] - q0[0], q1[1] - q0[1], q1[2] - q0[2]});
                float[] ou = grad(body, q[0], q[1], q[2], 0.006f * u); float[] sd = MB.cross(dir, ou); if (MB.dot(sd, sd) < 1e-6f) sd = new float[]{1, 0, 0}; sd = MB.nrm(sd); float w = w0 * (1f - 0.65f * a / (float) m);
                L.add(P(q[0] - sd[0] * w, q[1] - sd[1] * w, q[2] - sd[2] * w)); R.add(P(q[0] + sd[0] * w, q[1] + sd[1] * w, q[2] + sd[2] * w)); if (a == m / 2) outA = ou;
            }
            mb.strip(L, R, outA != null ? outA : P(0, 0, 1));
        }
        // casquete
        final float fcx = 0f, fcy = hc, fcz = cz, frx = rx, fry = ry, frz = rz; final float hcc = hc; final float uu = u;
        Sdf.Fn base = new Sdf.Fn() { public float d(float x, float y, float z) { return Sdf.ellipsoid(x, y, z, fcx, fcy, fcz, frx, fry, frz) - 0.004f * uu; } };
        Sdf.Fn cap = new Sdf.Fn() { public float d(float x, float y, float z) {
            float b = Sdf.ellipsoid(x, y, z, fcx, fcy, fcz, frx, fry, frz) - 0.004f * uu; float t = U.smooth(-0.01f * uu, 0.05f * uu, z - fcz); float yl = U.lerp(hcc - 0.075f * uu, hcc + 0.062f * uu, t); return Math.max(b, yl - y); } };
        float v2 = Math.max(0.006f * u, vox * 0.7f); float[] bn = {-rx - 0.02f, hc - 0.1f * u, cz - rz - 0.02f}, bx = {rx + 0.02f, hc + ry + 0.02f, cz + rz + 0.02f};
        SurfaceNets.build(cap, base, v2 * 0.9f, bn, bx, v2, mb);
    }

    // ===================================================================== ROPA
    abstract static class Cl extends Sdf.Fn { abstract float baseD(float x, float y, float z); abstract float mask(float x, float y, float z); public float d(float x, float y, float z) { return Math.max(baseD(x, y, z), mask(x, y, z)); } }
    static float polyDist(float x, float y, float z, float[][] pts) { float d = 1e9f; for (int i = 0; i < pts.length - 1; i++) d = Math.min(d, distSeg(x, y, z, pts[i], pts[i + 1])); return d; }

    static float[][] sleevePath(Pj.Rig r, int sd, String mangas, float ratioOut) {
        float[] sh = sd == 0 ? r.shL : r.shR, el = sd == 0 ? r.elL : r.elR, wr = sd == 0 ? r.wrL : r.wrR; float[] cut;
        if (mangas.equals("largas")) cut = lerp3(el, wr, 0.97f); else if (mangas.equals("tres_cuartos")) cut = lerp3(el, wr, 0.5f); else if (mangas.equals("cortas")) cut = lerp3(sh, el, 0.55f); else cut = lerp3(sh, el, 0.08f);
        if (mangas.equals("cortas") || mangas.equals("sin")) return new float[][]{sh, cut}; return new float[][]{sh, el, cut};
    }

    static MB shellTop(final Pj.Spec s, final Pj.Rig r, final Pj.Body body, JSONObject tj, float vox, float yaw, final boolean dress, final float hemY) {
        final float u = s.u; final String tipo = U.strOr(tj, "escote_v", "tipo"); final String mangas = U.strOr(tj, "tres_cuartos", "mangas"); final float escote = U.clamp(U.num(tj, 0.8f, "escote"), 0f, 1f);
        final float t = (dress ? 0.011f : 0.008f) * u + U.num(tj, 0f, "holgura"); final float[][] pl = sleevePath(r, 0, mangas, 1f), pr = sleevePath(r, 1, mangas, 1f);
        final float yHem = dress ? hemY : r.waistY - 0.035f * u + U.num(tj, 0f, "largo_ajuste"); final float yNeck = r.neckBase + (tipo.equals("cuello_alto") ? 0.06f * u : 0.012f * u); final float yb = r.bustY + 0.03f * u - 0.16f * u * (1f - escote) * 0.0f - (1f - escote) * 0.14f * u * 0f;
        final float apex = U.lerp(r.neckBase - 0.01f * u, r.bustY - 0.03f * u, escote); final float xw = 0.075f * u + 0.035f * u * (1f - escote * 0.3f); final float slope = (r.neckBase + 0.03f * u - apex) / xw; final float ssn = (float) Math.sqrt(1f + slope * slope);
        final float armR = 0.12f * u * Math.max(1f, s.brazos * 0.9f);
        Cl c = new Cl() {
            float baseD(float x, float y, float z) { return (dress ? body.dSkirt(x, y, z) : body.d(x, y, z)) - t - (dress ? Math.max(0f, (r.waistY - y)) * 0.12f : 0f); }
            float mask(float x, float y, float z) {
                float tor = Math.max(yHem - y, y - yNeck); float aL = Math.max(armDot(x, y, z, pl), polyDist(x, y, z, pl) - armR), aR = Math.max(armDot(x, y, z, pr), polyDist(x, y, z, pr) - armR); float m = Math.min(tor, Math.min(aL, aR));
                float cut = 1e9f;
                if (tipo.equals("escote_v")) cut = Math.max(((apex + slope * Math.abs(x)) - y) / ssn, 0.0f * u - z); else if (tipo.equals("redondo")) cut = Math.max(Sdf.ellipsoid(x, y, z, 0f, r.neckBase + 0.012f * u, 0.07f * u, 0.062f * u * Math.max(1f, s.cuello), 0.07f * u, 0.16f * u), 0.0f - z);
                else if (tipo.equals("hombros_fuera")) cut = r.shoulderY + 0.005f * u - y;
                if (cut < 1e8f) m = Math.max(m, -cut); return m; }
        };
        MB mb = new MB(yaw); Sdf.Fn base = new Sdf.Fn() { public float d(float x, float y, float z) { return (dress ? body.dSkirt(x, y, z) : body.d(x, y, z)) - t - (dress ? Math.max(0f, (r.waistY - y)) * 0.12f : 0f); } };
        float[] bmin = {body.bmin[0], Math.min(yHem, r.waistY) - 0.05f * u, body.bmin[2]}, bmax = {body.bmax[0], r.neckTop + 0.02f * u, body.bmax[2]};
        SurfaceNets.build(c, base, vox * 0.55f, bmin, bmax, vox, mb); return mb;
    }
    static float armDot(float x, float y, float z, float[][] path) { float[] a = path[path.length - 2], b = path[path.length - 1]; float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2]; float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9f; return ((x - b[0]) * dx + (y - b[1]) * dy + (z - b[2]) * dz) / l; }

    static MB shellSkirt(final Pj.Spec s, final Pj.Rig r, final Pj.Body body, JSONObject fj, float vox, float yaw) {
        final float u = s.u; final float yTop = r.waistY + 0.045f * u; final float hem = U.has(fj, "dobladillo") ? U.num(fj, 0.6f, "dobladillo") : (r.kneeL[1] + 0.16f * u); final float t = 0.013f * u + U.num(fj, 0f, "holgura"); final float flare = U.strOr(fj, "lapiz", "tipo").equals("evase") ? U.num(fj, 0.22f, "vuelo") : 0f;
        final float armD = 0.06f * u;
        Cl c = new Cl() {
            float baseD(float x, float y, float z) { return body.dSkirt(x, y, z) - t - flare * Math.max(0f, yTop - y); }
            float mask(float x, float y, float z) { float m = Math.max(hem - y, y - yTop); float da = Math.min(distSeg(x, y, z, r.elL, r.hdL), distSeg(x, y, z, r.elR, r.hdR)); return Math.max(m, armD - da); }
        };
        MB mb = new MB(yaw); Sdf.Fn base = new Sdf.Fn() { public float d(float x, float y, float z) { return body.dSkirt(x, y, z) - t - flare * Math.max(0f, yTop - y); } };
        float ext = flare * (yTop - hem) + 0.06f; float[] bmin = {body.bmin[0] - ext, hem - 0.04f * u, body.bmin[2] - ext}, bmax = {body.bmax[0] + ext, yTop + 0.03f * u, body.bmax[2] + ext};
        SurfaceNets.build(c, base, vox * 0.55f, bmin, bmax, vox, mb); return mb;
    }
    static MB shellPants(final Pj.Spec s, final Pj.Rig r, final Pj.Body body, JSONObject pj, float vox, float yaw) {
        final float u = s.u; final float yTop = r.hipY + 0.12f * u; final float hem = U.has(pj, "dobladillo") ? U.num(pj, 0.1f, "dobladillo") : (r.ankleL[1] + 0.02f * u); final float t = 0.010f * u + U.num(pj, 0f, "holgura"); final float armD = 0.06f * u;
        Cl c = new Cl() { float baseD(float x, float y, float z) { return body.d(x, y, z) - t; } float mask(float x, float y, float z) { float m = Math.max(hem - y, y - yTop); float da = Math.min(distSeg(x, y, z, r.elL, r.hdL), distSeg(x, y, z, r.elR, r.hdR)); return Math.max(m, armD - da); } };
        MB mb = new MB(yaw); Sdf.Fn base = new Sdf.Fn() { public float d(float x, float y, float z) { return body.d(x, y, z) - t; } };
        float[] bmin = {body.bmin[0], hem - 0.03f * u, body.bmin[2]}, bmax = {body.bmax[0], yTop + 0.02f * u, body.bmax[2]}; SurfaceNets.build(c, base, vox * 0.55f, bmin, bmax, vox, mb); return mb;
    }
    static MB shellBra(final Pj.Spec s, final Pj.Rig r, final Pj.Body body, float vox, float yaw) {
        final float u = s.u; final float R = 0.056f * u * s.busto; final float bx = 0.07f * u * s.bustoSep + R * 0.42f; final float by = r.bustY + s.bustoAlt - s.bustoCaida * R * 0.4f - R * 0.1f; final float bz = 0.07f * u + R * 0.5f * s.bustoProy; final float t = 0.0035f * u;
        Cl c = new Cl() { float baseD(float x, float y, float z) { return body.d(x, y, z) - t; }
            float mask(float x, float y, float z) { float e = Math.min(Sdf.ellipsoid(x, y, z, bx, by, bz, R * 1.12f, R * 0.9f, R * 1.0f * s.bustoProy), Sdf.ellipsoid(x, y, z, -bx, by, bz, R * 1.12f, R * 0.9f, R * 1.0f * s.bustoProy)); return Math.max(Math.max(e, y - (by + R * 0.30f)), 0.0f - z + bz * 0.2f); } };
        MB mb = new MB(yaw); Sdf.Fn base = new Sdf.Fn() { public float d(float x, float y, float z) { return body.d(x, y, z) - t; } };
        float[] bmin = {-bx - R * 1.3f, by - R * 1.1f, 0f}, bmax = {bx + R * 1.3f, by + R * 0.6f, bz + R * 1.2f}; SurfaceNets.build(c, base, vox * 0.5f, bmin, bmax, vox * 0.8f, mb); return mb;
    }
    static MB shellShoe(final Pj.Spec s, final Pj.Rig r, final Pj.Body body, final boolean boot, float vox, float yaw) {
        final float u = s.u; final float t = 0.006f * u; final float yTop = boot ? r.kneeL[1] - 0.04f * u : r.ankleL[1] + 0.025f * u;
        // mascara simple: por debajo de yTop y cerca de las piernas inferiores
        Cl c2 = new Cl() { float baseD(float x, float y, float z) { return body.d(x, y, z) - t; } float mask(float x, float y, float z) { float dl = Math.min(distSeg(x, y, z, r.kneeL, r.toeL), distSeg(x, y, z, r.kneeR, r.toeR)); return Math.max(y - yTop, dl - (boot ? 0.2f : 0.12f) * u); } };
        MB mb = new MB(yaw); Sdf.Fn base = new Sdf.Fn() { public float d(float x, float y, float z) { return body.d(x, y, z) - t; } };
        float[] bmin = {body.bmin[0], -0.02f, body.bmin[2]}, bmax = {body.bmax[0], yTop + 0.02f * u, body.bmax[2]}; SurfaceNets.build(c2, base, vox * 0.5f, bmin, bmax, vox * 0.8f, mb); return mb;
    }
}
