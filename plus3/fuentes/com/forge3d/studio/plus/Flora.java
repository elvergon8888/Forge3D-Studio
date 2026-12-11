package com.forge3d.studio.plus;

import com.forge3d.studio.engine.Mesh;
import com.forge3d.studio.engine.SceneObject;
import com.forge3d.studio.mcp.AppModel;
import com.forge3d.studio.mcp.Args;
import com.forge3d.studio.mcp.Tk;
import com.forge3d.studio.mcp.ToolError;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Vegetacion y rocas procedurales dispersadas sobre un terreno o plano, fusionadas en pocas mallas. */
public final class Flora {
    private Flora() {}
    public static final String[] TIPOS = {"conifera", "frondoso", "palmera", "arbusto", "roca", "hierba", "arbol_roble", "arbol_pino", "arbol_abedul", "arbol_sauce", "arbol_cerezo", "arbol_seco", "hierba_alta", "helecho", "maleza"};

    /** Transformacion: M = R(yaw)*R(tilt) * S, + traslacion. */
    static final class X {
        float[] r = new float[9]; float tx, ty, tz, sx = 1, sy = 1, sz = 1;
        void set(float yaw, float tiltX, float tiltZ, float sx, float sy, float sz, float tx, float ty, float tz) {
            float cy = (float) Math.cos(yaw), sy_ = (float) Math.sin(yaw), cx = (float) Math.cos(tiltX), sxn = (float) Math.sin(tiltX), cz = (float) Math.cos(tiltZ), szn = (float) Math.sin(tiltZ);
            // Rx * Rz
            float[] a = {cz, -szn, 0, cx * szn, cx * cz, -sxn, sxn * szn, sxn * cz, cx};
            // Ry * a
            r[0] = cy * a[0] + sy_ * a[6]; r[1] = cy * a[1] + sy_ * a[7]; r[2] = cy * a[2] + sy_ * a[8];
            r[3] = a[3]; r[4] = a[4]; r[5] = a[5];
            r[6] = -sy_ * a[0] + cy * a[6]; r[7] = -sy_ * a[1] + cy * a[7]; r[8] = -sy_ * a[2] + cy * a[8];
            this.sx = sx; this.sy = sy; this.sz = sz; this.tx = tx; this.ty = ty; this.tz = tz;
        }
        void pos(float x, float y, float z, float[] o) {
            x *= sx; y *= sy; z *= sz;
            o[0] = r[0] * x + r[1] * y + r[2] * z + tx; o[1] = r[3] * x + r[4] * y + r[5] * z + ty; o[2] = r[6] * x + r[7] * y + r[8] * z + tz;
        }
        void nrm(float x, float y, float z, float[] o) {
            x /= sx; y /= sy; z /= sz;
            float a = r[0] * x + r[1] * y + r[2] * z, b = r[3] * x + r[4] * y + r[5] * z, c = r[6] * x + r[7] * y + r[8] * z;
            float l = (float) Math.sqrt(a * a + b * b + c * c); if (l < 1e-9f) l = 1f; o[0] = a / l; o[1] = b / l; o[2] = c / l;
        }
    }

