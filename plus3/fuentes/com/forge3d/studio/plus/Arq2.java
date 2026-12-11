package com.forge3d.studio.plus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Arquitectura gotica (2): boveda, contrafuerte, pinaculo, almenas, gargola, caracol, torre, tejado, chimenea, muro de sillares. */
public final class Arq2 {
    private Arq2() {}
    private static String stoneColor(JSONObject a) { float[] c = U.color(a, "color"); return c != null ? U.hex(c) : Arq.STONE; }
    private static float[] P(float x, float y, float z) { return new float[]{x, y, z}; }

    // =====================================================================
    //  BOVEDA DE CRUCERIA
    // =====================================================================
    private static float hv(float Lx, float Lz, float f, float y0, float x, float z) { return Math.max(Arq.archY(Lx, f, y0, x), Arq.archY(Lz, f, y0, z)); }
    public static JSONObject boveda(JSONObject a) throws Exception {
        float Lx = U.clamp(U.num(a, 4f, "largo_x"), 0.8f, 40f), Lz = U.clamp(U.num(a, 4f, "largo_z"), 0.8f, 40f), y0 = U.clamp(U.num(a, 3f, "arranque"), 0f, 60f), f = Arq.factorOf(U.str(a, "tipo"), U.num(a, 1.0f, "factor"));
        int bx = Math.max(1, Math.min(5, U.integer(a, 1, "bahias_x"))), bz = Math.max(1, Math.min(5, U.integer(a, 1, "bahias_z")));
        float te = U.clamp(U.num(a, 0.22f, "espesor"), 0.03f, 2f), rw = U.num(a, 0.2f, "ancho_nervio"), rh = U.num(a, 0.22f, "alto_nervio");
        int N = Math.max(4, Math.min(24, U.integer(a, 12, "resolucion"))); boolean nerv = U.bool(a, true, "nervios"), terc = U.bool(a, false, "tercerones");
        MB web = new MB(Arq.yaw(a)); float e = 0.01f;
        for (int bi = 0; bi < bx; bi++) for (int bj = 0; bj < bz; bj++) {
            float ox = (bi - (bx - 1) / 2f) * Lx, oz = (bj - (bz - 1) / 2f) * Lz;
            for (int gi = 0; gi < N; gi++) for (int gj = 0; gj < N; gj++) {
                float[] xs = {-Lx / 2 + Lx * gi / N, -Lx / 2 + Lx * (gi + 1) / N}, zs = {-Lz / 2 + Lz * gj / N, -Lz / 2 + Lz * (gj + 1) / N};
                float[][] p = new float[4][], nb = new float[4][], nt = new float[4][];
                int[][] c = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                for (int k = 0; k < 4; k++) {
                    float x = xs[c[k][0]], z = zs[c[k][1]]; float h = hv(Lx, Lz, f, y0, x, z);
                    float hx = (hv(Lx, Lz, f, y0, Math.min(Lx / 2, x + e), z) - hv(Lx, Lz, f, y0, Math.max(-Lx / 2, x - e), z)) / (2 * e), hz = (hv(Lx, Lz, f, y0, x, Math.min(Lz / 2, z + e)) - hv(Lx, Lz, f, y0, x, Math.max(-Lz / 2, z - e))) / (2 * e);
                    p[k] = P(ox + x, h, oz + z); nb[k] = MB.nrm(P(hx, -1f, hz)); nt[k] = MB.nrm(P(-hx, 1f, -hz));
                }
                web.triS(p[0], p[1], p[2], nb[0], nb[1], nb[2]); web.triS(p[0], p[2], p[3], nb[0], nb[2], nb[3]);
                float[][] q = new float[4][]; for (int k = 0; k < 4; k++) q[k] = P(p[k][0], p[k][1] + te, p[k][2]);
                web.triS(q[0], q[1], q[2], nt[0], nt[1], nt[2]); web.triS(q[0], q[2], q[3], nt[0], nt[2], nt[3]);
                // cantos exteriores
                if (bi == 0 && gi == 0) { web.quadDir(p[0], q[0], q[3], p[3], P(-1, 0, 0)); }
                if (bi == bx - 1 && gi == N - 1) { web.quadDir(p[1], q[1], q[2], p[2], P(1, 0, 0)); }
                if (bj == 0 && gj == 0) { web.quadDir(p[0], q[0], q[1], p[1], P(0, 0, -1)); }
                if (bj == bz - 1 && gj == N - 1) { web.quadDir(p[3], q[3], q[2], p[2], P(0, 0, 1)); }
            }
            if (nerv) {
                int M = 4 * N; List<float[]> d1 = new ArrayList<float[]>(), d2 = new ArrayList<float[]>();
                for (int i = 0; i <= M; i++) { float s = i / (float) M; float x = -Lx / 2 + Lx * s, z = -Lz / 2 + Lz * s, z2 = Lz / 2 - Lz * s; d1.add(P(ox + x, hv(Lx, Lz, f, y0, x, z) - rh * 0.5f, oz + z)); d2.add(P(ox + x, hv(Lx, Lz, f, y0, x, z2) - rh * 0.5f, oz + z2)); }
                web.sweepRect(d1, rw, rh, P(0, 1, 0), true); web.sweepRect(d2, rw, rh, P(0, 1, 0), true);
                for (int s = 0; s < 2; s++) { // arcos formeros / perpiaños
                    List<float[]> ex = new ArrayList<float[]>(), ez = new ArrayList<float[]>();
                    for (int i = 0; i <= M; i++) { float u = -Lz / 2 + Lz * i / (float) M, v = -Lx / 2 + Lx * i / (float) M; float xe = s == 0 ? -Lx / 2 : Lx / 2, ze = s == 0 ? -Lz / 2 : Lz / 2;
                        ex.add(P(ox + xe, hv(Lx, Lz, f, y0, xe, u) - rh * 0.5f, oz + u)); ez.add(P(ox + v, hv(Lx, Lz, f, y0, v, ze) - rh * 0.5f, oz + ze)); }
                    web.sweepRect(ex, rw * 1.2f, rh * 1.2f, P(0, 1, 0), true); web.sweepRect(ez, rw * 1.2f, rh * 1.2f, P(0, 1, 0), true);
                }
                if (terc) { List<float[]> t1 = new ArrayList<float[]>(), t2 = new ArrayList<float[]>(); for (int i = 0; i <= M; i++) { float u = -Lz / 2 + Lz * i / (float) M, v = -Lx / 2 + Lx * i / (float) M; t1.add(P(ox, hv(Lx, Lz, f, y0, 0, u) - rh * 0.5f, oz + u)); t2.add(P(ox + v, hv(Lx, Lz, f, y0, v, 0) - rh * 0.5f, oz)); } web.sweepRect(t1, rw * 0.8f, rh * 0.8f, P(0, 1, 0), true); web.sweepRect(t2, rw * 0.8f, rh * 0.8f, P(0, 1, 0), true); }
                float hc = hv(Lx, Lz, f, y0, 0, 0) - rh; web.blob(ox, hc, oz, rw * 1.5f, rw * 0.9f, rw * 1.5f, 0.1f, 5, true); // clave
            }
        }
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(web, a, "boveda", stoneColor(a), 0.9, 0.0, null, null));
        return Arq.done("boveda_cruceria", ids, web.tris(), a, new JSONObject().put("altura_clave", hv(Lx, Lz, f, y0, 0, 0)).put("nota", "cara inferior hacia -Y; colócala sobre las columnas a la altura de arranque"));
    }

    // =====================================================================
    //  PINACULO
    // =====================================================================
    static void pinnacle(MB mb, float cx, float y0, float cz, float base, float H, boolean crockets, Random rnd) {
        float rb = base * 0.7071f;
        float[][] prof = {{rb, y0}, {rb * 0.92f, y0 + H * 0.34f}, {rb * 1.12f, y0 + H * 0.36f}, {rb * 1.12f, y0 + H * 0.4f}, {rb * 0.84f, y0 + H * 0.42f}, {rb * 0.04f, y0 + H * 0.93f}};
        mb.lathe(prof, 4, true, 45f, cx, cz);
        mb.blob(cx, y0 + H * 0.95f, cz, base * 0.12f, base * 0.16f, base * 0.12f, 0.1f, 2, true);
        if (crockets) for (int k = 0; k < 4; k++) {
            double ang = Math.PI / 4 + k * Math.PI / 2; float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
            for (int j = 0; j < 5; j++) { float t = 0.46f + j * 0.095f; float r = rb * 0.84f * (1f - (t - 0.42f) / 0.51f) * 1.0f; float yy = y0 + H * t;
                mb.box(cx + ca * (r + base * 0.05f), yy, cz + sa * (r + base * 0.05f), base * 0.11f, base * 0.14f, base * 0.11f, (float) Math.toDegrees(ang), 0.2f, rnd); }
        }
    }
    public static JSONObject pinaculo(JSONObject a) throws Exception {
        float base = U.clamp(U.num(a, 0.8f, "base"), 0.1f, 8f), H = U.clamp(U.num(a, 4f, "alto"), 0.3f, 40f); int n = Math.max(1, Math.min(40, U.integer(a, 1, "cantidad"))); float sep = U.num(a, base * 2.5f, "separacion");
        MB mb = new MB(Arq.yaw(a)); Random rnd = new Random(U.integer(a, 1, "semilla") * 7L);
        for (int i = 0; i < n; i++) pinnacle(mb, (i - (n - 1) / 2f) * sep, 0, 0, base, H, U.bool(a, true, "crochets"), rnd);
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(mb, a, "pinaculo", stoneColor(a), 0.9, 0.0, null, null));
        return Arq.done("pinaculo", ids, mb.tris(), a, null);
    }

    // =====================================================================
    //  CONTRAFUERTE VOLANTE
    // =====================================================================
    public static JSONObject contrafuerte(JSONObject a) throws Exception {
        float Hm = U.num(a, 9f, "alto_muro"), D = U.clamp(U.num(a, 4f, "distancia"), 1f, 30f), Hp = U.num(a, 10f, "alto_pilar"), bw = U.num(a, 1.0f, "ancho"), pz = U.num(a, 1.3f, "profundidad_pilar");
        int k = Math.max(1, Math.min(14, U.integer(a, 1, "repetir"))); float sep = U.num(a, 5f, "separacion"), bulge = U.num(a, 0.7f, "curvatura"), tb = U.num(a, 0.45f, "grosor_arco");
        float yp = Hp * 0.72f, yw = Math.min(Hm * 0.88f, Hp * 0.95f) + (Hp * 0.1f);
        MB mb = new MB(Arq.yaw(a)); Random rnd = new Random(11);
        for (int i = 0; i < k; i++) {
            float z = (i - (k - 1) / 2f) * sep;
            mb.box(D, Hp * 0.18f, z, bw * 1.5f, Hp * 0.36f, pz * 1.25f); mb.box(D, Hp * 0.36f + Hp * 0.24f, z, bw * 1.2f, Hp * 0.48f, pz * 1.1f); mb.box(D, Hp * 0.84f + 0.0f, z, bw, Hp * 0.24f, pz);
            pinnacle(mb, D, Hp * 0.96f, z, bw * 0.8f, Math.max(1.5f, Hp * 0.28f), true, rnd);
            List<float[]> path = new ArrayList<float[]>(); int M = 14; float x0 = D - bw / 2f;
            for (int s = 0; s <= M; s++) { float u = s / (float) M; path.add(P(x0 * (1 - u), yp + (yw - yp) * u + bulge * (float) Math.sin(Math.PI * u), z)); }
            mb.sweepRect(path, tb, pz * 0.5f, P(0, 0, 1), true);
            // apoyo bajo el arco (cuña) contra el muro
            mb.box(0.12f, yw - 0.1f, z, 0.5f, 0.7f, pz * 0.55f);
        }
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(mb, a, "contrafuerte", stoneColor(a), 0.9, 0.0, null, null));
        return Arq.done("contrafuerte_volante", ids, mb.tris(), a, new JSONObject().put("nota", "el muro es el plano x=0; el pilar queda en x=distancia (hacia +X local)"));
    }

    // =====================================================================
    //  ALMENAS (recta, polilinea o circular)
    // =====================================================================
    static void crenel(MB mb, List<float[]> path, boolean closed, float mw, float gap, float mh, float th, float irr, float baseH, Random rnd) {
        int n = path.size(); int segs = closed ? n : n - 1;
        for (int s = 0; s < segs; s++) {
            float[] p0 = path.get(s), p1 = path.get((s + 1) % n); float dx = p1[0] - p0[0], dz = p1[2] - p0[2]; float L = (float) Math.sqrt(dx * dx + dz * dz); if (L < 1e-4f) continue;
            float ux = dx / L, uz = dz / L; float yawDeg = (float) Math.toDegrees(Math.atan2(-uz, ux)); float pos = 0f;
            if (baseH > 0.01f) { List<float[]> seg = new ArrayList<float[]>(); seg.add(P(p0[0], p0[1] + baseH / 2f, p0[2])); seg.add(P(p1[0], p1[1] + baseH / 2f, p1[2])); mb.sweepRect(seg, th, baseH, P(0, 1, 0), true); }
            while (pos < L - 0.05f) {
                float w = mw * (1f + irr * (rnd.nextFloat() - 0.5f) * 2f); float rem = L - pos; if (w > rem) w = rem;
                if (w > 0.12f) { float h = mh * (1f + irr * (rnd.nextFloat() - 0.5f)); float c = pos + w / 2f; mb.box(p0[0] + ux * c, p0[1] + baseH + h / 2f, p0[2] + uz * c, w, h, th * (1f - irr * rnd.nextFloat() * 0.3f), yawDeg + (rnd.nextFloat() - 0.5f) * irr * 6f, irr * 0.5f, rnd); }
                pos += w + gap * (1f + irr * (rnd.nextFloat() - 0.5f));
            }
        }
    }
    public static JSONObject almenas(JSONObject a) throws Exception {
        float mw = U.num(a, 0.8f, "ancho_merlon"), gap = U.num(a, 0.6f, "hueco"), mh = U.num(a, 0.9f, "alto_merlon"), th = U.num(a, 0.5f, "grosor"), irr = U.clamp(U.num(a, 0.15f, "irregularidad"), 0f, 0.6f), baseH = U.num(a, 0.9f, "alto_parapeto");
        List<float[]> path = new ArrayList<float[]>(); boolean closed = false; JSONArray pts = U.arr(a, "puntos"); Float rad = U.num(a, "radio");
        if (rad != null) { int m = Math.max(8, Math.round((float) (2 * Math.PI * rad) / 0.7f)); m = Math.min(m, 200); for (int i = 0; i < m; i++) { double q = i * 2 * Math.PI / m; path.add(P((float) Math.cos(q) * rad, 0, (float) Math.sin(q) * rad)); } closed = true; }
        else if (pts != null && pts.length() >= 2) { for (int i = 0; i < pts.length(); i++) { JSONArray q = pts.optJSONArray(i); path.add(P((float) q.optDouble(0), 0, (float) q.optDouble(1))); } closed = U.bool(a, false, "cerrado"); }
        else { float L = U.num(a, 10f, "largo"); path.add(P(-L / 2, 0, 0)); path.add(P(L / 2, 0, 0)); }
        MB mb = new MB(Arq.yaw(a)); crenel(mb, path, closed, mw, gap, mh, th, irr, baseH, new Random(U.integer(a, 1, "semilla") * 31L));
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(mb, a, "almenas", stoneColor(a), 0.92, 0.0, null, null));
        return Arq.done("almenas", ids, mb.tris(), a, null);
    }

    // =====================================================================
    //  GARGOLA
    // =====================================================================
    public static JSONObject gargola(JSONObject a) throws Exception {
        float s = U.clamp(U.num(a, 1f, "tamano"), 0.2f, 6f); int seed = U.integer(a, 1, "semilla"); Random r = new Random(seed * 977L);
        MB mb = new MB(Arq.yaw(a));
        List<float[]> body = new ArrayList<float[]>(); body.add(P(0, 0.02f * s, -0.15f * s)); body.add(P(0, -0.02f * s, 0.3f * s)); body.add(P(0, -0.1f * s, 0.65f * s)); body.add(P(0, -0.2f * s, 0.92f * s));
        mb.tube(body, new float[]{0.22f * s, 0.2f * s, 0.16f * s, 0.14f * s}, 8, true);
        float hy = -0.28f * s, hz = 1.08f * s;
        mb.blob(0, hy, hz, 0.17f * s, 0.15f * s, 0.2f * s, 0.12f, seed, true);                      // craneo
        mb.blob(0, hy - 0.04f * s, hz + 0.2f * s, 0.1f * s, 0.07f * s, 0.13f * s, 0.1f, seed + 1, true); // hocico
        float open = 0.02f + r.nextFloat() * 0.05f; mb.blob(0, hy - (0.1f + open) * s, hz + 0.12f * s, 0.08f * s, 0.04f * s, 0.12f * s, 0.1f, seed + 2, true); // mandibula
        for (int sd = -1; sd <= 1; sd += 2) {
            List<float[]> horn = new ArrayList<float[]>(); horn.add(P(sd * 0.09f * s, hy + 0.12f * s, hz - 0.02f * s)); horn.add(P(sd * 0.16f * s, hy + 0.24f * s, hz - 0.1f * s)); horn.add(P(sd * 0.17f * s, hy + 0.34f * s, hz - 0.22f * s));
            mb.tube(horn, new float[]{0.04f * s, 0.028f * s, 0.006f * s}, 5, true);
            mb.blob(sd * 0.13f * s, hy + 0.07f * s, hz - 0.1f * s, 0.035f * s, 0.07f * s, 0.025f * s, 0.1f, seed + 3, true);                   // oreja
            List<float[]> arm = new ArrayList<float[]>(); arm.add(P(sd * 0.14f * s, -0.12f * s, 0.55f * s)); arm.add(P(sd * 0.16f * s, -0.3f * s, 0.66f * s)); arm.add(P(sd * 0.15f * s, -0.46f * s, 0.78f * s));
            mb.tube(arm, new float[]{0.07f * s, 0.05f * s, 0.04f * s}, 6, true); mb.blob(sd * 0.15f * s, -0.49f * s, 0.82f * s, 0.06f * s, 0.035f * s, 0.08f * s, 0.15f, seed + 4, true);
            mb.blob(sd * 0.15f * s, -0.02f * s, 0.12f * s, 0.14f * s, 0.16f * s, 0.2f * s, 0.12f, seed + 5, true);                                    // anca
            // ala
            float span = (0.7f + r.nextFloat() * 0.4f) * s; float[] sh = P(sd * 0.12f * s, 0.14f * s, 0.34f * s); float[][] tips = new float[4][];
            for (int f = 0; f < 4; f++) { float ang = (float) (Math.PI * (0.18 + f * 0.17)); tips[f] = P(sd * (0.12f * s + (float) Math.sin(ang) * span), 0.14f * s + (float) Math.cos(ang) * span * 0.9f - 0.15f * s * f * 0.3f, 0.34f * s - f * 0.16f * s);
                List<float[]> bone = new ArrayList<float[]>(); bone.add(sh); bone.add(P((sh[0] + tips[f][0]) / 2f, (sh[1] + tips[f][1]) / 2f + 0.04f * s, (sh[2] + tips[f][2]) / 2f)); bone.add(tips[f]); mb.tube(bone, new float[]{0.03f * s, 0.02f * s, 0.008f * s}, 4, true); }
            for (int f = 0; f < 3; f++) { mb.triDir(sh, tips[f], tips[f + 1], P(0, 1, 0)); mb.triDir(sh, tips[f], tips[f + 1], P(0, -1, 0)); }
        }
        List<float[]> tail = new ArrayList<float[]>(); tail.add(P(0, 0.04f * s, -0.12f * s)); tail.add(P(0, 0.14f * s, -0.4f * s)); tail.add(P(0, 0.06f * s, -0.7f * s));
        mb.tube(tail, new float[]{0.09f * s, 0.06f * s, 0.015f * s}, 6, true);
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(mb, a, "gargola", stoneColor(a), 0.88, 0.0, null, null));
        return Arq.done("gargola", ids, mb.tris(), a, new JSONObject().put("nota", "el cuerpo sale hacia +Z local: la espalda empotra en el muro en z≈0"));
    }

    // =====================================================================
    //  ESCALERA DE CARACOL
    // =====================================================================
    public static JSONObject caracol(JSONObject a) throws Exception {
        float R = U.clamp(U.num(a, 1.4f, "radio"), 0.5f, 10f), r0 = U.clamp(U.num(a, 0.22f, "radio_poste"), 0.05f, R * 0.6f), H = U.clamp(U.num(a, 6f, "alto"), 0.5f, 80f);
        int per = Math.max(6, Math.min(28, U.integer(a, 14, "pasos_vuelta"))); float riseT = U.clamp(U.num(a, 0.19f, "contrahuella"), 0.08f, 0.4f); int steps = Math.max(2, Math.round(H / riseT)); float rise = H / steps;
        float th = U.num(a, 0.14f, "grosor_peldano"); int dir = U.strOr(a, "horario", "sentido").equals("antihorario") ? -1 : 1;
        MB st = new MB(Arq.yaw(a)); float dth = (float) (2 * Math.PI / per);
        for (int i = 0; i < steps; i++) {
            float a0 = dir * i * dth, a1 = dir * (i * dth + dth * 1.06f); float y = i * rise;
            float[][] top = {P((float) Math.cos(a0) * r0, y + th, (float) Math.sin(a0) * r0), P((float) Math.cos(a0) * R, y + th, (float) Math.sin(a0) * R), P((float) Math.cos(a1) * R, y + th, (float) Math.sin(a1) * R), P((float) Math.cos(a1) * r0, y + th, (float) Math.sin(a1) * r0)};
            float[][] bot = new float[4][]; for (int k = 0; k < 4; k++) bot[k] = P(top[k][0], y, top[k][2]);
            float[] ref = P(0, y + th / 2f, 0); float am = (a0 + a1) / 2f; float[] rc = P((float) Math.cos(am) * (R + r0) / 2f, y + th / 2f, (float) Math.sin(am) * (R + r0) / 2f);
            st.quadOut(top[0], top[1], top[2], top[3], rc); st.quadOut(bot[0], bot[3], bot[2], bot[1], rc);
            for (int k = 0; k < 4; k++) { int k2 = (k + 1) % 4; st.quadOut(top[k], bot[k], bot[k2], top[k2], rc); }
        }
        st.lathe(new float[][]{{r0, 0}, {r0, H + 1.6f}}, 10, false, 0f);
        float[] cc = U.color(a, "color"); LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(st, a, "caracol", cc != null ? U.hex(cc) : Arq.STONE, 0.9, 0.0, null, null));
        int tris = st.tris();
        if (U.bool(a, true, "baranda")) {
            MB rail = new MB(Arq.yaw(a)); List<float[]> hel = new ArrayList<float[]>(); int M = steps * 2;
            for (int i = 0; i <= M; i++) { float t = i / 2f; float ang = dir * (t * dth + dth * 0.5f); hel.add(P((float) Math.cos(ang) * (R - 0.07f), t * rise + th + 0.95f, (float) Math.sin(ang) * (R - 0.07f))); }
            rail.tube(hel, new float[]{0.035f}, 6, true);
            for (int i = 0; i < steps; i += 2) { float ang = dir * (i * dth + dth * 0.5f); rail.box((float) Math.cos(ang) * (R - 0.07f), i * rise + th + 0.47f, (float) Math.sin(ang) * (R - 0.07f), 0.04f, 0.94f, 0.04f); }
            ids.put("baranda", Arq.emit(rail, a, "baranda", "#2c2c30", 0.55, 0.85, null, null)); tris += rail.tris();
        }
        if (U.bool(a, false, "muro_exterior")) {
            MB w = new MB(Arq.yaw(a)); float Rw = R + 0.12f, Rt = R + 0.6f; int sides = 24;
            for (int k = 0; k < sides; k++) { float a0 = (float) (k * 2 * Math.PI / sides), a1 = (float) ((k + 1) * 2 * Math.PI / sides);
                float[] i0 = P((float) Math.cos(a0) * Rw, 0, (float) Math.sin(a0) * Rw), i1 = P((float) Math.cos(a1) * Rw, 0, (float) Math.sin(a1) * Rw), o0 = P((float) Math.cos(a0) * Rt, 0, (float) Math.sin(a0) * Rt), o1 = P((float) Math.cos(a1) * Rt, 0, (float) Math.sin(a1) * Rt);
                float[] i0t = P(i0[0], H + 1.6f, i0[2]), i1t = P(i1[0], H + 1.6f, i1[2]), o0t = P(o0[0], H + 1.6f, o0[2]), o1t = P(o1[0], H + 1.6f, o1[2]); float am = (a0 + a1) / 2;
                w.quadDir(i0, i1, i1t, i0t, P(-(float) Math.cos(am), 0, -(float) Math.sin(am))); w.quadDir(o0, o1, o1t, o0t, P((float) Math.cos(am), 0, (float) Math.sin(am))); w.quadDir(i0t, i1t, o1t, o0t, P(0, 1, 0)); }
            ids.put("muro", Arq.emit(w, a, "muro", stoneColor(a), 0.92, 0.0, null, null)); tris += w.tris();
        }
        return Arq.done("escalera_caracol", ids, tris, a, new JSONObject().put("peldanos", steps).put("vueltas", steps / (float) per));
    }

    // =====================================================================
    //  TORRE
    // =====================================================================
    public static JSONObject torre(JSONObject a) throws Exception {
        boolean round = !U.strOr(a, "redonda", "forma").equals("cuadrada"); float r = U.clamp(U.num(a, 3f, "radio"), 0.8f, 40f), H = U.clamp(U.num(a, 14f, "alto"), 2f, 200f), talud = U.clamp(U.num(a, 0.22f, "talud"), 0f, 1f);
        boolean alm = U.bool(a, true, "almenas"), mat = U.bool(a, true, "matacanes"); String techo = U.strOr(a, alm ? "ninguno" : "cono", "techo"); float ht = U.num(a, r * 1.8f, "altura_techo"), alero = U.num(a, 0.5f, "alero");
        int sides = round ? Math.max(12, Math.min(40, U.integer(a, 20, "lados"))) : 4; float rc = round ? r : r * 1.4142f; float yawOff = round ? 0f : 45f;
        MB mb = new MB(Arq.yaw(a)), roof = new MB(Arq.yaw(a)); Random rnd = new Random(U.integer(a, 1, "semilla") * 13L);
        float rCorb = r * 1.22f;
        mb.lathe(new float[][]{{rc * (1f + talud), 0}, {rc * (1f + talud * 0.35f), 1.4f}, {rc, 2.6f}, {rc, H - (mat ? 0.9f : 0f)}}, sides, !round, yawOff);
        if (mat && alm) {
            int nc = round ? 16 : 12; for (int i = 0; i < nc; i++) { double q = i * 2 * Math.PI / nc; float c = (float) Math.cos(q), s = (float) Math.sin(q); float rr = rc * 1.08f; mb.box(c * rr, H - 0.5f, s * rr, 0.35f, 0.9f, 0.9f, (float) Math.toDegrees(-q), 0.1f, rnd); }
            mb.lathe(new float[][]{{rc, H - 0.9f}, {rCorb * 1.0f, H - 0.4f}, {rCorb, H}}, sides, !round, yawOff);
            mb.lathe(new float[][]{{rCorb, H}, {rCorb - 0.02f, H + 0.0f}}, sides, true, yawOff);
            List<float[]> ring = new ArrayList<float[]>(); int m = round ? 40 : 4; double off = round ? 0 : Math.PI / 4; for (int i = 0; i < m; i++) { double q = off + i * 2 * Math.PI / m; ring.add(P((float) Math.cos(q) * rCorb * (round ? 1f : 1f), H, (float) Math.sin(q) * rCorb)); }
            crenel(mb, ring, true, 0.9f, 0.65f, 0.95f, 0.55f, 0.15f, 0.8f, rnd);
            mb.lathe(new float[][]{{rCorb, H}, {0.001f, H}}, sides, true, yawOff); // suelo del adarve
        } else if (alm) {
            List<float[]> ring = new ArrayList<float[]>(); int m = round ? 36 : 4; double off = round ? 0 : Math.PI / 4; for (int i = 0; i < m; i++) { double q = off + i * 2 * Math.PI / m; ring.add(P((float) Math.cos(q) * rc, H, (float) Math.sin(q) * rc)); }
            crenel(mb, ring, true, 0.9f, 0.65f, 0.95f, 0.55f, 0.15f, 0.7f, rnd);
        } else { mb.lathe(new float[][]{{rc, H - (mat ? 0.9f : 0f)}, {rc, H}}, sides, !round, yawOff); }
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); int tris = 0;
        if (!techo.equals("ninguno")) {
            float rb = (alm && mat ? rCorb : rc) + alero; float y0 = H; int rs = sides;
            if (techo.equals("piramide")) rs = 4;
            float[][] prof = {{rb, y0}, {rb * 0.93f, y0 + ht * 0.07f}, {rb * 0.55f, y0 + ht * 0.6f}, {rb * 0.18f, y0 + ht * 0.9f}, {0.001f, y0 + ht}};
            roof.lathe(prof, rs, true, rs == 4 && round ? 45f : yawOff);
            roof.lathe(new float[][]{{rb, y0}, {rb * 0.2f, y0 - 0.05f}}, rs, true, yawOff);
            roof.blob(0, y0 + ht + 0.12f, 0, 0.14f, 0.28f, 0.14f, 0.1f, 4, true);
            ids.put("techo", null);
        }
        ids.put("piedra", Arq.emit(mb, a, "torre", stoneColor(a), 0.9, 0.0, null, null)); tris += mb.tris();
        if (roof.tris() > 0) { float[] cr = U.color(a, "color_techo"); ids.put("techo", Arq.emit(roof, a, "techo", cr != null ? U.hex(cr) : "#3b4552", 0.6, 0.05, null, null)); tris += roof.tris(); } else ids.remove("techo");
        return Arq.done("torre", ids, tris, a, null);
    }

    // =====================================================================
    //  TEJADO
    // =====================================================================
    private static void slab(MB mb, float[] p0, float[] p1, float[] p2, float[] p3, float thick, float[] up) {
        float[] n = MB.nrm(MB.cross(new float[]{p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]}, new float[]{p3[0] - p0[0], p3[1] - p0[1], p3[2] - p0[2]}));
        if (MB.dot(n, up) < 0) n = new float[]{-n[0], -n[1], -n[2]};
        float[][] t = {p0, p1, p2, p3}; float[][] b = new float[4][]; for (int i = 0; i < 4; i++) b[i] = P(t[i][0] - n[0] * thick, t[i][1] - n[1] * thick, t[i][2] - n[2] * thick);
        mb.quadDir(t[0], t[1], t[2], t[3], n); mb.quadDir(b[0], b[1], b[2], b[3], new float[]{-n[0], -n[1], -n[2]});
        float[] cen = P((t[0][0] + t[2][0]) / 2f - n[0] * thick / 2f, (t[0][1] + t[2][1]) / 2f - n[1] * thick / 2f, (t[0][2] + t[2][2]) / 2f - n[2] * thick / 2f);
        for (int i = 0; i < 4; i++) { int j = (i + 1) % 4; if (Math.abs(t[i][0] - t[j][0]) + Math.abs(t[i][1] - t[j][1]) + Math.abs(t[i][2] - t[j][2]) > 1e-5f) mb.quadOut(t[i], t[j], b[j], b[i], cen); }
    }
    private static int tiles(MB mb, float[] q0, float[] q1, float[] q2, float[] q3, float tw, float th, float[] up, Random rnd, int budget) {
        // cuadrilatero parametrico: q0-q1 alero (inferior), q3-q2 cumbrera (superior)
        float[] n = MB.nrm(MB.cross(new float[]{q1[0] - q0[0], q1[1] - q0[1], q1[2] - q0[2]}, new float[]{q3[0] - q0[0], q3[1] - q0[1], q3[2] - q0[2]})); if (MB.dot(n, up) < 0) n = new float[]{-n[0], -n[1], -n[2]};
        float lenV = (float) Math.sqrt(Math.pow(q3[0] - q0[0], 2) + Math.pow(q3[1] - q0[1], 2) + Math.pow(q3[2] - q0[2], 2)); int rows = Math.max(1, Math.round(lenV / (th * 0.85f))); int count = 0;
        for (int r = 0; r < rows; r++) {
            float v0 = r / (float) rows, v1 = (r + 1) / (float) rows * 1.12f; if (v1 > 1f) v1 = 1f;
            float[] a0 = lerp3(q0, q3, v0), a1 = lerp3(q1, q2, v0), b0 = lerp3(q0, q3, v1), b1 = lerp3(q1, q2, v1);
            float widthU = (float) Math.sqrt(Math.pow(a1[0] - a0[0], 2) + Math.pow(a1[1] - a0[1], 2) + Math.pow(a1[2] - a0[2], 2)); int cols = Math.max(1, Math.round(widthU / tw)); float stag = (r % 2 == 0) ? 0f : 0.5f / cols;
            for (int c = 0; c < cols; c++) {
                if (count * 4 > budget) return count; float u0 = c / (float) cols + stag - 0.0f, u1 = (c + 1) / (float) cols + stag - 0.004f; if (u0 < 0f) u0 = 0f; if (u1 > 1f) u1 = 1f; if (u1 - u0 < 0.05f / cols) continue;
                float lift = 0.012f + rnd.nextFloat() * 0.012f, lift2 = lift + 0.02f; float[] t0 = off(lerp3(a0, a1, u0), n, lift), t1 = off(lerp3(a0, a1, u1), n, lift), t2 = off(lerp3(b0, b1, u1), n, lift2), t3 = off(lerp3(b0, b1, u0), n, lift2);
                mb.quadDir(t0, t1, t2, t3, n); float[] bt0 = off(lerp3(a0, a1, u0), n, 0f), bt1 = off(lerp3(a0, a1, u1), n, 0f); mb.quadDir(bt0, bt1, t1, t0, MB.nrm(MB.cross(new float[]{0, 1, 0}, n))); count++;
            }
        }
        return count;
    }
    private static float[] lerp3(float[] a, float[] b, float t) { return P(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t); }
    private static float[] off(float[] p, float[] n, float d) { return P(p[0] + n[0] * d, p[1] + n[1] * d, p[2] + n[2] * d); }

    public static JSONObject tejado(JSONObject a) throws Exception {
        String tipo = U.strOr(a, "dos_aguas", "tipo"); float L = U.clamp(U.num(a, 8f, "largo"), 0.5f, 100f), W = U.clamp(U.num(a, 6f, "ancho"), 0.5f, 100f), pend = U.clamp(U.num(a, 45f, "pendiente"), 5f, 80f), al = U.num(a, 0.5f, "alero"), th = U.num(a, 0.14f, "grosor");
        float rise = (float) Math.tan(Math.toRadians(pend)) * (W / 2f); MB roof = new MB(Arq.yaw(a)), stone = new MB(Arq.yaw(a)), tl = new MB(Arq.yaw(a)); Random rnd = new Random(U.integer(a, 1, "semilla") * 5L);
        boolean tej = U.bool(a, false, "tejas"); int tb = U.integer(a, 40000, "max_triangulos"); float tw = U.num(a, 0.28f, "teja_ancho"), tht = U.num(a, 0.36f, "teja_alto"); float up0[] = {0, 1, 0}; int tcount = 0; float dEave = (float) Math.tan(Math.toRadians(pend)) * al;
        float hx = L / 2f, hz = W / 2f;
        if (tipo.equals("conico")) {
            float rb = Math.max(L, W) / 2f + al; float h = U.num(a, rb * 1.3f, "altura");
            roof.lathe(new float[][]{{rb, 0}, {rb * 0.94f, h * 0.06f}, {rb * 0.5f, h * 0.55f}, {rb * 0.16f, h * 0.88f}, {0.001f, h}}, 24, true, 0f); roof.lathe(new float[][]{{rb, 0}, {0.001f, -0.04f}}, 24, true, 0f);
        } else if (tipo.equals("piramide")) {
            float h = U.num(a, rise, "altura"); float[] ap = P(0, h, 0); float[][] c = {P(-hx - al, -dEave, -hz - al), P(hx + al, -dEave, -hz - al), P(hx + al, -dEave, hz + al), P(-hx - al, -dEave, hz + al)};
            for (int i = 0; i < 4; i++) { slab(roof, c[i], c[(i + 1) % 4], ap, ap, th, up0); } roof.blob(0, h + 0.1f, 0, 0.12f, 0.25f, 0.12f, 0.1f, 3, true);
        } else if (tipo.equals("cuatro_aguas")) {
            float rl = Math.max(0.2f, L - W) / 2f; float[][] e = {P(-hx - al, -dEave, -hz - al), P(hx + al, -dEave, -hz - al), P(hx + al, -dEave, hz + al), P(-hx - al, -dEave, hz + al)}; float[] r0 = P(-rl, rise, 0), r1 = P(rl, rise, 0);
            slab(roof, e[0], e[1], r1, r0, th, up0); slab(roof, e[2], e[3], r0, r1, th, up0); slab(roof, e[1], e[2], r1, r1, th, up0); slab(roof, e[3], e[0], r0, r0, th, up0);
            if (tej) { tcount += tiles(tl, e[0], e[1], r1, r0, tw, tht, up0, rnd, tb); tcount += tiles(tl, e[2], e[3], r0, r1, tw, tht, up0, rnd, tb); }
            if (U.bool(a, true, "cumbrera")) { List<float[]> rp = new ArrayList<float[]>(); rp.add(P(-rl - 0.1f, rise + 0.07f, 0)); rp.add(P(rl + 0.1f, rise + 0.07f, 0)); roof.sweepRect(rp, 0.28f, 0.2f, up0, true); }
        } else { // dos aguas
            float[] e0 = P(-hx - al, -dEave, -hz - al), e1 = P(hx + al, -dEave, -hz - al), e2 = P(hx + al, -dEave, hz + al), e3 = P(-hx - al, -dEave, hz + al); float[] r0 = P(-hx - al, rise, 0), r1 = P(hx + al, rise, 0);
            slab(roof, e0, e1, r1, r0, th, up0); slab(roof, e2, e3, r0, r1, th, up0);
            if (tej) { tcount += tiles(tl, e0, e1, r1, r0, tw, tht, up0, rnd, tb); tcount += tiles(tl, e2, e3, r0, r1, tw, tht, up0, rnd, tb); }
            if (U.bool(a, true, "cumbrera")) { List<float[]> rp = new ArrayList<float[]>(); rp.add(P(-hx - al - 0.05f, rise + 0.07f, 0)); rp.add(P(hx + al + 0.05f, rise + 0.07f, 0)); roof.sweepRect(rp, 0.3f, 0.2f, up0, true); }
            if (U.bool(a, true, "frontones")) for (int s = -1; s <= 1; s += 2) { float x = s * hx; stone.triDir(P(x, 0, -hz), P(x, 0, hz), P(x, rise, 0), P(s, 0, 0)); stone.triDir(P(x - s * 0.3f, 0, -hz), P(x - s * 0.3f, 0, hz), P(x - s * 0.3f, rise, 0), P(-s, 0, 0)); }
        }
        float[] cr = U.color(a, "color"); LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); int tris = 0;
        ids.put("tejado", Arq.emit(roof, a, "tejado", cr != null ? U.hex(cr) : "#3b4552", 0.65, 0.05, null, null)); tris += roof.tris();
        if (tl.tris() > 0) { ids.put("tejas", Arq.emit(tl, a, "tejas", cr != null ? U.hex(cr) : "#2f3844", 0.55, 0.05, null, null)); tris += tl.tris(); }
        if (stone.tris() > 0) { ids.put("piedra", Arq.emit(stone, a, "frontones", stoneColor(a), 0.9, 0.0, null, null)); tris += stone.tris(); }
        JSONObject out = Arq.done("tejado", ids, tris, a, new JSONObject().put("altura_cumbrera", rise).put("tejas_individuales", tcount));
        String tex = U.str(a, "textura"); if (tex != null && ids.get("tejado") != null) { try { PbrMat.apply(new JSONObject().put("ids", new JSONArray(new String[]{ids.get("tejado")})).put("preset", tex).put("escala_m", U.num(a, 2f, "escala_textura"))); out.put("textura_tejado", tex); } catch (Exception ex) { out.put("aviso_textura", String.valueOf(ex.getMessage())); } }
        return out;
    }

    public static JSONObject chimenea(JSONObject a) throws Exception {
        float w = U.num(a, 0.9f, "ancho"), H = U.num(a, 2.2f, "alto"); int flues = Math.max(1, Math.min(4, U.integer(a, 1, "conductos"))); MB mb = new MB(Arq.yaw(a)); Random rnd = new Random(4);
        mb.box(0, H / 2f, 0, w, H, w, 0f, 0.015f, rnd); mb.box(0, H + 0.08f, 0, w * 1.18f, 0.16f, w * 1.18f); mb.box(0, H + 0.2f, 0, w * 1.28f, 0.1f, w * 1.28f); mb.box(0, H * 0.45f, 0, w * 1.08f, 0.1f, w * 1.08f);
        for (int i = 0; i < flues; i++) { float ox = flues == 1 ? 0f : (i - (flues - 1) / 2f) * w * 0.4f; mb.lathe(new float[][]{{w * 0.2f, H + 0.25f}, {w * 0.2f, H + 0.75f}, {w * 0.26f, H + 0.78f}, {w * 0.26f, H + 0.88f}}, 10, true, 0f, ox, 0f); }
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(mb, a, "chimenea", stoneColor(a), 0.92, 0.0, null, null));
        return Arq.done("chimenea", ids, mb.tris(), a, null);
    }

    // =====================================================================
    //  MURO DE SILLARES
    // =====================================================================
    public static JSONObject muro(JSONObject a) throws Exception {
        List<float[]> pts = new ArrayList<float[]>(); JSONArray pa = U.arr(a, "puntos");
        if (pa != null && pa.length() >= 2) for (int i = 0; i < pa.length(); i++) { JSONArray q = pa.optJSONArray(i); pts.add(P((float) q.optDouble(0), 0, (float) q.optDouble(1))); } else { float L = U.num(a, 10f, "largo"); pts.add(P(-L / 2, 0, 0)); pts.add(P(L / 2, 0, 0)); }
        float H = U.clamp(U.num(a, 6f, "alto"), 0.3f, 100f), T = U.clamp(U.num(a, 1.2f, "grosor"), 0.1f, 20f), hc = U.clamp(U.num(a, 0.4f, "alto_hilada"), 0.08f, 3f), irr = U.clamp(U.num(a, 0.12f, "irregularidad"), 0f, 0.5f), junta = U.num(a, 0.02f, "junta"), talud = U.clamp(U.num(a, 0f, "talud"), 0f, 0.5f);
        float[] lr = U.vec(a, 2, "largo_bloque"); float lmin = lr != null ? lr[0] : 0.5f, lmax = lr != null ? lr[1] : 1.2f; int budget = U.integer(a, 90000, "max_triangulos"); Random rnd = new Random(U.integer(a, 1, "semilla") * 19L);
        float totalLen = 0; for (int i = 0; i < pts.size() - 1; i++) { float[] p = pts.get(i), q = pts.get(i + 1); totalLen += (float) Math.hypot(q[0] - p[0], q[2] - p[2]); }
        float avgL = (lmin + lmax) / 2f; float est = (totalLen / avgL) * (H / hc) * 12f; boolean coarse = false;
        if (est > budget) { float k = (float) Math.sqrt(est / budget); hc *= k; lmin *= k; lmax *= k; coarse = true; }
        MB mb = new MB(Arq.yaw(a)); int courses = Math.max(1, Math.round(H / hc)); float cy = 0f;
        for (int c = 0; c < courses; c++) {
            float h = (H / courses) * (1f + irr * (rnd.nextFloat() - 0.5f)); if (c == courses - 1) h = Math.max(0.05f, H - cy); float yc = cy + h / 2f; float inset = talud * (yc);
            float stagger = (c % 2 == 0) ? 0f : avgL * 0.5f * rnd.nextFloat();
            for (int s = 0; s < pts.size() - 1; s++) {
                float[] p = pts.get(s), q = pts.get(s + 1); float dx = q[0] - p[0], dz = q[2] - p[2]; float L = (float) Math.hypot(dx, dz); if (L < 1e-3f) continue; float ux = dx / L, uz = dz / L; float yawDeg = (float) Math.toDegrees(Math.atan2(-uz, ux));
                float pos = -stagger;
                while (pos < L - 0.02f) {
                    float bl = lmin + rnd.nextFloat() * (lmax - lmin); float a0 = Math.max(0f, pos), a1 = Math.min(L, pos + bl); pos += bl; float len = a1 - a0 - junta; if (len < 0.1f) continue;
                    float dep = (T - 2 * inset) * (0.93f + 0.07f * rnd.nextFloat()); float cc = (a0 + a1) / 2f; float off = (rnd.nextFloat() - 0.5f) * irr * 0.12f;
                    mb.box(p[0] + ux * cc - uz * off, yc, p[2] + uz * cc + ux * off, len, h - junta, Math.max(0.1f, dep), yawDeg, irr * 0.35f, rnd);
                }
            }
            cy += h;
        }
        if (U.bool(a, false, "almenas")) crenel(mb, shift(pts, H), false, 0.8f, 0.6f, 0.9f, T * 0.5f, irr, 0f, rnd);
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", Arq.emit(mb, a, "muro", stoneColor(a), 0.92, 0.0, null, null));
        JSONObject out = Arq.done("muro_sillares", ids, mb.tris(), a, new JSONObject().put("hiladas", courses).put("longitud", totalLen));
        if (coarse) out.put("aviso", "se agrandaron los sillares para respetar max_triangulos");
        return out;
    }
    private static List<float[]> shift(List<float[]> p, float y) { List<float[]> o = new ArrayList<float[]>(); for (float[] q : p) o.add(P(q[0], y, q[2])); return o; }
}
