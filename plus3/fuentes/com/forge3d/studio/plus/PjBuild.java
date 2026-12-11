package com.forge3d.studio.plus;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Ensambla todas las partes de un personaje a partir de su especificacion JSON. */
public final class PjBuild {
    private PjBuild() {}
    static float[] P(float x, float y, float z) { return new float[]{x, y, z}; }

    static String skinHex(JSONObject piel) {
        float[] c = U.color(piel, "color"); if (c != null) return U.hex(c);
        String t = U.strOr(piel, "clara", "tono"); if (t.equals("media")) return "#d9a98a"; if (t.equals("morena")) return "#a9714f"; if (t.equals("oscura")) return "#6b4328"; return "#ecc9b6";
    }

    // ---------------------------------------------------------------- calzado de tira
    static void strapShoe(MB sole, MB det, Pj.Spec s, Pj.Rig r, int sd, JSONObject cz) {
        float u = s.u; float[] A = sd == 0 ? r.ankleL : r.ankleR, B = sd == 0 ? r.ballL : r.ballR, T = sd == 0 ? r.toeL : r.toeR, Hh = sd == 0 ? r.heelL : r.heelR; float side = sd == 0 ? 1f : -1f;
        float[] hb = P(A[0], Hh[1] - 0.014f * u, Hh[2] - 0.004f * u), mid = P(A[0] + side * 0.002f * u, (Hh[1] + B[1]) / 2f - 0.016f * u, A[2] + 0.045f * u), bb = P(B[0], B[1] - 0.017f * u, B[2] + 0.004f * u), tt = P(T[0], T[1] - 0.012f * u, T[2] - 0.004f * u);
        List<float[]> path = new ArrayList<float[]>(); path.add(hb); path.add(mid); path.add(bb); path.add(tt);
        float[] ret = U.num(cz, 0f, "x") == 0f ? null : null;
        sole.sweepRect(path, 0.06f * u, 0.011f * u, P(0, 0, 1), true);
        if (s.heel > 0.025f) { List<float[]> hp = new ArrayList<float[]>(); hp.add(P(hb[0], hb[1], hb[2] + 0.002f * u)); hp.add(P(hb[0], 0.0f, hb[2] + 0.0f)); sole.tube(hp, new float[]{0.0145f * u, 0.0085f * u}, 8, true); }
        // tira del empeine
        List<float[]> vamp = new ArrayList<float[]>(); for (int i = 0; i <= 12; i++) { double a = Math.toRadians(-100 + 200.0 * i / 12); vamp.add(P(B[0] + (float) Math.sin(a) * 0.041f * u, B[1] + (float) Math.cos(a) * 0.026f * u - 0.01f * u, B[2] - 0.012f * u)); }
        sole.sweepRect(vamp, 0.011f * u, 0.0045f * u, P(0, 0, 1), true);
        float[] vt = vamp.get(6); List<float[]> inst = new ArrayList<float[]>(); inst.add(vt); inst.add(P((vt[0] + A[0]) / 2f, (vt[1] + A[1]) / 2f + 0.006f * u, (vt[2] + A[2]) / 2f + 0.006f * u)); inst.add(P(A[0], A[1] + 0.006f * u, A[2] + 0.034f * u));
        sole.sweepRect(inst, 0.010f * u, 0.0045f * u, P(1, 0, 0), true);
        List<float[]> ank = new ArrayList<float[]>(); for (int i = 0; i <= 18; i++) { double a = i * 2 * Math.PI / 18; ank.add(P(A[0] + (float) Math.cos(a) * 0.037f * u, A[1] - 0.012f * u, A[2] + (float) Math.sin(a) * 0.038f * u)); }
        sole.sweepRect(ank, 0.0105f * u, 0.0045f * u, P(0, 1, 0), false);
        List<float[]> back = new ArrayList<float[]>(); back.add(P(hb[0], hb[1] + 0.004f * u, hb[2] - 0.004f * u)); back.add(P(A[0], A[1] - 0.034f * u, A[2] - 0.040f * u)); back.add(P(A[0], A[1] - 0.012f * u, A[2] - 0.038f * u));
        sole.sweepRect(back, 0.010f * u, 0.0045f * u, P(1, 0, 0), true);
        if (U.bool(cz, true, "lazo")) { float[] c = P(vt[0], vt[1] + 0.004f * u, vt[2] + 0.0f); det.blob(c[0], c[1] + 0.003f * u, c[2] + 0.002f * u, 0.0065f * u, 0.0055f * u, 0.0055f * u, 0f, 1, false); det.blob(c[0] + 0.0135f * u, c[1] + 0.003f * u, c[2], 0.014f * u, 0.0075f * u, 0.0065f * u, 0.05f, 2, false); det.blob(c[0] - 0.0135f * u, c[1] + 0.003f * u, c[2], 0.014f * u, 0.0075f * u, 0.0065f * u, 0.05f, 3, false); }
    }

