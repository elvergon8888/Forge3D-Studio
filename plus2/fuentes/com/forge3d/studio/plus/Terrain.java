package com.forge3d.studio.plus;

import com.forge3d.studio.engine.Mesh;
import com.forge3d.studio.engine.SceneObject;
import com.forge3d.studio.mcp.AppModel;
import com.forge3d.studio.mcp.Args;
import com.forge3d.studio.mcp.Tk;
import com.forge3d.studio.mcp.ToolError;
import java.util.HashMap;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Terrenos por mapa de alturas: generacion, erosion, esculpido y consulta de altura. */
public final class Terrain {
    private Terrain() {}
    public static final String[] TIPOS = {"colinas", "montanas", "dunas", "meseta", "isla", "llanura"};

    public static final class Field { public String id; public int n; public float sx, sz; public float[] h; }
    private static final HashMap<String, Field> fields = new HashMap<String, Field>();
    public static Field get(String id) { synchronized (fields) { return fields.get(id); } }

    // ---------------- consulta ----------------
    public static float heightLocal(Field f, float x, float z) {
        float fx = U.clamp((x / f.sx + 0.5f) * (f.n - 1), 0f, f.n - 1.001f), fz = U.clamp((z / f.sz + 0.5f) * (f.n - 1), 0f, f.n - 1.001f);
        int ix = (int) fx, iz = (int) fz; float tx = fx - ix, tz = fz - iz; int n = f.n;
        float a = f.h[iz * n + ix], b = f.h[iz * n + ix + 1], c = f.h[(iz + 1) * n + ix], d = f.h[(iz + 1) * n + ix + 1];
        return U.lerp(U.lerp(a, b, tx), U.lerp(c, d, tx), tz);
    }
    public static float[] normalLocal(Field f, float x, float z) {
        float e = Math.max(f.sx, f.sz) / (f.n - 1);
        float hl = heightLocal(f, x - e, z), hr = heightLocal(f, x + e, z), hd = heightLocal(f, x, z - e), hu = heightLocal(f, x, z + e);
        return U.norm3(hl - hr, 2f * e, hd - hu);
    }
    public static boolean inside(Field f, float x, float z) { return Math.abs(x) <= f.sx * 0.5f && Math.abs(z) <= f.sz * 0.5f; }

    /** Altura y normal en el mundo (considera posicion/escala del objeto; sin rotacion). null si queda fuera. */
    public static float[] worldQuery(SceneObject o, Field f, float wx, float wz) {
        float[] p = o.getPosition(), s = o.getScale();
        float lx = (wx - p[0]) / (s[0] == 0 ? 1 : s[0]), lz = (wz - p[2]) / (s[2] == 0 ? 1 : s[2]);
        if (!inside(f, lx, lz)) return null;
        float[] n = normalLocal(f, lx, lz);
        return new float[]{p[1] + heightLocal(f, lx, lz) * s[1], n[0], n[1], n[2]};
    }

    // ---------------- generacion ----------------
    private static float base(String tipo, float x, float z, float freq, int oct, float gain, int seed) {
        if (tipo.equals("montanas")) {
            float s = 0, a = 0.5f, w = 1f, f = freq;
            for (int i = 0; i < oct; i++) {
                float n = U.vnoise(x * f, z * f, seed + i * 13); n = 1f - Math.abs(2f * n - 1f); n *= n; n *= w; w = U.clamp(n * 2f, 0f, 1f);
                s += n * a; a *= gain; f *= 2.05f;
            }
            return s;
        } else if (tipo.equals("dunas")) {
            float wx = U.fbm(x * freq * 0.7f, z * freq * 0.7f, 3, seed) * 2.2f;
            float t = (x * 0.8f + z * 0.6f) * freq * 2.2f + wx;
            float ph = t - (float) Math.floor(t);
            float crest = ph < 0.7f ? ph / 0.7f : (1f - ph) / 0.3f;
            return crest * 0.8f + U.fbm(x * freq * 3f, z * freq * 3f, 3, seed + 5) * 0.2f;
        } else if (tipo.equals("meseta")) {
            float n = U.fbm(x * freq, z * freq, oct, seed);
            float k = 4f, t = n * k, fl = (float) Math.floor(t), fr = t - fl;
            return (fl + U.smooth(0.35f, 0.65f, fr)) / k;
        } else if (tipo.equals("llanura")) {
            return U.fbm(x * freq, z * freq, Math.max(2, oct - 2), seed) * 0.35f;
        } else { // colinas / isla
            float s = 0, a = 0.5f, f = freq, nrm = 0;
            for (int i = 0; i < oct; i++) { s += a * U.vnoise(x * f, z * f, seed + i * 17); nrm += a; a *= gain; f *= 2f; }
            float v = s / nrm; return v * v * (1.4f - 0.4f * v);
        }
    }

