package com.forge3d.studio.plus;

import com.forge3d.studio.mcp.ToolError;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Escenarios preparados: cantera con lago y plataforma de adoquines. */
public final class Scenes {
    private Scenes() {}

    /** Plataforma/suelo de adoquines con parches de musgo. Devuelve el id del objeto. */
    public static JSONObject adoquines(JSONObject a) throws Exception {
        float W = U.clamp(U.num(a, 22f, "ancho"), 1f, 500f), L = U.clamp(U.num(a, W, "largo"), 1f, 500f), Hh = U.clamp(U.num(a, 1.2f, "alto"), 0.05f, 30f); float[] p = U.vec(a, 3, "posicion"); if (p == null) p = new float[]{0, 0, 0};
        MB mb = new MB(U.num(a, 0f, "giro")); float[] ref = {0, -Hh / 2f, 0}; float x = W / 2f, z = L / 2f;
        float[][] c = {{-x, 0, -z}, {x, 0, -z}, {x, 0, z}, {-x, 0, z}}; float[][] b = new float[4][]; for (int i = 0; i < 4; i++) b[i] = new float[]{c[i][0], -Hh, c[i][2]};
        mb.quadDir(c[0], c[3], c[2], c[1], new float[]{0, 1, 0}); mb.quadDir(b[0], b[1], b[2], b[3], new float[]{0, -1, 0});
        for (int i = 0; i < 4; i++) { int j = (i + 1) % 4; mb.quadOut(c[i], c[j], b[j], b[i], ref); }
        JSONObject args = new JSONObject().put("nombre", U.strOr(a, "plataforma", "nombre")).put("color", "#6e6a62").put("rugosidad", 0.95).put("metalico", 0.0).put("posicion", new JSONArray(new double[]{p[0], p[1], p[2]}));
        JSONObject r = com.forge3d.studio.mcp.Tk.INSTANCE.addNew(mb.m, "suelo", "generado", null, new com.forge3d.studio.mcp.Args(args), "adoquines", null); String id = r.optString("id");
        String tex = U.strOr(a, "adoquin", "textura"); float esc = U.num(a, 2.4f, "escala_textura");
        JSONObject pbr = new JSONObject().put("id", id).put("preset", tex).put("escala_m", esc).put("normal_fuerza", 1.3); PbrMat.apply(pbr);
        int moss = Math.max(0, Math.min(40, U.integer(a, 8, "parches_musgo"))); Random rnd = new Random(U.integer(a, 1, "semilla") * 71L); JSONArray dec = new JSONArray();
        for (int i = 0; i < moss; i++) { try { JSONObject d = MatLib.decal(new JSONObject().put("objeto", id).put("cara", "+y").put("tipo", "musgo").put("tamano", new JSONArray(new double[]{2.5 + rnd.nextDouble() * 3.5, 2.5 + rnd.nextDouble() * 3.5}))
            .put("desplazamiento", new JSONArray(new double[]{(rnd.nextDouble() - 0.5) * (W - 3), (rnd.nextDouble() - 0.5) * (L - 3)})).put("rotacion", rnd.nextDouble() * 360).put("opacidad", 0.55 + rnd.nextDouble() * 0.35).put("semilla", i + 1).put("separacion", 0.012)); dec.put(d.optString("id")); } catch (Exception e) { } }
        return new JSONObject().put("id", id).put("superficie_y", p[1]).put("tamano", new JSONArray(new double[]{W, L})).put("decals_musgo", dec);
    }

