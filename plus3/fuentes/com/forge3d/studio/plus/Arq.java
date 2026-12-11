package com.forge3d.studio.plus;

import com.forge3d.studio.mcp.AppModel;
import com.forge3d.studio.mcp.Args;
import com.forge3d.studio.mcp.Tk;
import com.forge3d.studio.mcp.ToolError;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Generadores de arquitectura gotica/medieval procedural. Todo se construye en el plano local y se orienta con 'giro'. */
public final class Arq {
    private Arq() {}
    static final String STONE = "#8d887c";

    // =====================================================================
    //  utilidades comunes
    // =====================================================================
    /** Crea un objeto en la escena desde un MB. Devuelve su id. */
    public static List<MB> TEST_SINK = null;
    static String emit(MB mb, JSONObject a, String suffix, String color, double rough, double metal, Float opac, float[] emis) throws Exception {
        if (mb.tris() == 0) return null;
        if (TEST_SINK != null) { TEST_SINK.add(mb); return "t" + TEST_SINK.size(); }
        JSONObject args = new JSONObject();
        for (String k : new String[]{"posicion", "rotacion", "escala"}) if (a.has(k)) args.put(k, a.get(k));
        String base = U.strOr(a, "pieza", "nombre");
        args.put("nombre", base + (suffix.length() > 0 ? "_" + suffix : ""));
        args.put("color", color).put("rugosidad", rough).put("metalico", metal);
        if (opac != null) args.put("opacidad", opac);
        if (emis != null) args.put("emision", new JSONArray(new double[]{emis[0], emis[1], emis[2]}));
        JSONObject r = Tk.INSTANCE.addNew(mb.m, "pieza", "generado", null, new Args(args), "arquitectura", null);
        return r.optString("id", null);
    }
    static JSONObject done(String tipo, Map<String, String> ids, int tris, JSONObject a, Object extra) throws Exception {
        JSONObject o = new JSONObject(); JSONArray arr = new JSONArray();
        JSONObject byName = new JSONObject();
        for (Map.Entry<String, String> e : ids.entrySet()) { if (e.getValue() == null) continue; arr.put(e.getValue()); byName.put(e.getKey(), e.getValue()); }
        o.put("pieza", tipo).put("objetos", arr).put("por_parte", byName).put("triangulos", tris);
        // textura automatica opcional sobre la parte de piedra
        String tex = U.str(a, "textura");
        if (tex != null && ids.get("piedra") != null) {
            JSONObject t = new JSONObject().put("id", ids.get("piedra")).put("preset", tex).put("escala_m", U.num(a, 2f, "escala_textura"));
            try { PbrMat.apply(t); o.put("textura", tex); } catch (Exception e) { o.put("aviso_textura", String.valueOf(e.getMessage())); }
        }
        if (extra != null) o.put("detalle", extra);
        return o;
    }
    static float yaw(JSONObject a) { return U.num(a, 0f, "giro"); }
    static int[] budget(JSONObject a, int def) { return new int[]{U.integer(a, def, "max_triangulos")}; }
    /** Posicion mundial de un punto local (aplica giro y posicion). */
    static float[] toWorld(JSONObject a, float lx, float ly, float lz) {
        double r = Math.toRadians(yaw(a)); float c = (float) Math.cos(r), s = (float) Math.sin(r);
        float[] p = U.vec(a, 3, "posicion"); if (p == null) p = new float[]{0, 0, 0};
        return new float[]{p[0] + c * lx + s * lz, p[1] + ly, p[2] - s * lx + c * lz};
    }

