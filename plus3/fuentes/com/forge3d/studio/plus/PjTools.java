package com.forge3d.studio.plus;

import com.forge3d.studio.engine.Camera3D;
import com.forge3d.studio.engine.SceneObject;
import com.forge3d.studio.mcp.AppModel;
import com.forge3d.studio.mcp.Args;
import com.forge3d.studio.mcp.Tk;
import com.forge3d.studio.mcp.ToolError;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Creacion, edicion y registro de personajes humanos procedurales en la escena. */
public final class PjTools {
    private PjTools() {}
    static final class Rec { String id; JSONObject spec; LinkedHashMap<String, String> parts = new LinkedHashMap<String, String>(); }
    static final LinkedHashMap<String, Rec> recs = new LinkedHashMap<String, Rec>();
    private static int seq = 1;

    public static JSONObject merge(JSONObject base, JSONObject patch) throws Exception {
        JSONObject out = new JSONObject(base.toString()); Iterator<String> it = patch.keys();
        while (it.hasNext()) { String k = it.next(); Object v = patch.get(k); Object cur = out.opt(k);
            if (v instanceof JSONObject && cur instanceof JSONObject) out.put(k, merge((JSONObject) cur, (JSONObject) v)); else if (v == JSONObject.NULL) out.remove(k); else out.put(k, v); }
        return out;
    }

    static final String[][] TEMPLATES = {
        {"referencia_cantera", "{\"altura\":1.70,\"calidad\":\"media\",\"cuerpo\":{\"busto\":2.8,\"busto_caida\":2.0,\"busto_separacion\":1.0,\"caderas\":1.9,\"gluteos\":2.0,\"cintura\":0.85,\"muslos\":1.2,\"vientre\":0.9},"
            + "\"pose\":{\"preset\":\"t\",\"brazo_izq\":{\"elevacion\":2,\"codo\":6,\"muneca\":45},\"brazo_der\":{\"elevacion\":2,\"codo\":6,\"muneca\":45}},\"piel\":{\"tono\":\"clara\"},"
            + "\"rostro\":{\"color_ojos\":\"#5a9ab0\",\"color_labios\":\"#b0222c\",\"color_cejas\":\"#6a3a22\"},\"pelo\":{\"estilo\":\"largo_suelto\",\"color\":\"#a8522e\",\"raya\":\"izq\"},"
            + "\"ropa\":{\"top\":{\"tipo\":\"escote_v\",\"mangas\":\"tres_cuartos\",\"escote\":0.85,\"estampado\":\"floral_azul\"},\"falda\":{\"tipo\":\"lapiz\",\"textura\":\"punto_acanalado\"},\"ropa_interior\":{\"tipo\":\"encaje\",\"color\":\"#0f2f33\"}},"
            + "\"calzado\":{\"tipo\":\"tacon_peeptoe\",\"altura_tacon\":0.11,\"color\":\"#f5f5f2\",\"lazo\":true,\"color_lazo\":\"#1f8a8a\"},"
            + "\"accesorios\":{\"gafas\":{\"forma\":\"redonda\",\"montura\":\"#f2f2f2\"},\"pendientes\":{\"radio\":0.024,\"color\":\"#d4af37\"},\"collares\":[{\"largo\":0.12,\"color\":\"#d4af37\"},{\"largo\":0.19},{\"largo\":0.26,\"colgante\":true}],\"unas\":{\"color\":\"#b3171f\"}}}"},
        {"mujer_media", "{\"altura\":1.68,\"cuerpo\":{},\"pose\":{\"preset\":\"reposo\"},\"piel\":{\"tono\":\"media\"},\"pelo\":{\"estilo\":\"bob\",\"color\":\"#3a2a1f\"},"
            + "\"ropa\":{\"top\":{\"tipo\":\"redondo\",\"mangas\":\"cortas\",\"color\":\"#c8d4e0\"},\"pantalon\":{\"color\":\"#27303f\"}},\"calzado\":{\"tipo\":\"cerrado\",\"altura_tacon\":0.0,\"color\":\"#222222\"}}"},
        {"atleta", "{\"altura\":1.75,\"cuerpo\":{\"hombros\":1.15,\"cintura\":0.8,\"muslos\":1.3,\"brazos\":1.25,\"busto\":0.8,\"caderas\":1.05},\"pose\":{\"preset\":\"a\"},\"piel\":{\"tono\":\"morena\"},\"pelo\":{\"estilo\":\"coleta\",\"color\":\"#1c1410\"},"
            + "\"ropa\":{\"top\":{\"tipo\":\"redondo\",\"mangas\":\"sin\",\"color\":\"#e8e8e8\"},\"pantalon\":{\"color\":\"#18202c\"}},\"calzado\":{\"tipo\":\"cerrado\",\"altura_tacon\":0.0,\"color\":\"#f0f0f0\"}}"},
        {"silueta_extrema", "{\"altura\":1.70,\"cuerpo\":{\"busto\":4.5,\"busto_caida\":1.5,\"busto_separacion\":0.8,\"caderas\":3.0,\"gluteos\":3.2,\"cintura\":0.7,\"muslos\":1.6},\"pose\":{\"preset\":\"t\"},\"piel\":{\"tono\":\"clara\"},\"pelo\":{\"estilo\":\"largo_suelto\",\"color\":\"#c8a23a\"},"
            + "\"ropa\":{\"vestido\":{\"tipo\":\"escote_v\",\"mangas\":\"sin\",\"color\":\"#8a1f3a\",\"escote\":0.7}},\"calzado\":{\"tipo\":\"tacon_peeptoe\",\"altura_tacon\":0.12,\"color\":\"#111111\",\"lazo\":false}}"}};