    public static JSONObject cantera(JSONObject a) throws Exception {
        int seed = U.integer(a, 3, "semilla"); float plat = U.clamp(U.num(a, 22f, "plataforma"), 6f, 100f); boolean veg = U.bool(a, true, "vegetacion"); JSONObject out = new JSONObject(); JSONObject ids = new JSONObject(); out.put("objetos", ids);
        // 1) cielo nublado suave
        SkyGen.Params sp = SkyGen.preset(U.strOr(a, "nublado", "cielo")); sp.sunEl = 52f; sp.sunAz = 150f; if (sp.preset.equals("nublado")) { sp.clouds = 0.82f; sp.sunLight = 0.28f; }
        EnvFx.setSky(sp, 36000f, 1.25f, Boolean.TRUE, 0.0f);
        // 2) terreno de cantera (mesetas escalonadas)
        float ty = -3.0f; JSONObject tj = new JSONObject().put("tipo", "meseta").put("ancho", 400).put("largo", 400).put("altura", 62).put("resolucion", 193).put("semilla", seed).put("escala_rasgos", 120).put("erosion_termica", 6)
            .put("nombre", "cantera_terreno").put("posicion", new JSONArray(new double[]{0, ty, -80})).put("color", "#6b7a52").put("octavas", 5);
        JSONObject tr = Terrain.create(tj); String tid = tr.optString("id"); ids.put("terreno", tid);
        // aplanar el lago y la zona de la plataforma
        JSONArray pts = new JSONArray(); pts.put(new JSONArray(new double[]{0, -130})); for (int i = 0; i < 10; i++) { double q = i * 2 * Math.PI / 10; pts.put(new JSONArray(new double[]{Math.cos(q) * 70, -130 + Math.sin(q) * 70})); }
        Terrain.sculpt(new JSONObject().put("id", tid).put("modo", "aplanar").put("trazo", pts).put("radio", 55).put("fuerza", 1.0).put("altura_objetivo", ty + 0.05));
        JSONArray pp = new JSONArray(); pp.put(new JSONArray(new double[]{0, -4})); for (int i = 0; i < 8; i++) { double q = i * 2 * Math.PI / 8; pp.put(new JSONArray(new double[]{Math.cos(q) * plat, -4 + Math.sin(q) * plat})); }
        Terrain.sculpt(new JSONObject().put("id", tid).put("modo", "aplanar").put("trazo", pp).put("radio", plat * 1.1).put("fuerza", 1.0).put("altura_objetivo", -0.5));
        PbrMat.apply(new JSONObject().put("id", tid).put("preset", "roca").put("escala_m", 9).put("capa", new JSONObject().put("preset", "hierba").put("pendiente_min", 0.8).put("suavidad", 0.08).put("escala_m", 5).put("irregularidad", 0.7)));
        // 3) plataforma de adoquines
        JSONObject pl = adoquines(new JSONObject().put("ancho", plat).put("largo", plat * 1.15).put("alto", 1.5).put("posicion", new JSONArray(new double[]{0, 0, -4})).put("nombre", "plataforma_adoquines").put("semilla", seed).put("parches_musgo", 10)); ids.put("plataforma", pl.optString("id"));
        // 4) lago
        JSONObject ag = MatLib.agua(new JSONObject().put("forma", "disco").put("radio", 105).put("posicion", new JSONArray(new double[]{0, -1.45, -130})).put("color_profundo", "#27393c").put("color_superficie", "#4a6866").put("ondas", 0.3).put("escala_olas", 4).put("espuma", 0.02).put("rugosidad", 0.1).put("nombre", "lago")); ids.put("lago", ag.optString("id"));
        // 5) vegetacion y rocas
        if (veg) {
            JSONArray vegIds = new JSONArray();
            String[][] sets = {{"frondoso", "220", "6", "11"}, {"conifera", "90", "6", "13"}, {"arbusto", "260", "0.8", "1.6"}, {"roca", "70", "0.6", "2.2"}};
            for (String[] sdef : sets) { try {
                JSONObject v = Flora.scatter(new JSONObject().put("tipo", sdef[0]).put("terreno_id", tid).put("cantidad", Integer.parseInt(sdef[1])).put("altura_min", Double.parseDouble(sdef[2])).put("altura_max", Double.parseDouble(sdef[3])).put("semilla", seed + sdef[0].length())
                    .put("altitud_min", sdef[0].equals("roca") ? -1.2 : 0.2).put("altitud_max", sdef[0].equals("roca") ? 4 : 48).put("pendiente_max", sdef[0].equals("roca") ? 70 : 32).put("agrupamiento", sdef[0].equals("arbusto") ? 0.3 : 0.55).put("max_triangulos", 60000));
                JSONArray o = v.optJSONArray("objetos"); if (o != null) for (int i = 0; i < o.length(); i++) vegIds.put(o.optString(i)); } catch (Exception e) { out.put("aviso_" + sdef[0], String.valueOf(e.getMessage())); } }
            ids.put("vegetacion", vegIds);
        }
        // 6) atmosfera
        ToolsPlus.mergePost(new JSONObject().put("oclusion_ambiental", new JSONObject().put("activa", true).put("radio", 0.6).put("intensidad", 0.9).put("tipo", "gtao"))
            .put("color", new JSONObject().put("tonemapper", "aces").put("saturacion", 0.95).put("contraste", 1.05)).put("bloom", new JSONObject().put("activo", true).put("intensidad", 0.05))
            .put("niebla", new JSONObject().put("activa", true).put("densidad", 0.0035).put("altura", 8).put("caida_altura", 0.06).put("desde_cielo", true)).put("vineta", new JSONObject().put("activa", true).put("suavidad", 0.7).put("punto_medio", 0.65)));
        out.put("nota", "La superficie de la plataforma está en y=0 (centro z=-4). Crea al personaje en (0,0,0) con personaje_plantilla {plantilla:'referencia_cantera', crear:true} y usa camara_personaje {vista:'frente'|'espalda_elevada'}.");
        return out;
    }
}