    public static void hydraulic(float[] h, int n, int drops, long seed) {
        Random r = new Random(seed);
        final float inertia = 0.05f, capK = 4f, minSlope = 0.01f, dep = 0.3f, ero = 0.3f, evap = 0.01f, grav = 4f;
        for (int d = 0; d < drops; d++) {
            float px = r.nextFloat() * (n - 2), py = r.nextFloat() * (n - 2), dx = 0, dy = 0, speed = 1f, water = 1f, sed = 0f;
            for (int st = 0; st < 30; st++) {
                int ix = (int) px, iy = (int) py; float fx = px - ix, fy = py - iy;
                int i0 = iy * n + ix;
                float h00 = h[i0], h10 = h[i0 + 1], h01 = h[i0 + n], h11 = h[i0 + n + 1];
                float gx = (h10 - h00) * (1 - fy) + (h11 - h01) * fy, gy = (h01 - h00) * (1 - fx) + (h11 - h10) * fx;
                float hh = h00 * (1 - fx) * (1 - fy) + h10 * fx * (1 - fy) + h01 * (1 - fx) * fy + h11 * fx * fy;
                dx = dx * inertia - gx * (1 - inertia); dy = dy * inertia - gy * (1 - inertia);
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                if (len < 1e-6f) { float ang = r.nextFloat() * 6.2832f; dx = (float) Math.cos(ang); dy = (float) Math.sin(ang); } else { dx /= len; dy /= len; }
                px += dx; py += dy;
                if (px < 0 || px >= n - 1 || py < 0 || py >= n - 1) break;
                int jx = (int) px, jy = (int) py; float gx2 = px - jx, gy2 = py - jy; int j0 = jy * n + jx;
                float nh = h[j0] * (1 - gx2) * (1 - gy2) + h[j0 + 1] * gx2 * (1 - gy2) + h[j0 + n] * (1 - gx2) * gy2 + h[j0 + n + 1] * gx2 * gy2;
                float dh = nh - hh;
                float cap = Math.max(-dh, minSlope) * speed * water * capK;
                if (sed > cap || dh > 0) {
                    float amt = dh > 0 ? Math.min(dh, sed) : (sed - cap) * dep; sed -= amt;
                    h[i0] += amt * (1 - fx) * (1 - fy); h[i0 + 1] += amt * fx * (1 - fy); h[i0 + n] += amt * (1 - fx) * fy; h[i0 + n + 1] += amt * fx * fy;
                } else {
                    float amt = Math.min((cap - sed) * ero, -dh); sed += amt;
                    h[i0] -= amt * (1 - fx) * (1 - fy); h[i0 + 1] -= amt * fx * (1 - fy); h[i0 + n] -= amt * (1 - fx) * fy; h[i0 + n + 1] -= amt * fx * fy;
                }
                speed = (float) Math.sqrt(Math.max(0.01f, speed * speed - dh * grav)); water *= (1f - evap);
            }
        }
    }
    public static void thermal(float[] h, int n, int iters, float talus) {
        float[] dl = new float[n * n];
        int[] ox = {1, -1, 0, 0}, oy = {0, 0, 1, -1};
        for (int it = 0; it < iters; it++) {
            java.util.Arrays.fill(dl, 0f);
            for (int y = 1; y < n - 1; y++) for (int x = 1; x < n - 1; x++) {
                int i = y * n + x;
                for (int k = 0; k < 4; k++) {
                    int j = (y + oy[k]) * n + (x + ox[k]); float d = h[i] - h[j];
                    if (d > talus) { float a = 0.2f * (d - talus); dl[i] -= a; dl[j] += a; }
                }
            }
            for (int i = 0; i < n * n; i++) h[i] += dl[i];
        }
    }
    private static void normalize01(float[] h) {
        float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
        for (float v : h) { if (v < mn) mn = v; if (v > mx) mx = v; }
        float r = Math.max(1e-6f, mx - mn);
        for (int i = 0; i < h.length; i++) h[i] = (h[i] - mn) / r;
    }