    private static final float[] pa = new float[3], pb = new float[3], pc = new float[3], na = new float[3], nb = new float[3], nc = new float[3];
    /** Triangulo suave con normales dadas (en espacio local). */
    static void smoothTri(Mesh m, X t, float[] a, float[] b, float[] c, float[] A, float[] B, float[] C) {
        t.pos(a[0], a[1], a[2], pa); t.pos(b[0], b[1], b[2], pb); t.pos(c[0], c[1], c[2], pc);
        t.nrm(A[0], A[1], A[2], na); t.nrm(B[0], B[1], B[2], nb); t.nrm(C[0], C[1], C[2], nc);
        float gx = (pb[1] - pa[1]) * (pc[2] - pa[2]) - (pb[2] - pa[2]) * (pc[1] - pa[1]), gy = (pb[2] - pa[2]) * (pc[0] - pa[0]) - (pb[0] - pa[0]) * (pc[2] - pa[2]), gz = (pb[0] - pa[0]) * (pc[1] - pa[1]) - (pb[1] - pa[1]) * (pc[0] - pa[0]);
        if (gx * (na[0] + nb[0] + nc[0]) + gy * (na[1] + nb[1] + nc[1]) + gz * (na[2] + nb[2] + nc[2]) < 0f) {
            m.addTriangleSmooth(pa[0], pa[1], pa[2], na[0], na[1], na[2], pc[0], pc[1], pc[2], nc[0], nc[1], nc[2], pb[0], pb[1], pb[2], nb[0], nb[1], nb[2]); return;
        }
        m.addTriangleSmooth(pa[0], pa[1], pa[2], na[0], na[1], na[2], pb[0], pb[1], pb[2], nb[0], nb[1], nb[2], pc[0], pc[1], pc[2], nc[0], nc[1], nc[2]);
    }
    /** Triangulo plano orientado hacia fuera de 'center' (local). */
    static void flatTri(Mesh m, X t, float[] a, float[] b, float[] c, float cx, float cy, float cz) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        float mx = (a[0] + b[0] + c[0]) / 3f - cx, my = (a[1] + b[1] + c[1]) / 3f - cy, mz = (a[2] + b[2] + c[2]) / 3f - cz;
        float[] n = {nx, ny, nz};
        if (nx * mx + ny * my + nz * mz < 0f) { n[0] = -nx; n[1] = -ny; n[2] = -nz; float[] tmp = b; b = c; c = tmp; }
        float l = (float) Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]); if (l < 1e-12f) return;
        n[0] /= l; n[1] /= l; n[2] /= l;
        smoothTri(m, t, a, b, c, n, n, n);
    }

    // ---------------- icosfera ----------------
    private static float[][] icoV; private static int[][] icoF;
    private static void ico() {
        if (icoV != null) return;
        float p = (1f + (float) Math.sqrt(5)) / 2f;
        float[][] v0 = {{-1, p, 0}, {1, p, 0}, {-1, -p, 0}, {1, -p, 0}, {0, -1, p}, {0, 1, p}, {0, -1, -p}, {0, 1, -p}, {p, 0, -1}, {p, 0, 1}, {-p, 0, -1}, {-p, 0, 1}};
        int[][] f0 = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8}, {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
        List<float[]> vs = new ArrayList<float[]>(); for (float[] v : v0) vs.add(U.norm3(v[0], v[1], v[2]));
        HashMap<Long, Integer> mid = new HashMap<Long, Integer>(); List<int[]> fs = new ArrayList<int[]>();
        for (int[] f : f0) {
            int[] m = new int[3];
            for (int e = 0; e < 3; e++) {
                int a = f[e], b = f[(e + 1) % 3]; long key = a < b ? ((long) a << 32) | b : ((long) b << 32) | a;
                Integer id = mid.get(key);
                if (id == null) { float[] A = vs.get(a), B = vs.get(b); vs.add(U.norm3(A[0] + B[0], A[1] + B[1], A[2] + B[2])); id = vs.size() - 1; mid.put(key, id); }
                m[e] = id;
            }
            fs.add(new int[]{f[0], m[0], m[2]}); fs.add(new int[]{f[1], m[1], m[0]}); fs.add(new int[]{f[2], m[2], m[1]}); fs.add(new int[]{m[0], m[1], m[2]});
        }
        icoV = vs.toArray(new float[0][]); icoF = fs.toArray(new int[0][]);
    }
    /** Icosfera irregular: radios (rx,ry,rz), ruido 'rough', centro local (0,cy,0). flat=true => caras planas. */
    private static void blob(Mesh m, X t, float cy, float rx, float ry, float rz, float rough, int seed, boolean flat) {
        ico();
        float[][] v = new float[icoV.length][]; float[][] n = new float[icoV.length][];
        for (int i = 0; i < icoV.length; i++) {
            float[] d = icoV[i];
            float k = 1f + rough * (U.vnoise(d[0] * 2.3f + seed * 0.17f, d[1] * 2.3f + d[2] * 1.9f, seed) - 0.5f) * 2f;
            v[i] = new float[]{d[0] * rx * k, cy + d[1] * ry * k, d[2] * rz * k};
            n[i] = U.norm3(d[0] / Math.max(rx, 1e-4f), d[1] / Math.max(ry, 1e-4f), d[2] / Math.max(rz, 1e-4f));
        }
        for (int[] f : icoF) {
            if (flat) flatTri(m, t, v[f[0]], v[f[1]], v[f[2]], 0, cy, 0);
            else smoothTri(m, t, v[f[0]], v[f[1]], v[f[2]], n[f[0]], n[f[1]], n[f[2]]);
        }
    }
    /** Tronco troncoconico con lados. */
    private static void frustum(Mesh m, X t, float y0, float y1, float r0, float r1, int sides, float lean0x, float lean0z, float lean1x, float lean1z) {
        for (int i = 0; i < sides; i++) {
            float a0 = (float) (i * 2 * Math.PI / sides), a1 = (float) ((i + 1) * 2 * Math.PI / sides);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float[] p00 = {lean0x + c0 * r0, y0, lean0z + s0 * r0}, p01 = {lean0x + c1 * r0, y0, lean0z + s1 * r0};
            float[] p10 = {lean1x + c0 * r1, y1, lean1z + s0 * r1}, p11 = {lean1x + c1 * r1, y1, lean1z + s1 * r1};
            float[] n0 = {c0, 0.15f, s0}, n1 = {c1, 0.15f, s1};
            smoothTri(m, t, p00, p10, p01, n0, n0, n1); smoothTri(m, t, p01, p10, p11, n1, n0, n1);
        }
    }
    private static void cone(Mesh m, X t, float y0, float h, float r, int sides, float jitter, int seed) {
        float[] tip = {0, y0 + h, 0};
        for (int i = 0; i < sides; i++) {
            float j0 = 1f + jitter * (U.hash01(i, seed, 3) - 0.5f), j1 = 1f + jitter * (U.hash01((i + 1) % sides, seed, 3) - 0.5f);
            float a0 = (float) (i * 2 * Math.PI / sides), a1 = (float) ((i + 1) * 2 * Math.PI / sides);
            float[] b0 = {(float) Math.cos(a0) * r * j0, y0, (float) Math.sin(a0) * r * j0}, b1 = {(float) Math.cos(a1) * r * j1, y0, (float) Math.sin(a1) * r * j1};
            flatTri(m, t, b0, tip, b1, 0, y0 + h * 0.3f, 0);
            float[] ctr = {0, y0, 0}; flatTri(m, t, b1, b0, ctr, 0, y0 + h * 0.3f, 0);
        }
    }

    // ---------------- especies ----------------
    private static int emit(String tipo, Mesh trunk, Mesh leaf, X t, Random rnd, int seed) {
        int s0 = (trunk != null ? trunk.getTriangleCount() : 0) + leaf.getTriangleCount();
        if (tipo.equals("conifera")) {
            frustum(trunk, t, 0f, 0.5f, 0.045f, 0.03f, 6, 0, 0, 0, 0);
            for (int i = 0; i < 4; i++) cone(leaf, t, 0.14f + i * 0.2f, 0.38f, 0.30f * (1f - i * 0.2f), 7, 0.25f, seed + i);
        } else if (tipo.equals("frondoso")) {
            float lx = (rnd.nextFloat() - 0.5f) * 0.06f;
            frustum(trunk, t, 0f, 0.45f, 0.055f, 0.035f, 6, 0, 0, lx, 0);
            blob(leaf, t, 0.62f, 0.30f, 0.26f, 0.30f, 0.28f, seed, true);
            blob(leaf, t, 0.80f, 0.20f, 0.18f, 0.20f, 0.3f, seed + 9, true);
        } else if (tipo.equals("palmera")) {
            float lean = (rnd.nextFloat() - 0.5f) * 0.18f; int seg = 6; float px = 0;
            for (int i = 0; i < seg; i++) { float y0 = i / (float) seg * 0.78f, y1 = (i + 1) / (float) seg * 0.78f; float x0 = lean * (float) Math.pow(i / (float) seg, 2), x1 = lean * (float) Math.pow((i + 1) / (float) seg, 2); frustum(trunk, t, y0, y1, 0.035f - i * 0.002f, 0.035f - (i + 1) * 0.002f, 5, x0, 0, x1, 0); px = x1; }
            for (int f = 0; f < 8; f++) {
                float ang = (float) (f * 2 * Math.PI / 8) + rnd.nextFloat() * 0.3f; float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
                float[] prev = {px, 0.78f, 0}; float[] prevW = {0, 0, 0};
                for (int s = 1; s <= 3; s++) {
                    float d = s * 0.14f, drop = (s * s) * 0.018f - (s == 1 ? 0.01f : 0f);
                    float[] cur = {px + ca * d, 0.78f + 0.08f - drop, sa * d}; float w = 0.05f * (1f - s * 0.25f);
                    float[] L0 = {prev[0] - sa * (s == 1 ? 0.012f : w * 1.4f), prev[1], prev[2] + ca * (s == 1 ? 0.012f : w * 1.4f)}, R0 = {prev[0] + sa * (s == 1 ? 0.012f : w * 1.4f), prev[1], prev[2] - ca * (s == 1 ? 0.012f : w * 1.4f)};
                    float[] L1 = {cur[0] - sa * w, cur[1], cur[2] + ca * w}, R1 = {cur[0] + sa * w, cur[1], cur[2] - ca * w};
                    float[] up = {0, 1, 0};
                    smoothTri(leaf, t, L0, R0, L1, up, up, up); smoothTri(leaf, t, R0, R1, L1, up, up, up);
                    smoothTri(leaf, t, L0, L1, R0, new float[]{0, -1, 0}, new float[]{0, -1, 0}, new float[]{0, -1, 0});
                    prev = cur;
                }
            }
        } else if (tipo.equals("arbusto")) {
            blob(leaf, t, 0.35f, 0.5f, 0.38f, 0.5f, 0.3f, seed, true); blob(leaf, t, 0.3f, 0.32f, 0.28f, 0.32f, 0.3f, seed + 5, true);
        } else if (tipo.equals("roca")) {
            blob(leaf, t, 0.2f, 0.5f, 0.33f, 0.45f, 0.35f, seed, true);
        } else { // hierba
            int blades = 6;
            for (int b = 0; b < blades; b++) {
                float ang = rnd.nextFloat() * 6.2832f, off = 0.05f * rnd.nextFloat(), h = 0.7f + 0.5f * rnd.nextFloat(), lean = 0.18f + 0.2f * rnd.nextFloat();
                float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang), w = 0.035f;
                float[] a = {ca * off - sa * w, 0, sa * off + ca * w}, c = {ca * off + sa * w, 0, sa * off - ca * w}, tip = {ca * (off + lean), h, sa * (off + lean)};
                float[] mid1 = {ca * (off + lean * 0.35f) - sa * w * 0.6f, h * 0.5f, sa * (off + lean * 0.35f) + ca * w * 0.6f}, mid2 = {ca * (off + lean * 0.35f) + sa * w * 0.6f, h * 0.5f, sa * (off + lean * 0.35f) - ca * w * 0.6f};
                float[] up = {0, 1, 0};
                smoothTri(leaf, t, a, mid1, c, up, up, up); smoothTri(leaf, t, c, mid1, mid2, up, up, up); smoothTri(leaf, t, mid1, tip, mid2, up, up, up);
            }
        }
        return (trunk != null ? trunk.getTriangleCount() : 0) + leaf.getTriangleCount() - s0;
    }
    private static int trisPer(String tipo) {
        if (tipo.equals("conifera")) return 12 + 4 * 14; if (tipo.equals("frondoso")) return 12 + 160; if (tipo.equals("palmera")) return 60 + 8 * 9;
        if (tipo.equals("arbusto")) return 160; if (tipo.equals("roca")) return 80; return 18;
    }
    private static float defH(String tipo) {
        if (tipo.equals("conifera")) return 7f; if (tipo.equals("frondoso")) return 6f; if (tipo.equals("palmera")) return 7f; if (tipo.equals("arbusto")) return 1.2f; if (tipo.equals("roca")) return 1.0f; return 0.5f;
    }

    static boolean legacy(String t) { for (String k : new String[]{"conifera", "frondoso", "palmera", "arbusto", "roca", "hierba"}) if (k.equals(t)) return true; return false; }
    static boolean hasTrunk(String t) { return t.equals("conifera") || t.equals("frondoso") || t.equals("palmera") || t.startsWith("arbol_"); }
    static int emitAny(String tipo, int q, Mesh trunk, Mesh leaf, X xf, Random rnd, int seed) {
        if (legacy(tipo)) return emit(tipo, trunk, leaf, xf, rnd, seed);
        return Organic.emit(tipo, q, trunk, leaf, xf, rnd, seed);
    }
    static float defHAny(String t) {
        if (legacy(t)) return defH(t);
        if (t.equals("arbol_roble")) return 9f; if (t.equals("arbol_pino")) return 12f; if (t.equals("arbol_abedul")) return 8f; if (t.equals("arbol_sauce")) return 7f; if (t.equals("arbol_cerezo")) return 5f; if (t.equals("arbol_seco")) return 6f;
        if (t.equals("hierba_alta")) return 0.9f; if (t.equals("helecho")) return 0.9f; return 0.8f;
    }
    static int measure(String tipo, int q) {
        try { X x = new X(); x.set(0, 0, 0, 1, 1, 1, 0, 0, 0); Mesh tr = new Mesh(), lf = new Mesh(); emitAny(tipo, q, hasTrunk(tipo) ? tr : null, lf, x, new Random(5), 3); return Math.max(8, tr.getTriangleCount() + lf.getTriangleCount()); }
        catch (Throwable t) { return 200; }
    }
    static String farOf(String t) {
        if (t.equals("arbol_pino") || t.equals("conifera")) return "conifera"; if (t.startsWith("arbol_")) return "frondoso"; if (t.equals("helecho") || t.equals("maleza")) return "arbusto"; if (t.equals("hierba_alta")) return null; return t;
    }
    private static final class Pl { float x, y, z, yaw, tx, tz, H, wide; int v; }

    private static JSONArray emitSet(String tipo, int q, List<Pl> pls, int variantes, JSONObject a, String nombre, String hexLeaf, String hexTrunk, long seedL, boolean far, JSONArray idsOut) throws Exception {
        Mesh[] leaf = new Mesh[variantes], trunk = new Mesh[variantes]; Random rnd = new Random(seedL * 7727L + (far ? 99 : 13)); X xf = new X(); int n = 0;
        for (int i = 0; i < variantes; i++) { leaf[i] = new Mesh(); trunk[i] = hasTrunk(tipo) ? new Mesh() : null; }
        for (Pl p : pls) {
            float yb = p.y - (tipo.equals("roca") ? p.H * 0.05f : 0f);
            xf.set(p.yaw, p.tx, p.tz, p.H * p.wide, p.H, p.H * p.wide, p.x, yb, p.z);
            emitAny(tipo, q, trunk[p.v], leaf[p.v], xf, rnd, (int) seedL * 31 + n); n++;
        }
        for (int i = 0; i < variantes; i++) {
            float[] base = U.hexToSrgb(hexLeaf); float k = variantes == 1 ? 1f : (0.85f + 0.15f * i);
            String hx = variantes == 1 ? hexLeaf : U.hex(new float[]{base[0] * k, base[1] * (1.02f - 0.04f * i), base[2] * k});
            String sfx = far ? "_lejos" : "";
            if (leaf[i].getTriangleCount() > 0) {
                JSONObject args = new JSONObject().put("nombre", nombre + sfx + (variantes > 1 ? "_" + (i + 1) : "")).put("color", hx).put("rugosidad", tipo.equals("roca") ? 0.95 : 0.85).put("metalico", 0.0);
                JSONObject r = Tk.INSTANCE.addNew(leaf[i], tipo.equals("roca") ? "rocas" : (tipo.startsWith("hierba") ? "hierba" : "follaje"), "generado", null, new Args(args), "vegetacion_dispersar", null); idsOut.put(r.optString("id"));
            }
            if (trunk[i] != null && trunk[i].getTriangleCount() > 0) {
                JSONObject args = new JSONObject().put("nombre", nombre + "_troncos" + sfx + (variantes > 1 ? "_" + (i + 1) : "")).put("color", hexTrunk).put("rugosidad", 0.9).put("metalico", 0.0);
                JSONObject r = Tk.INSTANCE.addNew(trunk[i], "troncos", "generado", null, new Args(args), "vegetacion_dispersar", null); idsOut.put(r.optString("id"));
            }
        }
        return idsOut;
    }

    public static JSONObject scatter(JSONObject a) throws Exception {
        String tipo = U.strOr(a, "conifera", "tipo");
        boolean ok = false; for (String t : TIPOS) if (t.equals(tipo)) ok = true;
        if (!ok) throw new ToolError("Tipo desconocido: " + tipo, "Tipos: " + ToolsPlus.join(TIPOS));
        int want = Math.max(1, Math.min(20000, U.integer(a, 100, "cantidad")));
        int quality = Math.max(0, Math.min(2, U.integer(a, want > 150 ? 0 : 1, "calidad")));
        int budget = Math.max(1000, Math.min(600000, U.integer(a, 250000, "max_triangulos")));
        int per = measure(tipo, quality); int cap = budget / per; boolean capped = false; if (want > cap) { want = Math.max(1, cap); capped = true; }
        long seedL = U.integer(a, 1, "semilla"); Random rnd = new Random(seedL * 7727L + 13);
        float dh = defHAny(tipo);
        float hmin = U.num(a, dh * 0.75f, "altura_min", "escala_min_m"), hmax = Math.max(hmin, U.num(a, dh * 1.25f, "altura_max", "escala_max_m"));
        float sepa = Math.max(0f, U.num(a, tipo.startsWith("hierba") ? 0.15f : dh * 0.35f, "separacion"));
        float slopeMax = U.num(a, tipo.equals("roca") ? 80f : 35f, "pendiente_max");
        float cluster = U.clamp(U.num(a, 0f, "agrupamiento"), 0f, 1f);
        Float yMin = U.num(a, "altitud_min"), yMax = U.num(a, "altitud_max");
        float yBase = U.num(a, 0f, "y_base"); String tid = U.str(a, "terreno_id"); float lodD = U.num(a, 0f, "lod_distancia");
        JSONArray near = U.arr(a, "junto_a"); float nearD = U.num(a, 1.5f, "distancia");

        synchronized (AppModel.INSTANCE.getLock()) {
            SceneObject tobj = null; Terrain.Field tf = null;
            if (tid != null) { tf = Terrain.get(tid); tobj = AppModel.INSTANCE.getScene().byId(tid); if (tf == null || tobj == null) throw new ToolError("'" + tid + "' no es un terreno creado con terreno_crear", null); }
            List<float[]> boxes = new ArrayList<float[]>();
            if (near != null) for (int i = 0; i < near.length(); i++) { SceneObject o = AppModel.INSTANCE.getScene().byId(String.valueOf(near.opt(i))); if (o != null) { float[] bb = new float[6]; o.worldBounds(bb); boxes.add(bb); } }
            if (near != null && boxes.isEmpty()) throw new ToolError("Ninguno de los objetos de 'junto_a' existe", null);
            float x0, z0, x1, z1; boolean circle = false; float ccx = 0, ccz = 0, crad = 0; JSONObject ar = U.obj(a, "area");
            if (ar != null && U.vec(ar, 4, "rect") != null) { float[] r = U.vec(ar, 4, "rect"); x0 = Math.min(r[0], r[2]); x1 = Math.max(r[0], r[2]); z0 = Math.min(r[1], r[3]); z1 = Math.max(r[1], r[3]); }
            else if (ar != null && U.vec(ar, 2, "centro") != null && U.num(ar, "radio") != null) { float[] c = U.vec(ar, 2, "centro"); crad = U.num(ar, 10f, "radio"); circle = true; ccx = c[0]; ccz = c[1]; x0 = ccx - crad; x1 = ccx + crad; z0 = ccz - crad; z1 = ccz + crad; }
            else if (!boxes.isEmpty()) { x0 = 1e9f; z0 = 1e9f; x1 = -1e9f; z1 = -1e9f; for (float[] b : boxes) { x0 = Math.min(x0, b[0] - nearD); z0 = Math.min(z0, b[2] - nearD); x1 = Math.max(x1, b[3] + nearD); z1 = Math.max(z1, b[5] + nearD); } }
            else if (tobj != null) { float[] p = tobj.getPosition(), s = tobj.getScale(); x0 = p[0] - tf.sx * 0.5f * s[0]; x1 = p[0] + tf.sx * 0.5f * s[0]; z0 = p[2] - tf.sz * 0.5f * s[2]; z1 = p[2] + tf.sz * 0.5f * s[2]; }
            else { x0 = -25; x1 = 25; z0 = -25; z1 = 25; }

            int variantes = Math.max(1, Math.min(3, U.integer(a, 1, "variantes_color")));
            float cell = Math.max(0.05f, sepa); HashMap<Long, List<float[]>> grid = new HashMap<Long, List<float[]>>(); List<Pl> pls = new ArrayList<Pl>(); int tries = 0, maxTries = want * 30;
            while (pls.size() < want && tries < maxTries) {
                tries++;
                float x = x0 + rnd.nextFloat() * (x1 - x0), z = z0 + rnd.nextFloat() * (z1 - z0);
                if (circle) { float dx = x - ccx, dz = z - ccz; if (dx * dx + dz * dz > crad * crad) continue; }
                if (!boxes.isEmpty()) { boolean good = false; for (float[] b : boxes) { float ddx = Math.max(Math.max(b[0] - x, 0f), x - b[3]), ddz = Math.max(Math.max(b[2] - z, 0f), z - b[5]); float dd = (float) Math.sqrt(ddx * ddx + ddz * ddz); boolean inside = x > b[0] && x < b[3] && z > b[2] && z < b[5]; if (!inside && dd <= nearD) { good = true; break; } } if (!good) continue; }
                float y = yBase, nyv = 1f;
                if (tobj != null) { float[] q = Terrain.worldQuery(tobj, tf, x, z); if (q == null) continue; y = q[0]; nyv = q[2]; if (Math.toDegrees(Math.acos(U.clamp(nyv, -1f, 1f))) > slopeMax) continue; if (yMin != null && y < yMin) continue; if (yMax != null && y > yMax) continue; }
                if (cluster > 0f) { float nz = U.fbm(x * 0.045f, z * 0.045f, 3, (int) seedL + 5); if (nz < 0.62f - cluster * 0.45f) continue; }
                if (sepa > 0f) {
                    int gx = (int) Math.floor(x / cell), gz = (int) Math.floor(z / cell); boolean bad = false;
                    for (int j = -1; j <= 1 && !bad; j++) for (int i = -1; i <= 1 && !bad; i++) { List<float[]> l = grid.get(((long) (gx + i) << 32) ^ ((gz + j) & 0xffffffffL)); if (l != null) for (float[] pt : l) { float dx = pt[0] - x, dz = pt[1] - z; if (dx * dx + dz * dz < sepa * sepa) { bad = true; break; } } }
                    if (bad) continue;
                    long key = ((long) gx << 32) ^ (gz & 0xffffffffL); List<float[]> l = grid.get(key); if (l == null) { l = new ArrayList<float[]>(); grid.put(key, l); } l.add(new float[]{x, z});
                }
                Pl p = new Pl(); p.x = x; p.y = y; p.z = z; p.H = hmin + rnd.nextFloat() * (hmax - hmin); p.wide = tipo.equals("roca") ? (0.7f + rnd.nextFloat() * 0.8f) : (0.85f + rnd.nextFloat() * 0.3f);
                float tilt = tipo.equals("roca") ? 0.35f : (tipo.startsWith("hierba") ? 0.12f : 0.04f); p.yaw = rnd.nextFloat() * 6.2832f; p.tx = (rnd.nextFloat() - 0.5f) * tilt * 2f; p.tz = (rnd.nextFloat() - 0.5f) * tilt * 2f; p.v = rnd.nextInt(variantes); pls.add(p);
            }
            if (pls.isEmpty()) throw new ToolError("No se pudo colocar ninguna instancia (filtros demasiado estrictos o área fuera del terreno)", "Relaja pendiente_max, altitud o área");
            String nombre = U.strOr(a, tipo, "nombre"); float[] cf = U.color(a, "color_follaje", "color");
            String defLeaf = tipo.equals("roca") ? "#7d776d" : (tipo.startsWith("hierba") ? "#6a9a3a" : (tipo.equals("helecho") ? "#3c7a2e" : (tipo.equals("arbusto") || tipo.equals("maleza") ? "#4a7a2e" : (tipo.equals("palmera") ? "#3f8a3a" : (tipo.equals("arbol_cerezo") ? "#e8a0b8" : (tipo.equals("arbol_abedul") ? "#7fae48" : (tipo.equals("arbol_sauce") ? "#6f9a44" : (tipo.equals("arbol_pino") || tipo.equals("conifera") ? "#2f5f35" : "#4f8a34"))))))));
            String hexLeaf = cf != null ? U.hex(cf) : defLeaf; float[] ct = U.color(a, "color_tronco"); String hexTrunk = ct != null ? U.hex(ct) : (tipo.equals("arbol_abedul") ? "#d8d2c4" : (tipo.equals("arbol_seco") ? "#4a4038" : "#5b4030"));
            JSONArray ids = new JSONArray(); emitSet(tipo, quality, pls, variantes, a, nombre, hexLeaf, hexTrunk, seedL, false, ids);
            JSONObject out = new JSONObject().put("tipo", tipo).put("instancias", pls.size()).put("triangulos_por_instancia", per).put("objetos", ids);
            if (lodD > 0f) {
                JSONArray far = new JSONArray(); String ft = farOf(tipo);
                if (ft != null) { emitSet(ft, 0, pls, variantes, a, nombre, hexLeaf, hexTrunk, seedL, true, far); }
                for (int i = 0; i < ids.length(); i++) Lod.set(ids.optString(i), 0f, lodD, 0.05f);
                for (int i = 0; i < far.length(); i++) Lod.set(far.optString(i), lodD, 1e9f, 0.05f);
                out.put("objetos_lejos", far).put("lod_distancia", lodD);
            }
            if (capped) out.put("aviso", "cantidad reducida por el presupuesto de triángulos (max_triangulos)");
            if (pls.size() < want) out.put("aviso2", "se colocaron menos instancias de las pedidas (separación/filtros)");
            return out;
        }
    }
}
