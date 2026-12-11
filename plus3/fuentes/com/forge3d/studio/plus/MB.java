package com.forge3d.studio.plus;

import com.forge3d.studio.engine.Mesh;
import java.util.List;
import java.util.Random;

/** Kit de geometria: acumula triangulos en una Mesh con giro (yaw) horneado. Normales explicitas. */
public final class MB {
    public final Mesh m = new Mesh();
    private final float cy, sy;
    public MB() { this(0f); }
    public MB(float yawDeg) { double r = Math.toRadians(yawDeg); cy = (float) Math.cos(r); sy = (float) Math.sin(r); }
    public int tris() { return m.getTriangleCount(); }

    private float px(float x, float z) { return cy * x + sy * z; }
    private float pz(float x, float z) { return -sy * x + cy * z; }

    public static float[] v(float x, float y, float z) { return new float[]{x, y, z}; }
    private static float[] sub(float[] a, float[] b) { return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    public static float[] cross(float[] a, float[] b) { return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    public static float dot(float[] a, float[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    public static float[] nrm(float[] a) { float l = (float) Math.sqrt(dot(a, a)); return l < 1e-12f ? new float[]{0, 1, 0} : new float[]{a[0] / l, a[1] / l, a[2] / l}; }

    /** Triangulo con normales por vertice. */
    public void triS(float[] a, float[] b, float[] c, float[] na, float[] nb, float[] nc) {
        float[] geo = cross(sub(b, a), sub(c, a));
        if (dot(geo, new float[]{na[0] + nb[0] + nc[0], na[1] + nb[1] + nc[1], na[2] + nb[2] + nc[2]}) < 0f) { float[] t = b; b = c; c = t; t = nb; nb = nc; nc = t; }
        m.addTriangleSmooth(px(a[0], a[2]), a[1], pz(a[0], a[2]), px(na[0], na[2]), na[1], pz(na[0], na[2]),
            px(b[0], b[2]), b[1], pz(b[0], b[2]), px(nb[0], nb[2]), nb[1], pz(nb[0], nb[2]),
            px(c[0], c[2]), c[1], pz(c[0], c[2]), px(nc[0], nc[2]), nc[1], pz(nc[0], nc[2]));
    }
    /** Triangulo plano: orienta cara y normal para que miren hacia 'outDir' (vector). */
    public void triDir(float[] a, float[] b, float[] c, float[] outDir) {
        float[] n = cross(sub(b, a), sub(c, a));
        float l = (float) Math.sqrt(dot(n, n)); if (l < 1e-14f) return;
        if (dot(n, outDir) < 0f) { float[] t = b; b = c; c = t; n = new float[]{-n[0], -n[1], -n[2]}; }
        n = new float[]{n[0] / l, n[1] / l, n[2] / l};
        triS(a, b, c, n, n, n);
    }
    /** Triangulo plano orientado hacia fuera de un punto de referencia interior. */
    public void triOut(float[] a, float[] b, float[] c, float[] ref) {
        float[] cen = {(a[0] + b[0] + c[0]) / 3f - ref[0], (a[1] + b[1] + c[1]) / 3f - ref[1], (a[2] + b[2] + c[2]) / 3f - ref[2]};
        triDir(a, b, c, cen);
    }
    public void quadDir(float[] a, float[] b, float[] c, float[] d, float[] outDir) { triDir(a, b, c, outDir); triDir(a, c, d, outDir); }
    public void quadOut(float[] a, float[] b, float[] c, float[] d, float[] ref) { triOut(a, b, c, ref); triOut(a, c, d, ref); }

    /** Caja con giro propio (yawDeg local) y jitter de vertices (piedra). */
    public void box(float cx, float cyy, float cz, float sx, float sh, float sz, float yawDeg, float jitter, Random r) {
        double a = Math.toRadians(yawDeg); float c = (float) Math.cos(a), s = (float) Math.sin(a);
        float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) {
            float x = ((i & 1) == 0 ? -0.5f : 0.5f) * sx, y = ((i & 2) == 0 ? -0.5f : 0.5f) * sh, z = ((i & 4) == 0 ? -0.5f : 0.5f) * sz;
            if (jitter > 0f && r != null) { x += (r.nextFloat() - 0.5f) * jitter * sx; y += (r.nextFloat() - 0.5f) * jitter * sh; z += (r.nextFloat() - 0.5f) * jitter * sz; }
            p[i] = new float[]{cx + c * x + s * z, cyy + y, cz - s * x + c * z};
        }
        float[] ref = {cx, cyy, cz};
        int[][] f = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};
        for (int[] q : f) quadOut(p[q[0]], p[q[1]], p[q[2]], p[q[3]], ref);
    }
    public void box(float cx, float cyy, float cz, float sx, float sh, float sz) { box(cx, cyy, cz, sx, sh, sz, 0f, 0f, null); }

    /** Barrido de seccion rectangular (ancho w en 'side', alto h en 'normal') a lo largo de una polilinea. */
    public void sweepRect(List<float[]> path, float w, float h, float[] up, boolean caps) {
        int n = path.size(); if (n < 2) return;
        float[][][] ring = new float[n][4][]; float[][] cen = new float[n][];
        float[] prevS = null;
        for (int i = 0; i < n; i++) {
            float[] t = nrm(sub(path.get(Math.min(n - 1, i + 1)), path.get(Math.max(0, i - 1))));
            float[] s = cross(up, t); if (dot(s, s) < 1e-8f) s = prevS != null ? prevS : new float[]{1, 0, 0}; s = nrm(s); prevS = s;
            float[] nn = nrm(cross(t, s));
            float[] p = path.get(i); cen[i] = p;
            ring[i][0] = new float[]{p[0] - s[0] * w / 2 - nn[0] * h / 2, p[1] - s[1] * w / 2 - nn[1] * h / 2, p[2] - s[2] * w / 2 - nn[2] * h / 2};
            ring[i][1] = new float[]{p[0] + s[0] * w / 2 - nn[0] * h / 2, p[1] + s[1] * w / 2 - nn[1] * h / 2, p[2] + s[2] * w / 2 - nn[2] * h / 2};
            ring[i][2] = new float[]{p[0] + s[0] * w / 2 + nn[0] * h / 2, p[1] + s[1] * w / 2 + nn[1] * h / 2, p[2] + s[2] * w / 2 + nn[2] * h / 2};
            ring[i][3] = new float[]{p[0] - s[0] * w / 2 + nn[0] * h / 2, p[1] - s[1] * w / 2 + nn[1] * h / 2, p[2] - s[2] * w / 2 + nn[2] * h / 2};
        }
        for (int i = 0; i < n - 1; i++) {
            float[] ref = {(cen[i][0] + cen[i + 1][0]) / 2, (cen[i][1] + cen[i + 1][1]) / 2, (cen[i][2] + cen[i + 1][2]) / 2};
            for (int k = 0; k < 4; k++) { int k2 = (k + 1) % 4; quadOut(ring[i][k], ring[i + 1][k], ring[i + 1][k2], ring[i][k2], ref); }
        }
        if (caps) {
            for (int e = 0; e < 2; e++) {
                int i = e == 0 ? 0 : n - 1; float[] dir = e == 0 ? sub(path.get(0), path.get(1)) : sub(path.get(n - 1), path.get(n - 2));
                quadDir(ring[i][0], ring[i][1], ring[i][2], ring[i][3], dir);
            }
        }
    }
    /** Tubo de radio variable con normales suaves. */
    public void tube(List<float[]> path, float[] radii, int sides, boolean caps) {
        int n = path.size(); if (n < 2) return;
        float[][][] ring = new float[n][sides][]; float[][][] nr = new float[n][sides][];
        float[] up = {0, 1, 0}; float[] prevS = null;
        for (int i = 0; i < n; i++) {
            float[] t = nrm(sub(path.get(Math.min(n - 1, i + 1)), path.get(Math.max(0, i - 1))));
            float[] s = cross(up, t); if (dot(s, s) < 1e-6f) { s = prevS != null ? prevS : new float[]{1, 0, 0}; } s = nrm(s); prevS = s;
            float[] nn = nrm(cross(t, s)); float[] p = path.get(i); float r = radii[Math.min(i, radii.length - 1)];
            for (int k = 0; k < sides; k++) {
                double a = k * 2 * Math.PI / sides; float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                float[] d = {s[0] * ca + nn[0] * sa, s[1] * ca + nn[1] * sa, s[2] * ca + nn[2] * sa};
                ring[i][k] = new float[]{p[0] + d[0] * r, p[1] + d[1] * r, p[2] + d[2] * r}; nr[i][k] = d;
            }
        }
        for (int i = 0; i < n - 1; i++) for (int k = 0; k < sides; k++) {
            int k2 = (k + 1) % sides;
            float[] a = ring[i][k], b = ring[i + 1][k], c = ring[i + 1][k2], d = ring[i][k2];
            triS(a, b, c, nr[i][k], nr[i + 1][k], nr[i + 1][k2]); triS(a, c, d, nr[i][k], nr[i + 1][k2], nr[i][k2]);
        }
        if (caps) for (int e = 0; e < 2; e++) {
            int i = e == 0 ? 0 : n - 1; float[] dir = e == 0 ? sub(path.get(0), path.get(1)) : sub(path.get(n - 1), path.get(n - 2)); float[] nd = nrm(dir);
            for (int k = 0; k < sides; k++) { int k2 = (k + 1) % sides; triDir(path.get(i), ring[i][k], ring[i][k2], nd); }
        }
    }
    /** Solido de revolucion: perfil {radio, y} de abajo a arriba; flat = caras planas. */
    public void lathe(float[][] prof, int sides, boolean flat, float yawOffsetDeg) { lathe(prof, sides, flat, yawOffsetDeg, 0f, 0f); }
    public void lathe(float[][] prof, int sides, boolean flat, float yawOffsetDeg, float cx, float cz) {
        float off = (float) Math.toRadians(yawOffsetDeg);
        for (int i = 0; i < prof.length - 1; i++) {
            float r0 = prof[i][0], y0 = prof[i][1], r1 = prof[i + 1][0], y1 = prof[i + 1][1];
            float dr = r1 - r0, dy = y1 - y0; float nl = (float) Math.sqrt(dr * dr + dy * dy); if (nl < 1e-9f) continue;
            float nr_ = dy / nl, ny_ = -dr / nl; // normal en plano (radio,y)
            for (int k = 0; k < sides; k++) {
                float a0 = off + (float) (k * 2 * Math.PI / sides), a1 = off + (float) ((k + 1) * 2 * Math.PI / sides), am = (a0 + a1) / 2;
                float[] p00 = {cx + (float) Math.cos(a0) * r0, y0, cz + (float) Math.sin(a0) * r0}, p01 = {cx + (float) Math.cos(a1) * r0, y0, cz + (float) Math.sin(a1) * r0};
                float[] p10 = {cx + (float) Math.cos(a0) * r1, y1, cz + (float) Math.sin(a0) * r1}, p11 = {cx + (float) Math.cos(a1) * r1, y1, cz + (float) Math.sin(a1) * r1};
                if (flat) { float[] n = {(float) Math.cos(am) * nr_, ny_, (float) Math.sin(am) * nr_}; if (r0 > 1e-6f) triDir(p00, p10, p01, n); if (r1 > 1e-6f || r0 > 1e-6f) { if (r1 > 1e-6f) triDir(p01, p10, p11, n); } if (r0 <= 1e-6f && r1 > 1e-6f) { /* base degenerada */ } }
                else {
                    float[] n00 = {(float) Math.cos(a0) * nr_, ny_, (float) Math.sin(a0) * nr_}, n01 = {(float) Math.cos(a1) * nr_, ny_, (float) Math.sin(a1) * nr_};
                    if (r0 > 1e-6f) triS(p00, p10, p01, n00, n00, n01);
                    if (r1 > 1e-6f) triS(p01, p10, p11, n01, n00, n01);
                }
            }
        }
    }
    /** Banda entre dos polilineas del mismo tamano (superficie), orientada hacia outDir. */
    public void strip(List<float[]> a, List<float[]> b, float[] outDir) {
        int n = Math.min(a.size(), b.size());
        for (int i = 0; i < n - 1; i++) quadDir(a.get(i), b.get(i), b.get(i + 1), a.get(i + 1), outDir);
    }
    /** Abanico convexo desde un punto sobre un contorno. */
    public void fan(float[] c, List<float[]> ring, boolean close, float[] outDir) {
        int n = ring.size();
        for (int i = 0; i < (close ? n : n - 1); i++) triDir(c, ring.get(i), ring.get((i + 1) % n), outDir);
    }

    // ---------------- icosfera irregular ----------------
    private static float[][] icoV; private static int[][] icoF;
    private static synchronized void ico() {
        if (icoV != null) return;
        float p = (1f + (float) Math.sqrt(5)) / 2f;
        float[][] v0 = {{-1, p, 0}, {1, p, 0}, {-1, -p, 0}, {1, -p, 0}, {0, -1, p}, {0, 1, p}, {0, -1, -p}, {0, 1, -p}, {p, 0, -1}, {p, 0, 1}, {-p, 0, -1}, {-p, 0, 1}};
        int[][] f0 = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8}, {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
        List<float[]> vs = new java.util.ArrayList<float[]>(); for (float[] v : v0) vs.add(nrm(v));
        java.util.HashMap<Long, Integer> mid = new java.util.HashMap<Long, Integer>(); List<int[]> fs = new java.util.ArrayList<int[]>();
        for (int[] f : f0) {
            int[] mm = new int[3];
            for (int e = 0; e < 3; e++) {
                int a = f[e], b = f[(e + 1) % 3]; long key = a < b ? ((long) a << 32) | b : ((long) b << 32) | a; Integer id = mid.get(key);
                if (id == null) { float[] A = vs.get(a), B = vs.get(b); vs.add(nrm(new float[]{A[0] + B[0], A[1] + B[1], A[2] + B[2]})); id = vs.size() - 1; mid.put(key, id); }
                mm[e] = id;
            }
            fs.add(new int[]{f[0], mm[0], mm[2]}); fs.add(new int[]{f[1], mm[1], mm[0]}); fs.add(new int[]{f[2], mm[2], mm[1]}); fs.add(new int[]{mm[0], mm[1], mm[2]});
        }
        icoV = vs.toArray(new float[0][]); icoF = fs.toArray(new int[0][]);
    }
    /** Elipsoide irregular (80 triangulos). rough=ruido radial; flat=caras planas (aspecto tallado). */
    public void blob(float cx, float cy, float cz, float rx, float ry, float rz, float rough, int seed, boolean flat) {
        ico(); float[][] v = new float[icoV.length][]; float[][] n = new float[icoV.length][];
        for (int i = 0; i < icoV.length; i++) {
            float[] d = icoV[i]; float k = 1f + rough * (U.vnoise(d[0] * 2.3f + seed * 0.17f, d[1] * 2.3f + d[2] * 1.9f, seed) - 0.5f) * 2f;
            v[i] = new float[]{cx + d[0] * rx * k, cy + d[1] * ry * k, cz + d[2] * rz * k};
            n[i] = nrm(new float[]{d[0] / Math.max(rx, 1e-4f), d[1] / Math.max(ry, 1e-4f), d[2] / Math.max(rz, 1e-4f)});
        }
        float[] ref = {cx, cy, cz};
        for (int[] f : icoF) { if (flat) triOut(v[f[0]], v[f[1]], v[f[2]], ref); else triS(v[f[0]], v[f[1]], v[f[2]], n[f[0]], n[f[1]], n[f[2]]); }
    }
}