    // ---------------------------------------------------------------- accesorios
    static void glasses(MB frame, MB lens, Pj.Spec s, Pj.Rig r, Pj.Body body, JSONObject gj) {
        float u = s.u, hs = s.cabeza, hc = r.headC; float eyeY = hc + 0.010f * u * hs; float zf = PjGen.surfZ(body, 0f, eyeY, 0.4f * u, -0.1f * u); if (Float.isNaN(zf)) return; float z0 = zf + 0.026f * u * hs;
        String forma = U.strOr(gj, "redonda", "forma"); float rx = (forma.equals("cuadrada") ? 0.038f : 0.034f) * u * hs, ry = (forma.equals("cuadrada") ? 0.029f : (forma.equals("ojo_gato") ? 0.026f : 0.032f)) * u * hs, ex = 0.034f * u * hs; float n = forma.equals("cuadrada") ? 4f : 2f; float tilt = forma.equals("ojo_gato") ? 0.28f : 0f;
        for (int sd = -1; sd <= 1; sd += 2) {
            List<float[]> ring = new ArrayList<float[]>(); int M = 28;
            for (int i = 0; i <= M; i++) { double a = i * 2 * Math.PI / M; float ca = (float) Math.cos(a), sa = (float) Math.sin(a); float ex2 = (float) (Math.signum(ca) * Math.pow(Math.abs(ca), 2.0 / n)), ey2 = (float) (Math.signum(sa) * Math.pow(Math.abs(sa), 2.0 / n)); float lx = ex2 * rx, ly = ey2 * ry; float cx = sd * ex; float yy = eyeY + ly + tilt * lx * sd * 0.3f * 0f + (forma.equals("ojo_gato") ? tilt * Math.abs(lx) * (lx * sd > 0 ? 1f : 0.2f) : 0f);
                ring.add(P(cx + lx, yy, z0)); }
            frame.sweepRect(ring, 0.0055f * u, 0.0042f * u, P(0, 0, 1), false); lens.fan(P(sd * ex, eyeY, z0 - 0.0006f * u), ring, true, P(0, 0, 1)); lens.fan(P(sd * ex, eyeY, z0 - 0.0006f * u), ring, true, P(0, 0, -1));
            // patilla
            List<float[]> tp = new ArrayList<float[]>(); float ox = sd * (ex + rx); tp.add(P(ox, eyeY + 0.004f * u, z0)); float tx = sd * 0.087f * u * hs; float tz = PjGen.surfZ(body, tx, eyeY, 0f, -0.12f * u); tp.add(P(sd * 0.085f * u * hs, eyeY + 0.003f * u, z0 - 0.045f * u)); tp.add(P(tx, eyeY - 0.002f * u, 0.0f)); tp.add(P(tx, eyeY - 0.018f * u, -0.012f * u));
            frame.tube(tp, new float[]{0.0026f * u, 0.0026f * u, 0.0024f * u, 0.0022f * u}, 5, true);
        }
        List<float[]> br = new ArrayList<float[]>(); for (int i = 0; i <= 8; i++) { float t = i / 8f; br.add(P((t - 0.5f) * 2f * (ex - rx * 0.9f) * -1f, eyeY + 0.012f * u + 0.006f * u * (float) Math.sin(Math.PI * t), z0 + 0.003f * u)); }
        frame.tube(br, new float[]{0.0028f * u}, 5, true);
    }
    static void necklaces(MB mb, Pj.Spec s, Pj.Rig r, Pj.Body body, JSONArray arr) {
        float u = s.u; for (int k = 0; k < arr.length(); k++) {
            JSONObject c = arr.optJSONObject(k); if (c == null) continue; float L = U.num(c, 0.10f + 0.07f * k, "largo") * (U.has(c, "largo") ? 1f : u), xw = 0.043f * u + 0.012f * k * u, yN = r.neckBase + 0.012f * u; float rad = U.num(c, 0.0014f, "grosor") * u / 1f;
            List<float[]> pts = new ArrayList<float[]>(); int M = 40;
            for (int i = 0; i <= M; i++) { float t = i / (float) M; float x = xw * (1f - 2f * t) * (1f + 0.0f), y = yN - L * (1f - (1f - 2f * t) * (1f - 2f * t)); float z = PjGen.surfZ(body, x, y, 0.5f * u, -0.1f * u); if (Float.isNaN(z)) continue; pts.add(P(x, y, z + rad * 1.2f)); }
            if (pts.size() > 3) { float[] rr = new float[pts.size()]; java.util.Arrays.fill(rr, rad); mb.tube(pts, rr, 4, true); }
            if (U.bool(c, false, "colgante") && pts.size() > 4) { float[] b = pts.get(pts.size() / 2); mb.blob(b[0], b[1] - 0.008f * u, b[2] + 0.002f * u, 0.0075f * u, 0.0105f * u, 0.0035f * u, 0f, 3, false); }
        }
    }
    static void earrings(MB mb, Pj.Spec s, Pj.Rig r, JSONObject ej) {
        float u = s.u, hs = s.cabeza, hc = r.headC; float R = U.num(ej, 0.024f, "radio") * (U.has(ej, "radio") ? 1f : u); float x0 = 0.0905f * u * hs;
        for (int sd = -1; sd <= 1; sd += 2) { List<float[]> pts = new ArrayList<float[]>(); float cy = hc - 0.030f * u - R, cz = 0.002f * u; for (int i = 0; i <= 24; i++) { double a = i * 2 * Math.PI / 24; pts.add(P(sd * x0, cy + (float) Math.cos(a) * R, cz + (float) Math.sin(a) * R)); }
            float[] rr = new float[pts.size()]; java.util.Arrays.fill(rr, 0.0018f * u); mb.tube(pts, rr, 5, false); }
    }
    static void nails(MB mb, Pj.Spec s, Pj.Rig r) {
        float u = s.u; for (int sd = 0; sd < 2; sd++) for (int fi = 0; fi < 5; fi++) { float[] t = r.fingers[sd][fi], b = r.fingerBase[sd][fi]; float[] d = MB.nrm(new float[]{t[0] - b[0], t[1] - b[1], t[2] - b[2]});
            mb.blob(t[0] - d[0] * 0.004f * u, t[1] - d[1] * 0.004f * u + 0.0018f * u, t[2] - d[2] * 0.004f * u + 0.0012f * u, 0.0058f * u, 0.0032f * u, 0.0058f * u, 0f, 2, false); }
    }
    static void bracelets(MB mb, Pj.Spec s, Pj.Rig r, JSONObject bj) {
        float u = s.u; for (int sd = 0; sd < 2; sd++) { float[] wr = sd == 0 ? r.wrL : r.wrR, el = sd == 0 ? r.elL : r.elR; float[] ax = MB.nrm(new float[]{wr[0] - el[0], wr[1] - el[1], wr[2] - el[2]}); float[] a = MB.cross(ax, P(0, 0, 1)); if (MB.dot(a, a) < 1e-4f) a = P(1, 0, 0); a = MB.nrm(a); float[] b = MB.nrm(MB.cross(ax, a));
            for (int q = 0; q < U.integer(bj, 1, "cantidad"); q++) { List<float[]> pts = new ArrayList<float[]>(); float off = -0.012f * u * q; for (int i = 0; i <= 22; i++) { double t = i * 2 * Math.PI / 22; float rr = 0.0275f * u; pts.add(P(wr[0] + ax[0] * off + (a[0] * (float) Math.cos(t) + b[0] * (float) Math.sin(t)) * rr, wr[1] + ax[1] * off + (a[1] * (float) Math.cos(t) + b[1] * (float) Math.sin(t)) * rr, wr[2] + ax[2] * off + (a[2] * (float) Math.cos(t) + b[2] * (float) Math.sin(t)) * rr)); }
                float[] rd = new float[pts.size()]; java.util.Arrays.fill(rd, 0.0032f * u); mb.tube(pts, rd, 6, false); } }
    }

