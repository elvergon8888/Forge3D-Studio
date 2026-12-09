package com.forge3d.studio.plus;

import com.forge3d.studio.engine.SceneObject;
import com.forge3d.studio.mcp.AppModel;
import com.forge3d.studio.mcp.Args;
import com.forge3d.studio.mcp.Tk;
import com.forge3d.studio.mcp.ToolError;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Hiedra y enredaderas que trepan por la cara de un objeto (muro, torre...). */
public final class Ivy {
    private Ivy() {}
    private static final float[][] FACE = {
        {1, 0, 0, 0, 0, -1, 0, 1, 0}, {-1, 0, 0, 0, 0, 1, 0, 1, 0}, {0, 0, 1, 1, 0, 0, 0, 1, 0}, {0, 0, -1, -1, 0, 0, 0, 1, 0}};
    private static final String[] FACE_N = {"+x", "-x", "+z", "-z"};

    private static final class W { float a, b, ang; int gen; List<float[]> pts = new ArrayList<float[]>(); }

    /** Construye tallos y hojas en coordenadas locales (origen = centro de la cara; a=u, b=v). */
    static int build(float[] n, float[] u, float[] v, float width, float height, float maxH, int seeds, float leafSize, float dens, int maxLeaves, int seed, float off, MB stems, MB[] leaves) {
        Random r = new Random(seed * 131L + 17); List<W> done = new ArrayList<W>(); List<W> active = new ArrayList<W>(); int leafCount = 0;
        for (int i = 0; i < seeds; i++) { W w = new W(); w.a = -width / 2f + (i + r.nextFloat()) * width / seeds; w.b = -height / 2f; w.ang = (r.nextFloat() - 0.5f) * 0.5f; w.gen = 0; w.pts.add(new float[]{w.a, w.b}); active.add(w); }
        int guard = 0; int nodes = 0; int maxNodes = (int) (maxLeaves * 1.1f);
        while (!active.isEmpty() && guard++ < 4000 && nodes < maxNodes) {
            W w = active.remove(active.size() - 1); float step = 0.11f + 0.1f * r.nextFloat();
            for (int s = 0; s < 220; s++) {
                w.ang = w.ang * 0.86f + (r.nextFloat() - 0.5f) * 0.9f; float na = w.a + (float) Math.sin(w.ang) * step, nb = w.b + (float) Math.cos(w.ang) * step;
                if (na < -width / 2f + 0.03f || na > width / 2f - 0.03f) { w.ang = -w.ang; na = U.clamp(na, -width / 2f + 0.03f, width / 2f - 0.03f); }
                w.a = na; w.b = nb; w.pts.add(new float[]{w.a, w.b}); nodes++;
                if (w.b > -height / 2f + maxH || w.b > height / 2f) break;
                if (w.gen < 3 && r.nextFloat() < 0.085f && active.size() + done.size() < 220) { W c = new W(); c.a = w.a; c.b = w.b; c.ang = w.ang + (r.nextBoolean() ? 1f : -1f) * (0.7f + r.nextFloat() * 0.6f); c.gen = w.gen + 1; c.pts.add(new float[]{c.a, c.b}); active.add(c); }
                if (r.nextFloat() < 0.012f * (1f - w.gen * 0.2f) && s > 10) break; // tallo corto
            }
            done.add(w);
        }
        for (W w : done) {
            int np = w.pts.size(); if (np < 2) continue; List<float[]> path = new ArrayList<float[]>(); float[] rad = new float[np];
            for (int i = 0; i < np; i++) { float[] p = w.pts.get(i); float wob = 0.01f * (float) Math.sin(i * 1.7f + w.gen); path.add(new float[]{u[0] * p[0] + v[0] * p[1] + n[0] * (off + wob), u[1] * p[0] + v[1] * p[1] + n[1] * (off + wob), u[2] * p[0] + v[2] * p[1] + n[2] * (off + wob)}); rad[i] = Math.max(0.005f, (0.016f - w.gen * 0.003f) * (1f - 0.5f * i / np)); }
            if (path.size() >= 2) { List<float[]> L = new ArrayList<float[]>(), R = new ArrayList<float[]>();
                for (int i = 0; i < path.size(); i++) { float[] pa = path.get(Math.max(0, i - 1)), pb = path.get(Math.min(path.size() - 1, i + 1)); float[] dd = MB.nrm(new float[]{pb[0] - pa[0], pb[1] - pa[1], pb[2] - pa[2]}); float[] sd = MB.nrm(MB.cross(n, dd)); float ww = rad[i];
                    float[] q = path.get(i); L.add(new float[]{q[0] - sd[0] * ww, q[1] - sd[1] * ww, q[2] - sd[2] * ww}); R.add(new float[]{q[0] + sd[0] * ww, q[1] + sd[1] * ww, q[2] + sd[2] * ww}); }
                stems.strip(L, R, n); }
            for (int i = 1; i < np && leafCount < maxLeaves; i++) {
                int k = r.nextFloat() < dens ? (1 + (r.nextFloat() < 0.5f ? 1 : 0) + (r.nextFloat() < 0.2f ? 1 : 0)) : 0;
                for (int q = 0; q < k && leafCount < maxLeaves; q++) {
                    float[] p = w.pts.get(i); float lat = (r.nextFloat() - 0.5f) * 0.14f, lv = (r.nextFloat() - 0.5f) * 0.1f; float sz = leafSize * (0.7f + 0.7f * r.nextFloat()); float ang = r.nextFloat() * 6.2832f;
                    float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang); float tilt = 0.25f + 0.5f * r.nextFloat(); float lift = off + 0.015f + r.nextFloat() * 0.05f;
                    float[] c0 = {u[0] * (p[0] + lat) + v[0] * (p[1] + lv) + n[0] * lift, u[1] * (p[0] + lat) + v[1] * (p[1] + lv) + n[1] * lift, u[2] * (p[0] + lat) + v[2] * (p[1] + lv) + n[2] * lift};
                    float[] t = {u[0] * ca + v[0] * sa, u[1] * ca + v[1] * sa, u[2] * ca + v[2] * sa}, b = {-u[0] * sa + v[0] * ca, -u[1] * sa + v[1] * ca, -u[2] * sa + v[2] * ca};
                    float[] top = {c0[0] + b[0] * sz + n[0] * sz * tilt, c0[1] + b[1] * sz + n[1] * sz * tilt, c0[2] + b[2] * sz + n[2] * sz * tilt}, bot = {c0[0] - b[0] * sz * 0.55f, c0[1] - b[1] * sz * 0.55f, c0[2] - b[2] * sz * 0.55f};
                    float[] l = {c0[0] - t[0] * sz * 0.62f, c0[1] - t[1] * sz * 0.62f, c0[2] - t[2] * sz * 0.62f}, rr = {c0[0] + t[0] * sz * 0.62f, c0[1] + t[1] * sz * 0.62f, c0[2] + t[2] * sz * 0.62f};
                    float[] nn = MB.nrm(new float[]{n[0] * 0.8f + b[0] * 0.2f, n[1] * 0.8f + b[1] * 0.2f + 0.15f, n[2] * 0.8f + b[2] * 0.2f}); MB g = leaves[r.nextInt(leaves.length)];
                    g.triS(l, top, rr, nn, nn, nn); g.triS(l, rr, bot, nn, nn, nn); leafCount++;
                }
            }
        }
        return leafCount;
    }

    public static JSONObject grow(JSONObject a) throws Exception {
        String oid = U.str(a, "objeto", "id"); String cara = U.strOr(a, "+z", "cara"); int fi = -1; for (int i = 0; i < FACE_N.length; i++) if (FACE_N[i].equals(cara)) fi = i;
        if (oid == null) throw new ToolError("Falta 'objeto' (el muro o torre)", null); if (fi < 0) throw new ToolError("cara inválida: " + cara, "Usa +x, -x, +z, -z");
        float[] bb = new float[6]; float[] c; float W, H;
        synchronized (AppModel.INSTANCE.getLock()) { SceneObject o = AppModel.INSTANCE.getScene().byId(oid); if (o == null) throw new ToolError("Objeto no encontrado: " + oid, null); o.worldBounds(bb); }
        float[] f = FACE[fi]; float[] n = {f[0], f[1], f[2]}, u = {f[3], f[4], f[5]}, v = {f[6], f[7], f[8]};
        boolean xf = fi < 2; W = xf ? bb[5] - bb[2] : bb[3] - bb[0]; H = bb[4] - bb[1];
        c = new float[]{(bb[0] + bb[3]) / 2f, (bb[1] + bb[4]) / 2f, (bb[2] + bb[5]) / 2f}; for (int k = 0; k < 3; k++) c[k] += n[k] * ((k == 0 ? bb[3] - bb[0] : (k == 1 ? bb[4] - bb[1] : bb[5] - bb[2])) / 2f);
        float maxH = U.clamp(U.num(a, H, "altura_max"), 0.3f, H); float leaf = U.clamp(U.num(a, 0.12f, "hoja_tamano"), 0.03f, 0.6f); float dens = U.clamp(U.num(a, 0.55f, "densidad"), 0.05f, 1f);
        int seeds = Math.max(1, Math.min(40, U.integer(a, Math.round(W / 0.9f), "semillas"))); int maxLeaves = Math.max(100, Math.min(8000, U.integer(a, 2500, "max_hojas"))); int seed = U.integer(a, 1, "semilla");
        MB stems = new MB(0f); MB[] lv = {new MB(0f), new MB(0f)};
        int count = build(n, u, v, W, H, maxH, seeds, leaf, dens, maxLeaves, seed, U.num(a, 0.02f, "separacion"), stems, lv);
        String nombre = U.strOr(a, "hiedra", "nombre"); JSONArray ids = new JSONArray(); float[] cl = U.color(a, "color_hojas"); String c1 = cl != null ? U.hex(cl) : "#3f6f2a"; float[] b1 = U.hexToSrgb(c1); String c2 = U.hex(new float[]{b1[0] * 0.78f, b1[1] * 0.92f, b1[2] * 0.7f});
        float[] ct = U.color(a, "color_tallos"); String cs = ct != null ? U.hex(ct) : "#4a3a2c";
        Object[][] parts = {{stems, cs, "_tallos", 0.9}, {lv[0], c1, "_hojas1", 0.7}, {lv[1], c2, "_hojas2", 0.7}};
        for (Object[] p : parts) { MB mb = (MB) p[0]; if (mb.tris() == 0) continue;
            JSONObject args = new JSONObject().put("nombre", nombre + p[2]).put("color", p[1]).put("rugosidad", p[3]).put("metalico", 0.0).put("posicion", new JSONArray(new double[]{c[0], c[1], c[2]}));
            JSONObject r = Tk.INSTANCE.addNew(mb.m, "hiedra", "generado", null, new Args(args), "hiedra", null); ids.put(r.optString("id")); }
        return new JSONObject().put("objetos", ids).put("hojas", count).put("cara", cara).put("triangulos", stems.tris() + lv[0].tris() + lv[1].tris()).put("nota", "Para muros que no son cajas alineadas con los ejes, usa vegetacion_dispersar con junto_a o decal_crear tipo musgo.");
    }
}