    // ---------------- curvas de arco ----------------
    static float factorOf(String tipo, float def) {
        if (tipo == null) return def;
        if (tipo.equals("redondo")) return 0.5f; if (tipo.equals("ojival")) return 1.0f; if (tipo.equals("lanceolado")) return 1.5f;
        if (tipo.equals("rebajado")) return 0.7f; if (tipo.equals("tudor")) return 0.62f; return def;
    }
    /** Rise (altura sobre el arranque) del arco de luz w con factor f. */
    static float rise(float w, float f) { float R = Math.max(0.5f, f) * w, a = w / 2f, cL = R - a; return (float) (R * Math.sin(Math.acos(Math.min(1f, cL / R)))); }
    /** Polilinea (x,y) del arco: radio R=f*w+off, arranque y0, 2n+1 puntos de izquierda a derecha. z fijo. */
    static List<float[]> archCurve(float w, float f, float y0, int n, float off, float z) {
        float R0 = Math.max(0.5f, f) * w, a = w / 2f, cL = R0 - a, R = R0 + off;
        double amax = Math.acos(Math.min(1f, cL / R));
        List<float[]> left = new ArrayList<float[]>();
        for (int i = 0; i <= n; i++) { double al = amax * i / n; left.add(new float[]{(float) (cL - R * Math.cos(al)), (float) (y0 + R * Math.sin(al)), z}); }
        List<float[]> all = new ArrayList<float[]>(left);
        for (int i = n - 1; i >= 0; i--) { float[] p = left.get(i); all.add(new float[]{-p[0], p[1], z}); }
        return all;
    }
    /** Altura del intradós en x. */
    static float archY(float w, float f, float y0, float x) {
        float R0 = Math.max(0.5f, f) * w, a = w / 2f, cL = R0 - a; float xa = Math.min(Math.abs(x), a);
        double c = Math.max(-1.0, Math.min(1.0, (cL - xa) / R0)); return (float) (y0 + R0 * Math.sin(Math.acos(c)));
    }
    static List<float[]> withZ(List<float[]> p, float z) { List<float[]> o = new ArrayList<float[]>(); for (float[] q : p) o.add(new float[]{q[0], q[1], z}); return o; }
    /** Anillo de arco (sillería) con perfil rectangular barrido: espesor t, profundidad d. */
    static void archRing(MB mb, float w, float f, float y0, float t, float d, int n, float z) {
        List<float[]> path = archCurve(w, f, y0, n, t / 2f, z);
        mb.sweepRect(path, t, d, MB.v(0, 0, 1), true);
    }

