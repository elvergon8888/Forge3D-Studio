package com.forge3d.studio.plus;

import com.forge3d.studio.engine.Camera3D;
import com.forge3d.studio.engine.PngEncoder;
import com.forge3d.studio.engine.RenderSettings;
import com.forge3d.studio.mcp.AppModel;
import com.forge3d.studio.mcp.Args;
import com.forge3d.studio.mcp.Content;
import com.forge3d.studio.mcp.ToolError;
import com.forge3d.studio.mcp.ToolResult;
import com.forge3d.studio.mcp.ToolsRender;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Vistas de camara con nombre, recorridos con keyframes (spline) y captura de secuencias. */
public final class CamPlus {
    private CamPlus() {}
    private static final LinkedHashMap<String, float[]> views = new LinkedHashMap<String, float[]>(); // eye3,target3,fov
    private static boolean loaded = false;

    private static File store() { return new File(AppModel.INSTANCE.exportDir(), "vistas_camara.json"); }
    private static synchronized void load() {
        if (loaded) return; loaded = true;
        try {
            File f = store(); if (!f.exists()) return;
            java.io.FileInputStream in = new java.io.FileInputStream(f); byte[] b = new byte[(int) f.length()]; int n = 0; while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; } in.close();
            JSONObject o = new JSONObject(new String(b, "UTF-8"));
            Iterator<String> it = o.keys();
            while (it.hasNext()) { String k = it.next(); JSONArray a = o.getJSONArray(k); float[] v = new float[7]; for (int i = 0; i < 7; i++) v[i] = (float) a.optDouble(i, 0); views.put(k, v); }
        } catch (Throwable t) { }
    }
    private static synchronized void save() {
        try {
            JSONObject o = new JSONObject(); for (java.util.Map.Entry<String, float[]> e : views.entrySet()) o.put(e.getKey(), U.jarr(e.getValue()));
            FileOutputStream out = new FileOutputStream(store()); out.write(o.toString(1).getBytes("UTF-8")); out.close();
        } catch (Throwable t) { }
    }

    public static synchronized JSONObject view(JSONObject a) throws Exception {
        load();
        String acc = U.strOr(a, "listar", "accion"); String nombre = U.str(a, "nombre");
        if (acc.equals("listar")) {
            JSONArray l = new JSONArray();
            for (java.util.Map.Entry<String, float[]> e : views.entrySet()) { float[] v = e.getValue(); l.put(new JSONObject().put("nombre", e.getKey()).put("ojo", U.jarr(new float[]{v[0], v[1], v[2]})).put("objetivo", U.jarr(new float[]{v[3], v[4], v[5]})).put("fov", v[6])); }
            return new JSONObject().put("vistas", l);
        }
        if (nombre == null) throw new ToolError("Falta 'nombre'", null);
        if (acc.equals("guardar")) {
            float[] v = new float[7];
            synchronized (AppModel.INSTANCE.getLock()) {
                Camera3D c = AppModel.INSTANCE.getCamera();
                float[] e = c.getEye(), t = c.getTarget();
                float[] eye = U.vec(a, 3, "ojo"), tgt = U.vec(a, 3, "objetivo");
                v[0] = eye != null ? eye[0] : e[0]; v[1] = eye != null ? eye[1] : e[1]; v[2] = eye != null ? eye[2] : e[2];
                v[3] = tgt != null ? tgt[0] : t[0]; v[4] = tgt != null ? tgt[1] : t[1]; v[5] = tgt != null ? tgt[2] : t[2];
                v[6] = U.num(a, c.getFov(), "fov");
            }
            views.put(nombre, v); save();
            return new JSONObject().put("guardada", nombre).put("ojo", U.jarr(new float[]{v[0], v[1], v[2]})).put("objetivo", U.jarr(new float[]{v[3], v[4], v[5]})).put("fov", v[6]);
        }
        if (acc.equals("ir")) {
            float[] v = views.get(nombre); if (v == null) throw new ToolError("No existe la vista '" + nombre + "'", "Usa accion=listar");
            synchronized (AppModel.INSTANCE.getLock()) { Camera3D c = AppModel.INSTANCE.getCamera(); c.lookAt(v[0], v[1], v[2], v[3], v[4], v[5]); c.setFov(v[6]); AppModel.INSTANCE.notifyChanged(); }
            return new JSONObject().put("camara_en", nombre);
        }
        if (acc.equals("borrar")) { boolean ok = views.remove(nombre) != null; save(); return new JSONObject().put("borrada", ok); }
        throw new ToolError("Acción desconocida: " + acc, "guardar, ir, listar, borrar");
    }

    // ---------------- spline ----------------
    private static float cr(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5f * ((2f * p1) + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 + (-p0 + 3f * p1 - 3f * p2 + p3) * t3);
    }
    private static float[] sample(List<float[]> k, float u, boolean spline, boolean loop) {
        int n = k.size(); float[] r = new float[7];
        float s = loop ? u * n : u * (n - 1);
        int i = (int) Math.floor(s); float t = s - i;
        if (!loop && i >= n - 1) { i = n - 2; t = 1f; }
        if (n == 1) return k.get(0).clone();
        for (int c = 0; c < 7; c++) {
            float p1 = k.get(U.mod(i, n))[c], p2 = k.get(loop ? U.mod(i + 1, n) : Math.min(n - 1, i + 1))[c];
            if (!spline || c == 6) { r[c] = U.lerp(p1, p2, t); continue; }
            float p0 = k.get(loop ? U.mod(i - 1, n) : Math.max(0, i - 1))[c], p3 = k.get(loop ? U.mod(i + 2, n) : Math.min(n - 1, i + 2))[c];
            r[c] = cr(p0, p1, p2, p3, t);
        }
        return r;
    }

    private static byte[] downscale(byte[] rgba, int w, int h, int tw) {
        if (w <= tw) return rgba;
        int th = Math.max(1, Math.round(h * (tw / (float) w))); byte[] o = new byte[tw * th * 4];
        for (int y = 0; y < th; y++) for (int x = 0; x < tw; x++) {
            int sx0 = x * w / tw, sx1 = Math.max(sx0 + 1, (x + 1) * w / tw), sy0 = y * h / th, sy1 = Math.max(sy0 + 1, (y + 1) * h / th);
            int r = 0, g = 0, b = 0, a = 0, c = 0;
            for (int yy = sy0; yy < sy1 && yy < h; yy++) for (int xx = sx0; xx < sx1 && xx < w; xx++) { int i = (yy * w + xx) * 4; r += rgba[i] & 255; g += rgba[i + 1] & 255; b += rgba[i + 2] & 255; a += rgba[i + 3] & 255; c++; }
            int j = (y * tw + x) * 4; o[j] = (byte) (r / c); o[j + 1] = (byte) (g / c); o[j + 2] = (byte) (b / c); o[j + 3] = (byte) (a / c);
        }
        return o;
    }

    public static ToolResult sequence(JSONObject a) throws Exception {
        load();
        List<float[]> keys = new ArrayList<float[]>();
        JSONObject orb = U.obj(a, "orbita");
        if (orb != null) {
            float[] c = U.vec(orb, 3, "centro"); if (c == null) c = new float[]{0, 0, 0};
            float rad = U.num(orb, 20f, "radio"), alt = U.num(orb, 8f, "altura"), deg = U.num(orb, 360f, "grados"), a0 = U.num(orb, 0f, "inicio_grados"), fov = U.num(orb, 45f, "fov");
            float tgtY = U.num(orb, c[1], "objetivo_y"); int m = 12;
            for (int i = 0; i <= m; i++) { double ang = Math.toRadians(a0 + deg * i / m); keys.add(new float[]{c[0] + (float) Math.sin(ang) * rad, c[1] + alt, c[2] + (float) Math.cos(ang) * rad, c[0], tgtY, c[2], fov}); }
            if (Math.abs(deg) >= 359.9f) keys.remove(keys.size() - 1);
        } else {
            JSONArray pts = U.arr(a, "puntos");
            if (pts == null || pts.length() < 2) throw new ToolError("Indica 'puntos' (≥2) [{ojo,objetivo,fov}|{vista}] o 'orbita'", null);
            for (int i = 0; i < pts.length(); i++) {
                JSONObject p = pts.optJSONObject(i); if (p == null) continue;
                String vn = U.str(p, "vista");
                if (vn != null) { float[] v = views.get(vn); if (v == null) throw new ToolError("Vista inexistente: " + vn, null); keys.add(v.clone()); continue; }
                float[] e = U.vec(p, 3, "ojo", "posicion"), t = U.vec(p, 3, "objetivo");
                if (e == null || t == null) throw new ToolError("Cada punto necesita ojo y objetivo (o vista)", null);
                keys.add(new float[]{e[0], e[1], e[2], t[0], t[1], t[2], U.num(p, 50f, "fov")});
            }
        }
        boolean loop = U.bool(a, orb != null && Math.abs(U.num(orb, 360f, "grados")) >= 359.9f, "bucle");
        int frames = Math.max(1, Math.min(60, U.integer(a, 24, "frames")));
        int w = Math.max(160, Math.min(1920, U.integer(a, 960, "ancho"))), h = Math.max(120, Math.min(1080, U.integer(a, 540, "alto")));
        boolean spline = !U.strOr(a, "spline", "interpolacion").equals("lineal");
        boolean ease = U.strOr(a, "lineal", "aceleracion").equals("suave");
        int desde = Math.max(0, U.integer(a, 0, "desde_frame")); int total = Math.max(frames, U.integer(a, frames, "frames_totales"));
        RenderSettings st = ToolsRender.INSTANCE.settingsFrom(new Args(a));
        File dir = new File(AppModel.INSTANCE.exportDir(), U.strOr(a, "recorrido_" + System.currentTimeMillis(), "carpeta"));
        if (!dir.exists() && !dir.mkdirs()) throw new ToolError("No se pudo crear la carpeta " + dir, null);
        JSONArray files = new JSONArray(); long t0 = System.currentTimeMillis(); byte[] preview = null; int pw = 0, ph = 0; String note = "";
        int midIdx = frames / 2;
        for (int f = 0; f < frames; f++) {
            int g = desde + f;
            float u = total <= 1 ? 0f : (loop ? g / (float) total : g / (float) (total - 1));
            if (ease) u = u * u * (3f - 2f * u);
            float[] s = sample(keys, U.clamp(u, 0f, 1f), spline, loop);
            Camera3D cam = new Camera3D(); cam.lookAt(s[0], s[1], s[2], s[3], s[4], s[5]); cam.setFov(U.clamp(s[6], 5f, 120f));
            ToolsRender.Rendered r = ToolsRender.INSTANCE.render(w, h, cam, st, null, "auto");
            byte[] png = PngEncoder.INSTANCE.encode(r.getRgba(), r.getW(), r.getH());
            File out = new File(dir, String.format("frame_%04d.png", g + 1));
            FileOutputStream os = new FileOutputStream(out); os.write(png); os.close(); files.put(out.getName());
            if (f == midIdx) { pw = Math.min(r.getW(), 640); preview = downscale(r.getRgba(), r.getW(), r.getH(), pw); ph = Math.max(1, Math.round(r.getH() * (pw / (float) r.getW()))); note = r.getEngine(); }
        }
        JSONObject o = new JSONObject().put("carpeta", dir.getAbsolutePath()).put("frames", files.length()).put("archivos", files).put("resolucion", w + "x" + h)
            .put("ms_total", System.currentTimeMillis() - t0).put("motor", note).put("interpolacion", spline ? "spline" : "lineal");
        if (desde + frames < total) o.put("siguiente", "Continúa con desde_frame=" + (desde + frames) + " y frames_totales=" + total);
        List<Content> cs = new ArrayList<Content>();
        cs.add(new Content.Text(o.toString(1)));
        if (preview != null && U.bool(a, true, "vista_previa")) {
            byte[] png = PngEncoder.INSTANCE.encode(preview, pw, ph);
            cs.add(new Content.Image(android.util.Base64.encodeToString(png, android.util.Base64.NO_WRAP), "image/png"));
        }
        return new ToolResult(cs, false, o);
    }
}