    public static JSONObject template(JSONObject a) throws Exception {
        String n = U.strOr(a, "referencia_cantera", "nombre_plantilla", "plantilla");
        for (String[] t : TEMPLATES) if (t[0].equals(n)) {
            JSONObject spec = new JSONObject(t[1]); JSONObject over = new JSONObject(a.toString()); over.remove("plantilla"); over.remove("nombre_plantilla"); boolean crear = U.bool(a, false, "crear"); over.remove("crear");
            spec = merge(spec, over);
            if (!crear) return new JSONObject().put("plantilla", n).put("especificacion", spec);
            return create(spec);
        }
        JSONArray names = new JSONArray(); for (String[] t : TEMPLATES) names.put(t[0]);
        throw new ToolError("Plantilla desconocida: " + n, "Disponibles: " + names);
    }

    public static JSONObject create(JSONObject a) throws Exception {
        Rec r = new Rec(); r.id = "pj_" + (seq++); r.spec = new JSONObject(a.toString()); synchronized (recs) { recs.put(r.id, r); }
        return apply(r);
    }
    public static JSONObject edit(JSONObject a) throws Exception {
        String id = U.str(a, "id", "personaje"); Rec r; synchronized (recs) { r = id == null ? null : recs.get(id); }
        if (r == null) throw new ToolError("Personaje no encontrado: " + id, "Usa personaje_listar");
        JSONObject patch = new JSONObject(a.toString()); patch.remove("id"); patch.remove("personaje"); r.spec = merge(r.spec, patch); return apply(r);
    }

    static JSONObject apply(Rec rec) throws Exception {
        long t0 = System.currentTimeMillis(); List<PjGen.Part> parts = PjBuild.build(rec.spec); long genMs = System.currentTimeMillis() - t0; String nombre = U.strOr(rec.spec, "personaje", "nombre");
        JSONArray created = new JSONArray(); JSONArray updated = new JSONArray(); JSONArray removed = new JSONArray(); int tris = 0; List<String[]> toTex = new ArrayList<String[]>();
        synchronized (AppModel.INSTANCE.getLock()) {
            AppModel.INSTANCE.checkpoint("personaje");
            com.forge3d.studio.engine.Scene sc = AppModel.INSTANCE.getScene(); List<String> keep = new ArrayList<String>();
            for (PjGen.Part p : parts) {
                if (p.mb.tris() == 0) continue; keep.add(p.name); tris += p.mb.tris(); String id = rec.parts.get(p.name); SceneObject o = id == null ? null : sc.byId(id);
                if (o != null) {
                    o.setMesh(p.mb.m); float[] c = U.hexToSrgb(p.color); o.getMaterial().setBaseColor(new float[]{c[0], c[1], c[2], p.opac}); o.getMaterial().setRoughness(p.rough); o.getMaterial().setMetallic(p.metal); updated.put(p.name);
                } else {
                    JSONObject args = new JSONObject(); if (rec.spec.has("posicion")) args.put("posicion", rec.spec.get("posicion"));
                    args.put("nombre", nombre + "_" + p.name).put("color", p.color).put("rugosidad", p.rough).put("metalico", p.metal); if (p.opac < 0.999f) args.put("opacidad", p.opac);
                    JSONObject r = Tk.INSTANCE.addNew(p.mb.m, "personaje", "generado", null, new Args(args), "personaje", null); String nid = r.optString("id", null); if (nid == null) continue; rec.parts.put(p.name, nid); created.put(p.name);
                }
                if (p.preset != null) toTex.add(new String[]{rec.parts.get(p.name), p.preset, String.valueOf(p.scale)});
            }
            List<String> stale = new ArrayList<String>(); for (String k : rec.parts.keySet()) if (!keep.contains(k)) stale.add(k);
            for (String k : stale) { String id = rec.parts.remove(k); if (id != null) { sc.remove(id); removed.put(k); } }
            AppModel.INSTANCE.notifyChanged();
        }
        JSONArray tex = new JSONArray();
        for (String[] t : toTex) { try { PbrMat.apply(new JSONObject().put("ids", new JSONArray(new String[]{t[0]})).put("preset", t[1]).put("escala_m", Double.parseDouble(t[2])).put("normal_fuerza", t[1].startsWith("piel_") ? 0.6 : 1.0)); tex.put(t[1]); } catch (Exception e) { tex.put("error:" + e.getMessage()); } }
        JSONObject out = new JSONObject().put("id", rec.id).put("nombre", nombre).put("triangulos", tris).put("generacion_ms", genMs).put("partes", new JSONObject(rec.parts)).put("creadas", created).put("actualizadas", updated).put("eliminadas", removed).put("texturas", tex);
        out.put("nota", "Cuerpo base liso (maniquí) cubierto por la ropa. Edita con personaje_editar {id, cuerpo:{...}, pose:{...}, ropa:{...}}.");
        return out;
    }

