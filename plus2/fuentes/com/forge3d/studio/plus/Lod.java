package com.forge3d.studio.plus;

import android.util.Log;
import com.forge3d.studio.engine.Camera3D;
import com.forge3d.studio.engine.SceneObject;
import com.forge3d.studio.mcp.AppModel;
import com.google.android.filament.Engine;
import com.google.android.filament.Scene;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** LOD por distancia: oculta/muestra objetos segun la distancia de la camara de cada vista (visor y capturas). */
public final class Lod {
    private Lod() {}
    private static final Object LOCK = new Object();
    static final class Rule { float min, max, hyst; float[] c = {0, 0, 0}; float rad = 0; boolean shown = true, init = false; long refreshed = -999; }
    private static final HashMap<String, Rule> rules = new HashMap<String, Rule>();
    private static long frame = 0; private static String lastErr = null;

    public static void set(String id, float min, float max, float hyst) {
        synchronized (LOCK) { Rule r = rules.get(id); if (r == null) { r = new Rule(); rules.put(id, r); } r.min = Math.max(0f, min); r.max = max; r.hyst = Math.max(0f, hyst); r.init = false; r.refreshed = -999; }
    }
    public static int remove(List<String> ids) { int n = 0; synchronized (LOCK) { for (String id : ids) if (rules.remove(id) != null) { n++; pendingShow.add(id); } } return n; }
    private static final List<String> pendingShow = new ArrayList<String>();

    public static void tick(Engine e, Camera3D cam, Scene sc) {
        boolean any; synchronized (LOCK) { any = !rules.isEmpty() || !pendingShow.isEmpty(); } if (!any) return;
        try { tickImpl(e, cam, sc); } catch (Throwable t) { String m = t.getClass().getSimpleName() + ": " + t.getMessage(); if (!m.equals(lastErr)) { lastErr = m; Log.e("Forge3DPlus", "Lod.tick", t); } }
    }
    private static void tickImpl(Engine e, Camera3D cam, Scene sc) throws Exception {
        frame++; Map<String, Object> recs = EnvFx.recsMap(); if (recs == null || cam == null) return; float[] eye = cam.getEye();
        List<String> show; HashMap<String, Rule> snap; synchronized (LOCK) { show = new ArrayList<String>(pendingShow); pendingShow.clear(); snap = new HashMap<String, Rule>(rules); }
        for (String id : show) { Object rec = recs.get(id); if (rec != null) { int ent = PbrMat.entityOf(rec); if (ent != 0) sc.addEntity(ent); } }
        // refrescar centros (bajo el bloqueo de escena) cuando haga falta
        List<String> need = new ArrayList<String>(); for (Map.Entry<String, Rule> en : snap.entrySet()) if (!en.getValue().init || frame - en.getValue().refreshed > 120) need.add(en.getKey());
        if (!need.isEmpty()) {
            Object lock = AppModel.INSTANCE.getLock(); List<String> dead = new ArrayList<String>();
            synchronized (lock) { com.forge3d.studio.engine.Scene s = AppModel.INSTANCE.getScene(); for (String id : need) { SceneObject o = s.byId(id); Rule r = snap.get(id); if (o == null) { dead.add(id); continue; } float[] bb = new float[6]; o.worldBounds(bb);
                r.c = new float[]{(bb[0] + bb[3]) / 2f, (bb[1] + bb[4]) / 2f, (bb[2] + bb[5]) / 2f}; r.rad = (float) Math.sqrt(Math.pow(bb[3] - bb[0], 2) + Math.pow(bb[4] - bb[1], 2) + Math.pow(bb[5] - bb[2], 2)) / 2f; r.init = true; r.refreshed = frame; } }
            synchronized (LOCK) { for (String id : dead) rules.remove(id); }
        }
        for (Map.Entry<String, Rule> en : snap.entrySet()) {
            Rule r = en.getValue(); if (!r.init) continue; Object rec = recs.get(en.getKey()); if (rec == null) continue; int ent = PbrMat.entityOf(rec); if (ent == 0) continue;
            float d = (float) Math.sqrt(Math.pow(eye[0] - r.c[0], 2) + Math.pow(eye[1] - r.c[1], 2) + Math.pow(eye[2] - r.c[2], 2)) - r.rad; if (d < 0) d = 0;
            float h = 1f + (r.shown ? 0f : r.hyst); boolean vis = r.shown ? (d >= r.min * (1f - r.hyst) && d <= r.max * (1f + r.hyst)) : (d >= r.min * h && d <= r.max / h);
            if (vis) sc.addEntity(ent); else sc.remove(ent);
            r.shown = vis;
        }
    }