    // ---------------------------------------------------------------- ensamblado
    public static List<PjGen.Part> build(JSONObject spec) throws Exception {
        Pj.Spec s = Pj.Spec.from(spec); Pj.Rig r = Pj.rig(s); Pj.Body body = new Pj.Body(s, r); float u = s.u; float yaw = U.num(spec, 0f, "giro");
        String cal = U.strOr(spec, "media", "calidad"); float vox = (cal.equals("baja") ? 0.022f : (cal.equals("alta") ? 0.011f : 0.0155f)) * u; List<PjGen.Part> out = new ArrayList<PjGen.Part>();
        JSONObject piel = U.obj(spec, "piel"); if (piel == null) piel = new JSONObject(); JSONObject rostro = U.obj(spec, "rostro"); if (rostro == null) rostro = new JSONObject();
        // piel + cara
        MB skin = new MB(yaw); SurfaceNets.build(body, body.bmin, body.bmax, vox, skin);
        MB[] feat = new MB[5]; for (int i = 0; i < 5; i++) feat[i] = new MB(yaw);
        PjGen.face(s, r, body, rostro, skin, feat, 0f);
        PjGen.Part ps = PjGen.part("piel", skin, skinHex(piel), 0.55f, 0f); ps.skin = true; ps.preset = "piel_" + U.strOr(piel, "clara", "tono"); if (U.has(piel, "color")) ps.preset = "piel_media"; ps.scale = 1.4f; out.add(ps);
        float[] ce = U.color(rostro, "color_ojos"); float[] cl = U.color(rostro, "color_labios"); float[] cb = U.color(rostro, "color_cejas");
        out.add(PjGen.part("ojos", feat[0], "#f4f1ec", 0.2f, 0f)); out.add(PjGen.part("iris", feat[1], ce != null ? U.hex(ce) : "#4a8fa8", 0.25f, 0f)); out.add(PjGen.part("pupilas", feat[2], "#050505", 0.1f, 0f));
        out.add(PjGen.part("labios", feat[3], cl != null ? U.hex(cl) : "#b0222c", 0.3f, 0f)); out.add(PjGen.part("cejas", feat[4], cb != null ? U.hex(cb) : "#6a3a22", 0.7f, 0f));
        // pelo
        JSONObject pj = U.obj(spec, "pelo"); if (pj != null && !U.strOr(pj, "x", "estilo").equals("ninguno")) { MB hm = new MB(yaw); PjGen.hair(s, r, body, pj, hm, vox); float[] cp = U.color(pj, "color"); out.add(PjGen.part("pelo", hm, cp != null ? U.hex(cp) : "#a8522e", 0.42f, 0f)); }
        // ropa
        JSONObject ropa = U.obj(spec, "ropa"); if (ropa != null) {
            JSONObject top = U.obj(ropa, "top"), falda = U.obj(ropa, "falda"), vest = U.obj(ropa, "vestido"), pant = U.obj(ropa, "pantalon"), inter = U.obj(ropa, "ropa_interior");
            if (inter != null && !U.strOr(inter, "encaje", "tipo").equals("ninguna")) { float[] c = U.color(inter, "color"); out.add(PjGen.part("ropa_interior", PjGen.shellBra(s, r, body, vox, yaw), c != null ? U.hex(c) : "#0f2f33", 0.55f, 0f)); }
            if (vest != null) { float hem = U.has(vest, "dobladillo") ? U.num(vest, 0.5f, "dobladillo") : r.kneeL[1] + 0.05f * u; PjGen.Part p = PjGen.part("vestido", PjGen.shellTop(s, r, body, vest, vox, yaw, true, hem), "#2a3a5a", 0.7f, 0f); float[] c = U.color(vest, "color"); if (c != null) p.color = U.hex(c); p.preset = U.str(vest, "estampado"); p.scale = U.num(vest, 0.35f, "escala_estampado"); out.add(p); }
            if (top != null && !U.strOr(top, "x", "tipo").equals("ninguno")) { PjGen.Part p = PjGen.part("top", PjGen.shellTop(s, r, body, top, vox, yaw, false, 0f), "#12304a", 0.75f, 0f); float[] c = U.color(top, "color"); if (c != null) p.color = U.hex(c); p.preset = U.str(top, "estampado"); p.scale = U.num(top, 0.33f, "escala_estampado"); out.add(p); }
            if (falda != null && !U.strOr(falda, "x", "tipo").equals("ninguna")) { PjGen.Part p = PjGen.part("falda", PjGen.shellSkirt(s, r, body, falda, vox, yaw), "#ece9e2", 0.9f, 0f); float[] c = U.color(falda, "color"); if (c != null) p.color = U.hex(c); p.preset = U.strOr(falda, "punto_acanalado", "textura"); if (p.preset.equals("ninguna")) p.preset = null; p.scale = U.num(falda, 0.5f, "escala_textura"); out.add(p); }
            if (pant != null && !U.strOr(pant, "x", "tipo").equals("ninguno")) { PjGen.Part p = PjGen.part("pantalon", PjGen.shellPants(s, r, body, pant, vox, yaw), "#27303f", 0.8f, 0f); float[] c = U.color(pant, "color"); if (c != null) p.color = U.hex(c); out.add(p); }
        }
        // calzado
        JSONObject cz = U.obj(spec, "calzado"); String ctipo = cz == null ? "tacon_peeptoe" : U.strOr(cz, "tacon_peeptoe", "tipo");
        if (!ctipo.equals("descalzo")) {
            float[] cc = cz == null ? null : U.color(cz, "color"); String ccol = cc != null ? U.hex(cc) : "#f5f5f2"; JSONObject czz = cz == null ? new JSONObject() : cz;
            if (ctipo.equals("cerrado") || ctipo.equals("bota")) { out.add(PjGen.part("calzado", PjGen.shellShoe(s, r, body, ctipo.equals("bota"), vox, yaw), ccol, 0.35f, 0f)); }
            else { MB sole = new MB(yaw), det = new MB(yaw); for (int sd = 0; sd < 2; sd++) strapShoe(sole, det, s, r, sd, czz); out.add(PjGen.part("calzado", sole, ccol, 0.3f, 0f)); float[] cl2 = U.color(czz, "color_lazo"); if (det.tris() > 0) out.add(PjGen.part("lazos", det, cl2 != null ? U.hex(cl2) : "#1f8a8a", 0.5f, 0f)); }
        }
        // accesorios
        JSONObject acc = U.obj(spec, "accesorios"); if (acc != null) {
            JSONObject g = U.obj(acc, "gafas"); if (g != null) { MB f = new MB(yaw), l = new MB(yaw); glasses(f, l, s, r, body, g); float[] cm = U.color(g, "montura"); out.add(PjGen.part("gafas", f, cm != null ? U.hex(cm) : "#f2f2f2", 0.35f, 0f)); PjGen.Part lp = PjGen.part("lentes", l, "#cfe4ee", 0.05f, 0f); lp.opac = 0.28f; out.add(lp); }
            JSONObject e = U.obj(acc, "pendientes"); JSONArray col = U.arr(acc, "collares"); JSONObject b = U.obj(acc, "pulseras"); JSONObject un = U.obj(acc, "unas");
            MB gold = new MB(yaw); boolean anyGold = false; String goldHex = "#d4af37";
            if (e != null) { earrings(gold, s, r, e); anyGold = true; float[] c = U.color(e, "color"); if (c != null) goldHex = U.hex(c); }
            if (col != null) { necklaces(gold, s, r, body, col); anyGold = true; JSONObject c0 = col.optJSONObject(0); if (c0 != null) { float[] c = U.color(c0, "color"); if (c != null) goldHex = U.hex(c); } }
            if (b != null) { bracelets(gold, s, r, b); anyGold = true; }
            if (anyGold) out.add(PjGen.part("joyas", gold, goldHex, 0.22f, 1.0f));
            if (un != null) { MB nm = new MB(yaw); nails(nm, s, r); float[] c = U.color(un, "color"); out.add(PjGen.part("unas", nm, c != null ? U.hex(c) : "#b3171f", 0.15f, 0f)); }
        }
        return out;
    }
}