    public static JSONObject list() throws Exception {
        JSONArray arr = new JSONArray(); synchronized (recs) { for (Rec r : recs.values()) arr.put(new JSONObject().put("id", r.id).put("nombre", U.strOr(r.spec, "personaje", "nombre")).put("altura", U.num(r.spec, 1.7f, "altura")).put("partes", new JSONObject(r.parts))); }
        JSONArray tp = new JSONArray(); for (String[] t : TEMPLATES) tp.put(t[0]); return new JSONObject().put("personajes", arr).put("plantillas", tp);
    }
    public static JSONObject delete(JSONObject a) throws Exception {
        String id = U.str(a, "id", "personaje"); Rec r; synchronized (recs) { r = id == null ? null : recs.remove(id); } if (r == null) throw new ToolError("Personaje no encontrado: " + id, null);
        int n = 0; synchronized (AppModel.INSTANCE.getLock()) { AppModel.INSTANCE.checkpoint("personaje_eliminar"); for (String oid : r.parts.values()) if (AppModel.INSTANCE.getScene().remove(oid) != null) n++; AppModel.INSTANCE.notifyChanged(); }
        return new JSONObject().put("eliminado", id).put("objetos_borrados", n);
    }
    public static JSONObject spec(JSONObject a) throws Exception { String id = U.str(a, "id", "personaje"); Rec r; synchronized (recs) { r = id == null ? null : recs.get(id); } if (r == null) throw new ToolError("Personaje no encontrado: " + id, null); return new JSONObject().put("id", id).put("especificacion", r.spec); }

    // ---------------------------------------------------------------- camara
    public static JSONObject camera(JSONObject a) throws Exception {
        String id = U.str(a, "id", "personaje"); Rec r; synchronized (recs) { r = id == null ? null : recs.get(id); } if (r == null) throw new ToolError("Personaje no encontrado: " + id, "Usa personaje_listar");
        float H = U.num(r.spec, 1.7f, "altura"); float[] p = U.vec(r.spec, 3, "posicion"); if (p == null) p = new float[]{0, 0, 0}; double yaw = Math.toRadians(U.num(r.spec, 0f, "giro")); float fx = (float) Math.sin(yaw), fz = (float) Math.cos(yaw), rx = (float) Math.cos(yaw), rz = (float) -Math.sin(yaw);
        String v = U.strOr(a, "frente", "vista"); float dist = U.num(a, 0f, "distancia"), fov = U.num(a, 0f, "fov"), alt = U.num(a, -1f, "altura_camara"); float ty; float def;
        float az = 0f; // grados respecto al frente
        if (v.equals("espalda")) az = 180f; else if (v.equals("tres_cuartos_izq")) az = 40f; else if (v.equals("tres_cuartos_der")) az = -40f; else if (v.equals("lateral")) az = 90f; else if (v.equals("espalda_elevada")) az = 160f;
        if (v.equals("rostro")) { ty = 0.93f * H; def = 0.8f * H; if (fov <= 0) fov = 30f; if (dist <= 0) dist = 1.1f * H; if (alt < 0) alt = 0.93f * H; }
        else if (v.equals("torso")) { ty = 0.72f * H; if (fov <= 0) fov = 38f; if (dist <= 0) dist = 1.6f * H; if (alt < 0) alt = 0.74f * H; }
        else if (v.equals("espalda_elevada")) { ty = 0.5f * H; if (fov <= 0) fov = 50f; if (dist <= 0) dist = 2.6f * H; if (alt < 0) alt = 1.25f * H; }
        else { ty = 0.52f * H; if (fov <= 0) fov = 50f; if (dist <= 0) dist = 2.2f * H; if (alt < 0) alt = 0.66f * H; }
        double a2 = Math.toRadians(az); float dx = fx * (float) Math.cos(a2) + rx * (float) Math.sin(a2), dz = fz * (float) Math.cos(a2) + rz * (float) Math.sin(a2);
        float[] eye = {p[0] + dx * dist, p[1] + alt, p[2] + dz * dist}, tg = {p[0], p[1] + ty, p[2]};
        synchronized (AppModel.INSTANCE.getLock()) { Camera3D c = AppModel.INSTANCE.getCamera(); c.lookAt(eye[0], eye[1], eye[2], tg[0], tg[1], tg[2]); c.setFov(fov); AppModel.INSTANCE.notifyChanged(); }
        String guardar = U.str(a, "guardar_como"); if (guardar != null) { CamPlus.view(new JSONObject().put("accion", "guardar").put("nombre", guardar).put("ojo", U.jarr(eye)).put("objetivo", U.jarr(tg)).put("fov", fov)); }
        return new JSONObject().put("vista", v).put("ojo", U.jarr(eye)).put("objetivo", U.jarr(tg)).put("fov", fov);
    }
}