    public static JSONObject configure(JSONObject a) throws Exception {
        List<String> ids = PbrMat.targets(a); float max = U.num(a, 80f, "distancia_max"), min = U.num(a, 0f, "distancia_min"), h = U.clamp(U.num(a, 0.05f, "histeresis"), 0f, 0.5f);
        for (String id : ids) set(id, min, max <= 0f ? 1e9f : max, h);
        return new JSONObject().put("objetos", new JSONArray(ids)).put("visible_entre_m", new JSONArray(new double[]{min, max})).put("nota", "Cada vista (visor o captura) evalúa la distancia desde su propia cámara. No es occlusion culling: Filament ya descarta lo que queda fuera de cuadro.");
    }
    public static JSONObject remove(JSONObject a) throws Exception {
        List<String> ids = new ArrayList<String>(); if (U.bool(a, false, "todos")) synchronized (LOCK) { ids.addAll(rules.keySet()); } else ids = PbrMat.targets(a);
        return new JSONObject().put("reglas_quitadas", remove(ids));
    }
    public static JSONObject list() throws Exception {
        JSONArray arr = new JSONArray(); synchronized (LOCK) { for (Map.Entry<String, Rule> en : rules.entrySet()) arr.put(new JSONObject().put("id", en.getKey()).put("min", en.getValue().min).put("max", en.getValue().max > 1e8f ? "inf" : (Object) en.getValue().max).put("visible", en.getValue().shown)); }
        return new JSONObject().put("reglas", arr);
    }

    /** Estadisticas de la escena para decidir optimizaciones. */
    public static JSONObject stats(JSONObject a) throws Exception {
        int top = Math.max(3, Math.min(40, U.integer(a, 12, "top"))); List<Object[]> rows = new ArrayList<Object[]>(); long total = 0; int n = 0;
        synchronized (AppModel.INSTANCE.getLock()) { for (SceneObject o : AppModel.INSTANCE.getScene().getObjects()) { int t = o.getMesh().getTriangleCount(); total += t; n++; float[] bb = new float[6]; o.worldBounds(bb); rows.add(new Object[]{o.getId(), o.getName(), t, bb}); } }
        java.util.Collections.sort(rows, new java.util.Comparator<Object[]>() { public int compare(Object[] x, Object[] y) { return ((Integer) y[2]).compareTo((Integer) x[2]); } });
        JSONArray arr = new JSONArray(); for (int i = 0; i < Math.min(top, rows.size()); i++) { Object[] r = rows.get(i); float[] bb = (float[]) r[3]; arr.put(new JSONObject().put("id", r[0]).put("nombre", r[1]).put("triangulos", r[2]).put("tamano", U.jarr(new float[]{bb[3] - bb[0], bb[4] - bb[1], bb[5] - bb[2]}))); }
        JSONObject o = new JSONObject().put("objetos", n).put("triangulos_totales", total).put("max_triangulos", 1000000).put("mas_pesados", arr);
        String rec = total > 700000 ? "Escena pesada: usa lod_configurar en los objetos lejanos y 'vegetacion_dispersar lod_distancia'." : (total > 350000 ? "Carga media-alta: en el A51 conviene LOD en vegetación y rocas." : "Carga razonable.");
        synchronized (LOCK) { o.put("reglas_lod", rules.size()); } return o.put("recomendacion", rec);
    }
}