    public static Mesh buildMesh(Field f) {
        Mesh m = new Mesh(); int n = f.n; float dx = f.sx / (n - 1), dz = f.sz / (n - 1);
        float[] nx = new float[n * n], ny = new float[n * n], nz = new float[n * n];
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            float hl = f.h[j * n + Math.max(0, i - 1)], hr = f.h[j * n + Math.min(n - 1, i + 1)], hd = f.h[Math.max(0, j - 1) * n + i], hu = f.h[Math.min(n - 1, j + 1) * n + i];
            float sxd = (i == 0 || i == n - 1) ? dx : 2 * dx, szd = (j == 0 || j == n - 1) ? dz : 2 * dz;
            float[] q = U.norm3((hl - hr) / sxd, 1f, (hd - hu) / szd); int k = j * n + i; nx[k] = q[0]; ny[k] = q[1]; nz[k] = q[2];
        }
        for (int j = 0; j < n - 1; j++) for (int i = 0; i < n - 1; i++) {
            int a = j * n + i, b = (j + 1) * n + i, c = j * n + i + 1, d = (j + 1) * n + i + 1;
            float x0 = (i / (float) (n - 1) - 0.5f) * f.sx, x1 = ((i + 1) / (float) (n - 1) - 0.5f) * f.sx, z0 = (j / (float) (n - 1) - 0.5f) * f.sz, z1 = ((j + 1) / (float) (n - 1) - 0.5f) * f.sz;
            m.addTriangleSmooth(x0, f.h[a], z0, nx[a], ny[a], nz[a], x0, f.h[b], z1, nx[b], ny[b], nz[b], x1, f.h[c], z0, nx[c], ny[c], nz[c]);
            m.addTriangleSmooth(x1, f.h[c], z0, nx[c], ny[c], nz[c], x0, f.h[b], z1, nx[b], ny[b], nz[b], x1, f.h[d], z1, nx[d], ny[d], nz[d]);
        }
        return m;
    }

    // ---------------- herramientas ----------------
    /** Genera el campo de alturas (sin tocar la escena). */
    public static Field generateField(String tipo, float sx, float sz, int n, float alt, int seed, float feature, int oct, float gain, float borde,
                                      int drops, int th, float talusDeg, float exp, float base0) {
        float freq = Math.max(sx, sz) / feature;
        float[] hh = new float[n * n];
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            float x = i / (float) (n - 1), z = j / (float) (n - 1);
            float v = base(tipo, x + seed * 0.37f, z - seed * 0.21f, freq, oct, gain, seed);
            if (borde > 0f) {
                float r = (float) Math.sqrt((x - 0.5f) * (x - 0.5f) + (z - 0.5f) * (z - 0.5f)) * 2f;
                float edge = tipo.equals("isla") ? (1f - U.smooth(0.35f, 0.98f, r)) : Math.min(U.smooth(0f, 0.18f, Math.min(x, 1f - x)), U.smooth(0f, 0.18f, Math.min(z, 1f - z)));
                v *= U.lerp(1f, edge, borde);
            }
            hh[j * n + i] = v;
        }
        normalize01(hh);
        if (drops > 0) hydraulic(hh, n, drops, seed * 7919L);
        if (th > 0) { float cell = Math.max(sx, sz) / (n - 1); float talus = (float) Math.tan(Math.toRadians(talusDeg)) * cell / alt; thermal(hh, n, th, talus); }
        if (drops > 0 || th > 0) normalize01(hh);
        Field f = new Field(); f.n = n; f.sx = sx; f.sz = sz; f.h = hh;
        for (int i = 0; i < hh.length; i++) hh[i] = base0 + (float) Math.pow(hh[i], exp) * alt;
        return f;
    }

    public static JSONObject create(JSONObject a) throws Exception {
        String tipo = U.strOr(a, "colinas", "tipo");
        boolean okT = false; for (String t : TIPOS) if (t.equals(tipo)) okT = true;
        if (!okT) throw new ToolError("Tipo de terreno desconocido: " + tipo, "Tipos: " + ToolsPlus.join(TIPOS));
        float sx = U.clamp(U.num(a, 100f, "ancho", "tamano_x"), 2f, 5000f), sz = U.clamp(U.num(a, sx, "largo", "tamano_z"), 2f, 5000f);
        int n = U.integer(a, 129, "resolucion"); n = Math.max(17, Math.min(385, n));
        float alt = U.clamp(U.num(a, 20f, "altura"), 0.1f, 3000f);
        int seed = U.integer(a, 1, "semilla");
        float feature = Math.max(2f, U.num(a, Math.max(sx, sz) / 3f, "escala_rasgos"));
        int oct = Math.max(1, Math.min(8, U.integer(a, 6, "octavas")));
        float gain = U.clamp(U.num(a, 0.5f, "rugosidad"), 0.2f, 0.9f);
        float borde = U.clamp(U.num(a, tipo.equals("isla") ? 1f : 0f, "borde"), 0f, 1f);
        int drops = Math.max(0, Math.min(400000, U.integer(a, 0, "erosion_hidraulica")));
        int th = Math.max(0, Math.min(60, U.integer(a, 0, "erosion_termica")));
        Field f = generateField(tipo, sx, sz, n, alt, seed, feature, oct, gain, borde, drops, th, U.clamp(U.num(a, 35f, "talud_grados"), 10f, 60f),
            U.num(a, 1f, "contraste_relieve"), U.num(a, 0f, "elevacion_base"));
        float[] hh = f.h;
        Mesh mesh = buildMesh(f);
        JSONObject args = new JSONObject(a.toString());
        if (!args.has("color") && !args.has("colour")) args.put("color", "#6e8f45");
        if (!args.has("rugosidad") && !args.has("roughness")) args.put("rugosidad", 0.95);
        if (!args.has("metalico") && !args.has("metallic")) args.put("metalico", 0.0);
        JSONObject r = Tk.INSTANCE.addNew(mesh, "terreno", "generado", null, new Args(args), "terreno_crear", null);
        f.id = r.optString("id", null);
        if (f.id == null) throw new ToolError("No se pudo obtener el id del terreno", null);
        synchronized (fields) { fields.put(f.id, f); }
        float mn = 1e9f, mx = -1e9f; for (float v : hh) { if (v < mn) mn = v; if (v > mx) mx = v; }
        r.put("terreno", new JSONObject().put("tipo", tipo).put("tamano", U.jarr(new float[]{sx, sz})).put("resolucion", n).put("altura_min", mn).put("altura_max", mx)
            .put("triangulos", mesh.getTriangleCount()).put("erosion_hidraulica", drops).put("erosion_termica", th)
            .put("nota", "Centrado en su posición; usa terreno_altura / apoyar_en_terreno / vegetacion_dispersar con este id."));
        return r;
    }

    private static Field need(String id, SceneObject[] out) throws Exception {
        if (id == null) throw new ToolError("Falta el id del terreno", null);
        Field f = get(id);
        SceneObject o = AppModel.INSTANCE.getScene().byId(id);
        if (f == null || o == null) throw new ToolError("'" + id + "' no es un terreno creado con terreno_crear", "Crea uno con terreno_crear");
        out[0] = o; return f;
    }

    public static JSONObject sculpt(JSONObject a) throws Exception {
        String id = U.str(a, "id", "terreno_id");
        String modo = U.strOr(a, "subir", "modo");
        float r = Math.max(0.1f, U.num(a, 5f, "radio")), fuerza = U.num(a, 1f, "fuerza");
        int seed = U.integer(a, 1, "semilla");
        JSONArray pts = U.arr(a, "trazo", "puntos");
        float[] one = U.vec(a, 2, "centro", "xz");
        if (pts == null && one == null) throw new ToolError("Indica centro [x,z] o trazo [[x,z],...] en coordenadas del mundo", null);
        synchronized (AppModel.INSTANCE.getLock()) {
            SceneObject[] ob = new SceneObject[1]; Field f = need(id, ob); SceneObject o = ob[0];
            float[] p = o.getPosition(), s = o.getScale();
            AppModel.INSTANCE.checkpoint("terreno_esculpir");
            int count = 0;
            int np = pts != null ? Math.min(pts.length(), 200) : 1;
            Float target = U.num(a, "altura_objetivo");
            for (int k = 0; k < np; k++) {
                float wx, wz;
                if (pts != null) { JSONArray q = pts.optJSONArray(k); if (q == null || q.length() < 2) continue; wx = (float) q.optDouble(0); wz = (float) q.optDouble(1); }
                else { wx = one[0]; wz = one[1]; }
                float cx = (wx - p[0]) / s[0], cz = (wz - p[2]) / s[2];
                brush(f, modo, cx, cz, r / s[0], fuerza / (s[1] == 0 ? 1 : s[1]), target == null ? null : Float.valueOf((target - p[1]) / s[1]), seed + k);
                count++;
            }
            o.setMesh(buildMesh(f));
            AppModel.INSTANCE.notifyChanged();
            return new JSONObject().put("id", id).put("modo", modo).put("aplicaciones", count);
        }
    }
    private static void brush(Field f, String modo, float cx, float cz, float r, float fuerza, Float target, int seed) throws Exception {
        int n = f.n; float cellX = f.sx / (n - 1), cellZ = f.sz / (n - 1);
        int i0 = Math.max(0, (int) Math.floor((cx - r) / cellX + (n - 1) / 2f)), i1 = Math.min(n - 1, (int) Math.ceil((cx + r) / cellX + (n - 1) / 2f));
        int j0 = Math.max(0, (int) Math.floor((cz - r) / cellZ + (n - 1) / 2f)), j1 = Math.min(n - 1, (int) Math.ceil((cz + r) / cellZ + (n - 1) / 2f));
        float tgt = target != null ? target : heightLocal(f, cx, cz);
        float[] copy = null;
        if (modo.equals("suavizar")) copy = f.h.clone();
        for (int j = j0; j <= j1; j++) for (int i = i0; i <= i1; i++) {
            float x = (i / (float) (n - 1) - 0.5f) * f.sx, z = (j / (float) (n - 1) - 0.5f) * f.sz;
            float d = (float) Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz)); if (d >= r) continue;
            float t = 1f - d / r, w = t * t * (3f - 2f * t); int k = j * n + i;
            if (modo.equals("subir")) f.h[k] += fuerza * w;
            else if (modo.equals("bajar")) f.h[k] -= fuerza * w;
            else if (modo.equals("aplanar")) f.h[k] = U.lerp(f.h[k], tgt, U.clamp(Math.abs(fuerza) * w, 0f, 1f));
            else if (modo.equals("suavizar")) {
                float s = 0; int c = 0;
                for (int dj = -1; dj <= 1; dj++) for (int di = -1; di <= 1; di++) { int ii = i + di, jj = j + dj; if (ii < 0 || jj < 0 || ii >= n || jj >= n) continue; s += copy[jj * n + ii]; c++; }
                f.h[k] = U.lerp(f.h[k], s / c, U.clamp(Math.abs(fuerza) * w, 0f, 1f));
            }
            else if (modo.equals("ruido")) f.h[k] += (U.vnoise(x * 0.6f, z * 0.6f, seed) - 0.5f) * 2f * fuerza * w;
            else throw new ToolError("Modo desconocido: " + modo, "Modos: subir, bajar, aplanar, suavizar, ruido");
        }
    }

    public static JSONObject erode(JSONObject a) throws Exception {
        String id = U.str(a, "id", "terreno_id");
        int drops = Math.max(0, Math.min(400000, U.integer(a, 30000, "hidraulica", "erosion_hidraulica")));
        int th = Math.max(0, Math.min(60, U.integer(a, 0, "termica", "erosion_termica")));
        synchronized (AppModel.INSTANCE.getLock()) {
            SceneObject[] ob = new SceneObject[1]; Field f = need(id, ob); SceneObject o = ob[0];
            AppModel.INSTANCE.checkpoint("terreno_erosionar");
            float mn = 1e9f, mx = -1e9f; for (float v : f.h) { if (v < mn) mn = v; if (v > mx) mx = v; }
            float range = Math.max(1e-4f, mx - mn);
            float[] hn = new float[f.h.length]; for (int i = 0; i < hn.length; i++) hn[i] = (f.h[i] - mn) / range;
            if (drops > 0) hydraulic(hn, f.n, drops, U.integer(a, 11, "semilla") * 104729L);
            if (th > 0) { float cell = Math.max(f.sx, f.sz) / (f.n - 1); float talus = (float) Math.tan(Math.toRadians(U.clamp(U.num(a, 35f, "talud_grados"), 10f, 60f))) * cell / range; thermal(hn, f.n, th, talus); }
            for (int i = 0; i < hn.length; i++) f.h[i] = mn + hn[i] * range;
            o.setMesh(buildMesh(f)); AppModel.INSTANCE.notifyChanged();
            return new JSONObject().put("id", id).put("hidraulica", drops).put("termica", th);
        }
    }

    public static JSONObject heights(JSONObject a) throws Exception {
        String id = U.str(a, "id", "terreno_id"); JSONArray pts = U.arr(a, "puntos");
        if (pts == null) throw new ToolError("Indica puntos [[x,z],...] en coordenadas del mundo", null);
        synchronized (AppModel.INSTANCE.getLock()) {
            SceneObject[] ob = new SceneObject[1]; Field f = need(id, ob); SceneObject o = ob[0];
            JSONArray out = new JSONArray();
            for (int k = 0; k < Math.min(pts.length(), 500); k++) {
                JSONArray q = pts.optJSONArray(k); if (q == null || q.length() < 2) continue;
                float[] r = worldQuery(o, f, (float) q.optDouble(0), (float) q.optDouble(1));
                JSONObject e = new JSONObject().put("x", q.optDouble(0)).put("z", q.optDouble(1));
                if (r == null) e.put("fuera", true); else { e.put("y", r[0]); e.put("normal", U.jarr(new float[]{r[1], r[2], r[3]})); e.put("pendiente_grados", Math.toDegrees(Math.acos(U.clamp(r[2], -1f, 1f)))); }
                out.put(e);
            }
            return new JSONObject().put("puntos", out);
        }
    }

    public static JSONObject place(JSONObject a) throws Exception {
        String id = U.str(a, "terreno_id", "id"); JSONArray ids = U.arr(a, "objetos", "ids");
        float off = U.num(a, 0f, "desplazamiento_y");
        if (ids == null) throw new ToolError("Indica objetos [id,...]", null);
        synchronized (AppModel.INSTANCE.getLock()) {
            SceneObject[] ob = new SceneObject[1]; Field f = need(id, ob); SceneObject t = ob[0];
            AppModel.INSTANCE.checkpoint("apoyar_en_terreno");
            JSONArray done = new JSONArray(); JSONArray fuera = new JSONArray();
            for (int k = 0; k < ids.length(); k++) {
                SceneObject o = AppModel.INSTANCE.getScene().byId(String.valueOf(ids.opt(k)));
                if (o == null || o == t) continue;
                float[] p = o.getPosition(); float[] q = worldQuery(t, f, p[0], p[2]);
                if (q == null) { fuera.put(o.getId()); continue; }
                float[] wb = new float[6]; o.worldBounds(wb);
                p[1] = p[1] + (q[0] - wb[1]) + off; done.put(o.getId());
            }
            AppModel.INSTANCE.notifyChanged();
            return new JSONObject().put("apoyados", done).put("fuera_del_terreno", fuera);
        }
    }
}