    // =====================================================================
    //  ARCO GOTICO (con o sin muro)
    // =====================================================================
    public static JSONObject arco(JSONObject a) throws Exception {
        float w = U.clamp(U.num(a, 3f, "ancho"), 0.3f, 40f), f = factorOf(U.str(a, "tipo"), U.num(a, 1.0f, "factor"));
        float y0 = U.clamp(U.num(a, 2.2f, "altura_arranque"), 0f, 40f), t = U.clamp(U.num(a, 0.35f, "grosor_arco"), 0.05f, 4f), d = U.clamp(U.num(a, 0.6f, "profundidad"), 0.05f, 10f);
        int n = Math.max(4, Math.min(32, U.integer(a, 12, "segmentos")));
        MB mb = new MB(yaw(a)); float aw = w / 2f; float riseIn = rise(w, f);
        boolean muro = U.bool(a, false, "muro");
        if (!muro) {
            archRing(mb, w, f, y0, t, d, n, 0f);
            mb.box(-aw - t / 2f, y0 / 2f, 0, t, y0, d); mb.box(aw + t / 2f, y0 / 2f, 0, t, y0, d);
        } else {
            float H = U.num(a, y0 + riseIn + t + 1.2f, "muro_alto"), W = U.num(a, w + 2 * t + 2f, "muro_ancho"); float hw = W / 2f; float z1 = d / 2f, z0 = -d / 2f;
            List<float[]> cin = archCurve(w, f, y0, n, 0f, 0f);
            float[] front = {0, 0, 1}, back = {0, 0, -1};
            for (int s = 0; s < 2; s++) {
                float z = s == 0 ? z1 : z0; float[] nd = s == 0 ? front : back;
                mb.quadDir(MB.v(-hw, 0, z), MB.v(-aw, 0, z), MB.v(-aw, H, z), MB.v(-hw, H, z), nd);
                mb.quadDir(MB.v(aw, 0, z), MB.v(hw, 0, z), MB.v(hw, H, z), MB.v(aw, H, z), nd);
                for (int i = 0; i < cin.size() - 1; i++) { float[] p = cin.get(i), q = cin.get(i + 1); mb.quadDir(MB.v(p[0], p[1], z), MB.v(q[0], q[1], z), MB.v(q[0], H, z), MB.v(p[0], H, z), nd); }
            }
            // jambas, intradós, laterales y coronación
            mb.quadDir(MB.v(-aw, 0, z0), MB.v(-aw, 0, z1), MB.v(-aw, y0, z1), MB.v(-aw, y0, z0), MB.v(1, 0, 0));
            mb.quadDir(MB.v(aw, 0, z0), MB.v(aw, 0, z1), MB.v(aw, y0, z1), MB.v(aw, y0, z0), MB.v(-1, 0, 0));
            for (int i = 0; i < cin.size() - 1; i++) { float[] p = cin.get(i), q = cin.get(i + 1); mb.quadDir(MB.v(p[0], p[1], z0), MB.v(q[0], q[1], z0), MB.v(q[0], q[1], z1), MB.v(p[0], p[1], z1), MB.v(0, -1, 0)); }
            mb.quadDir(MB.v(-hw, H, z0), MB.v(hw, H, z0), MB.v(hw, H, z1), MB.v(-hw, H, z1), MB.v(0, 1, 0));
            mb.quadDir(MB.v(-hw, 0, z0), MB.v(-hw, H, z0), MB.v(-hw, H, z1), MB.v(-hw, 0, z1), MB.v(-1, 0, 0));
            mb.quadDir(MB.v(hw, 0, z0), MB.v(hw, H, z0), MB.v(hw, H, z1), MB.v(hw, 0, z1), MB.v(1, 0, 0));
            mb.quadDir(MB.v(-hw, 0, z0), MB.v(hw, 0, z0), MB.v(hw, 0, z1), MB.v(-hw, 0, z1), MB.v(0, -1, 0));
        }
        float[] cc = U.color(a, "color"); String col = cc != null ? U.hex(cc) : STONE;
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); ids.put("piedra", emit(mb, a, "arco", col, 0.9, 0.0, null, null));
        return done("arco_gotico", ids, mb.tris(), a, new JSONObject().put("altura_total", y0 + riseIn + (muro ? 0 : t)).put("elevacion_arco", riseIn));
    }

    // =====================================================================
    //  VENTANA GOTICA con traceria y vidrieras
    // =====================================================================
    static final String[][] PALETAS = {
        {"#b3202a", "#1f3f9c", "#d9902b", "#2f7d46", "#6a2c91"},   // medieval
        {"#d9602b", "#e0a030", "#c03030", "#e8c050", "#a04020"},   // cálida
        {"#2a5aa8", "#3a8aa8", "#6a4aa8", "#2a8a7a", "#8aaad0"}};  // fría
    static void polyGlass(MB[] g, int idx, List<float[]> ring, float cx, float cy, float z) {
        // abanico convexo desde (cx,cy)
        float[] c = {cx, cy, z}; g[idx].fan(c, ring, true, MB.v(0, 0, 1)); g[idx].fan(c, ring, true, MB.v(0, 0, -1));
    }
    public static JSONObject ventana(JSONObject a) throws Exception {
        float w = U.clamp(U.num(a, 1.2f, "ancho"), 0.3f, 12f), H = U.clamp(U.num(a, 3.2f, "alto"), 0.6f, 30f), f = factorOf(U.str(a, "tipo"), U.num(a, 1.0f, "factor"));
        float t = U.clamp(U.num(a, 0.16f, "grosor_marco"), 0.04f, 1f), d = U.clamp(U.num(a, 0.35f, "profundidad"), 0.08f, 3f);
        int lights = Math.max(1, Math.min(4, U.integer(a, 2, "luces"))); String trac = U.strOr(a, "oculo", "traceria"); boolean glass = U.bool(a, true, "vidrio");
        int seed = U.integer(a, 1, "semilla"); Random rnd = new Random(seed * 131L + 7);
        float rIn = rise(w, f); float y0 = Math.max(0.2f, H - rIn - t * 0.0f); float aw = w / 2f; float mw = t * 0.7f; int n = 12;
        MB stone = new MB(yaw(a)); float zc = 0f;
        archRing(stone, w, f, y0, t, d, n, zc);
        stone.box(-aw - t / 2f, y0 / 2f, zc, t, y0, d); stone.box(aw + t / 2f, y0 / 2f, zc, t, y0, d);
        stone.box(0, -0.06f, zc, w + 2 * t + 0.25f, 0.12f, d * 1.5f); // alféizar
        float lw = w / lights; float rs = rise(lw, 1.0f); float apexMain = y0 + rIn;
        // montantes
        for (int k = 1; k < lights; k++) { float x = -aw + k * lw; float top = archY(w, f, y0, x) - mw * 0.3f; stone.box(x, top / 2f, zc, mw, top, d * 0.8f); }
        // sub-arcos
        for (int i = 0; i < lights; i++) {
            float cx = -aw + (i + 0.5f) * lw;
            List<float[]> c = archCurve(lw - mw, 1.0f, y0, 8, mw / 2f, zc);
            List<float[]> sh = new ArrayList<float[]>(); for (float[] p : c) sh.add(new float[]{p[0] + cx, p[1], p[2]});
            stone.sweepRect(sh, mw, d * 0.8f, MB.v(0, 0, 1), true);
        }
        // oculo / trebol
        float ysa = y0 + rs; float gapV = apexMain - ysa; float rc = Math.max(0.05f, Math.min(0.5f * lw, (gapV - 2 * mw) / 2f * 0.92f)); float yc = ysa + mw + rc;
        List<float[]> oculoGlass = null;
        if (!trac.equals("ninguna") && gapV > 0.35f) {
            if (trac.equals("trebol")) {
                float rr = rc * 0.55f;
                for (int k = 0; k < 3; k++) { double ang = Math.PI / 2 + k * 2 * Math.PI / 3; float cx = (float) Math.cos(ang) * rc * 0.5f, cy2 = yc + (float) Math.sin(ang) * rc * 0.5f; List<float[]> circ = new ArrayList<float[]>(); for (int s = 0; s <= 16; s++) { double q = s * 2 * Math.PI / 16; circ.add(new float[]{cx + (float) Math.cos(q) * rr, cy2 + (float) Math.sin(q) * rr, zc}); } stone.sweepRect(circ, mw * 0.8f, d * 0.7f, MB.v(0, 0, 1), false); }
            } else {
                List<float[]> circ = new ArrayList<float[]>(); for (int s = 0; s <= 24; s++) { double q = s * 2 * Math.PI / 24; circ.add(new float[]{(float) Math.cos(q) * rc, yc + (float) Math.sin(q) * rc, zc}); }
                stone.sweepRect(circ, mw, d * 0.8f, MB.v(0, 0, 1), false);
                for (int s = 0; s < 6; s++) { double q = s * Math.PI / 3; List<float[]> sp = new ArrayList<float[]>(); sp.add(MB.v(0, yc, zc)); sp.add(MB.v((float) Math.cos(q) * rc, yc + (float) Math.sin(q) * rc, zc)); stone.sweepRect(sp, mw * 0.6f, d * 0.6f, MB.v(0, 0, 1), true); }
                oculoGlass = circ;
            }
        }
        float[] cc = U.color(a, "color"); String col = cc != null ? U.hex(cc) : STONE;
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>();
        ids.put("piedra", emit(stone, a, "marco", col, 0.9, 0.0, null, null));
        int tris = stone.tris();
        if (glass) {
            String[] pal = PALETAS[Math.max(0, Math.min(2, U.integer(a, 0, "paleta")))]; MB[] g = new MB[pal.length]; for (int i = 0; i < g.length; i++) g[i] = new MB(yaw(a));
            float zg = -d * 0.12f; int rows = Math.max(2, Math.round(y0 / 0.55f));
            for (int i = 0; i < lights; i++) {
                float cx = -aw + (i + 0.5f) * lw, x0 = cx - (lw - mw) / 2f, x1 = cx + (lw - mw) / 2f; float yb = 0.08f;
                for (int r = 0; r < rows; r++) {
                    float ya = yb + (y0 - yb) * r / rows, yb2 = yb + (y0 - yb) * (r + 1) / rows; int ci = (int) (rnd.nextFloat() * pal.length);
                    for (int s = 0; s < 2; s++) { float z = s == 0 ? zg : zg - 0.001f; float[] nd = s == 0 ? MB.v(0, 0, 1) : MB.v(0, 0, -1); g[ci].quadDir(MB.v(x0, ya, z), MB.v(x1, ya, z), MB.v(x1, yb2, z), MB.v(x0, yb2, z), nd); }
                }
                List<float[]> cap = archCurve(lw - mw, 1.0f, y0, 8, 0f, zg); List<float[]> capS = new ArrayList<float[]>(); for (float[] p : cap) capS.add(new float[]{p[0] + cx, p[1], p[2]});
                int ci = (int) (rnd.nextFloat() * pal.length); float[] c0 = {cx, y0, zg};
                g[ci].fan(c0, capS, false, MB.v(0, 0, 1)); g[ci].fan(c0, capS, false, MB.v(0, 0, -1));
            }
            if (oculoGlass != null) {
                int m = oculoGlass.size() - 1; for (int s = 0; s < m; s++) { int ci = (s / 4) % pal.length; float[] p = oculoGlass.get(s), q = oculoGlass.get((s + 1) % (m + 1)); float[] c0 = {0, yc, zg}; g[ci].triDir(c0, MB.v(p[0], p[1], zg), MB.v(q[0], q[1], zg), MB.v(0, 0, 1)); g[ci].triDir(c0, MB.v(p[0], p[1], zg), MB.v(q[0], q[1], zg), MB.v(0, 0, -1)); }
            }
            float glow = U.num(a, 0.0f, "emision"); boolean emi = U.bool(a, true, "emisivo");
            for (int i = 0; i < g.length; i++) {
                float[] sr = U.hexToSrgb(pal[i]); float[] lin = U.toLinear(sr);
                float[] em = emi ? new float[]{lin[0] * (glow > 0 ? glow : 0.6f), lin[1] * (glow > 0 ? glow : 0.6f), lin[2] * (glow > 0 ? glow : 0.6f)} : null;
                String id = emit(g[i], a, "vidrio" + (i + 1), pal[i], 0.1, 0.0, 0.72f, em);
                if (id != null) { ids.put("vidrio" + (i + 1), id); tris += g[i].tris(); }
            }
        }
        JSONArray luces = new JSONArray();
        if (U.bool(a, true, "luz")) {
            float[] lc = U.color(a, "luz_color"); if (lc == null) lc = U.hexToSrgb("#ffb45a");
            float inten = U.num(a, 1.2f, "luz_intensidad"), rad = U.num(a, 10f, "luz_alcance");
            float[][] offs = {{0, H * 0.55f, 0.9f}, {0, H * 0.55f, -0.9f}}; int nl = U.bool(a, true, "luz_interior") ? 2 : 1;
            for (int k = 0; k < nl; k++) {
                EnvFx.Light l = EnvFx.newLight("puntual"); l.pos = toWorld(a, offs[k][0], offs[k][1], offs[k][2]); l.color = U.toLinear(lc); l.intensity = inten * (k == 0 ? 1f : 0.7f); l.radius = rad; l.shadows = false;
                EnvFx.touchLight(l); luces.put(l.id);
            }
        }
        JSONObject ex = new JSONObject().put("luces_creadas", luces).put("nota", "mira hacia +Z local; usa 'giro' para orientarla");
        return done("ventana_gotica", ids, tris, a, ex);
    }

    // =====================================================================
    //  PUERTA DE MADERA con herrajes
    // =====================================================================
    public static JSONObject puerta(JSONObject a) throws Exception {
        float w = U.clamp(U.num(a, 1.6f, "ancho"), 0.4f, 8f), H = U.clamp(U.num(a, 2.7f, "alto"), 0.8f, 12f), th = U.clamp(U.num(a, 0.12f, "grosor"), 0.03f, 0.6f);
        int planks = Math.max(3, Math.min(16, U.integer(a, 7, "tablones"))); boolean ojival = U.bool(a, true, "ojival"); float f = factorOf(U.str(a, "tipo"), 1.0f);
        int seed = U.integer(a, 3, "semilla"); Random rnd = new Random(seed * 17L + 5);
        float rIn = ojival ? rise(w, f) : 0f; float y0 = H - rIn; float aw = w / 2f; float pw = w / planks;
        MB wood = new MB(yaw(a)), iron = new MB(yaw(a));
        for (int i = 0; i < planks; i++) {
            float cx = -aw + (i + 0.5f) * pw; float top = ojival ? archY(w, f, y0, cx) : H; top -= 0.03f; float h = Math.max(0.2f, top - 0.02f);
            wood.box(cx, 0.02f + h / 2f, (rnd.nextFloat() - 0.5f) * 0.012f, pw * 0.97f, h, th, 0f, 0.012f, rnd);
        }
        int bands = Math.max(2, Math.min(5, U.integer(a, 3, "bandas")));
        for (int b = 0; b < bands; b++) {
            float y = 0.35f + (y0 - 0.5f) * b / Math.max(1, bands - 1); float len = w * 0.9f;
            iron.box(0, y, th / 2f + 0.012f, len, 0.11f, 0.024f);
            iron.box(-aw + 0.06f, y, th / 2f + 0.02f, 0.15f, 0.16f, 0.03f); iron.box(aw - 0.06f, y, th / 2f + 0.02f, 0.15f, 0.16f, 0.03f);
            for (int s = 0; s < planks; s++) { float cx = -aw + (s + 0.5f) * pw; iron.box(cx, y, th / 2f + 0.03f, 0.04f, 0.04f, 0.03f); }
        }
        // aldaba
        float ry = Math.min(y0 * 0.55f, H * 0.5f); iron.box(aw * 0.45f, ry, th / 2f + 0.02f, 0.14f, 0.14f, 0.025f);
        List<float[]> ring = new ArrayList<float[]>(); for (int s = 0; s <= 14; s++) { double q = s * 2 * Math.PI / 14; ring.add(new float[]{aw * 0.45f + (float) Math.cos(q) * 0.07f, ry - 0.06f + (float) Math.sin(q) * 0.07f, th / 2f + 0.06f}); }
        iron.tube(ring, new float[]{0.011f}, 5, false);
        MB stone = new MB(yaw(a)); boolean marco = U.bool(a, true, "marco");
        if (marco) { float t = 0.3f, d = th + 0.5f; if (ojival) archRing(stone, w, f, y0, t, d, 12, 0f); else stone.box(0, H + t / 2f, 0, w + 2 * t, t, d); stone.box(-aw - t / 2f, y0 / 2f, 0, t, y0, d); stone.box(aw + t / 2f, y0 / 2f, 0, t, y0, d); }
        LinkedHashMap<String, String> ids = new LinkedHashMap<String, String>(); float[] cw = U.color(a, "color_madera"); float[] ci = U.color(a, "color_hierro"); float[] cs = U.color(a, "color");
        ids.put("madera", emit(wood, a, "madera", cw != null ? U.hex(cw) : "#5a3a22", 0.7, 0.0, null, null));
        ids.put("hierro", emit(iron, a, "herrajes", ci != null ? U.hex(ci) : "#2c2c30", 0.55, 0.85f, null, null));
        if (marco) ids.put("piedra", emit(stone, a, "marco", cs != null ? U.hex(cs) : STONE, 0.9, 0.0, null, null));
        return done("puerta_madera", ids, wood.tris() + iron.tris() + stone.tris(), a, null);
    }
}
