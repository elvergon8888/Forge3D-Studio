package com.forge3d.studio.plus;

import android.util.Log;
import com.forge3d.studio.mcp.Args;
import com.forge3d.studio.mcp.McpTools;
import com.forge3d.studio.mcp.ToolError;
import com.forge3d.studio.mcp.ToolResult;
import java.util.List;
import kotlin.jvm.functions.Function1;
import org.json.JSONArray;
import org.json.JSONObject;

/** Registro de las herramientas MCP "Plus". */
public final class ToolsPlus {
    private ToolsPlus() {}
    static final String TAG = "Forge3DPlus";

    /** Manejador base: captura errores y los devuelve como resultado de herramienta. */
    abstract static class H implements Function1<Args, ToolResult> {
        abstract JSONObject run(JSONObject a) throws Exception;
        @Override public final ToolResult invoke(Args args) {
            try {
                JSONObject r = run(args.getJ());
                return ToolResult.Companion.json(r);
            } catch (ToolError te) {
                return ToolResult.Companion.error(te.getMessage(), te.getHint());
            } catch (Throwable t) {
                Log.e(TAG, "herramienta", t);
                return ToolResult.Companion.error(t.getClass().getSimpleName() + ": " + t.getMessage(), null);
            }
        }
    }
    static void reg(String name, String title, String desc, JSONObject schema, boolean ro, boolean destructive, boolean idem, H h) {
        McpTools.INSTANCE.reg(name, title, desc, schema, ro, destructive, idem, h);
    }
    static void refresh() { try { com.forge3d.studio.mcp.AppModel.INSTANCE.notifyChanged(); } catch (Throwable t) { } }

    public static void register() {
        try {
            registerEnv();
        } catch (Throwable t) { Log.e(TAG, "registro env", t); }
        try { registerExtra(); } catch (Throwable t) { Log.e(TAG, "registro extra", t); }
    }

    // =====================================================================
    //  AMBIENTE: cielo, post, luces
    // =====================================================================
    static void registerEnv() {
        reg("ambiente_cielo", "Cielo y luz ambiental",
            "Activa un cielo procedural (gradiente atmosférico, sol, nubes, estrellas) que también ilumina la escena (luz indirecta + reflejos) y añade un sol real con sombras. "
            + "Presets: " + join(SkyGen.PRESETS) + ". Azimut 0°=+Z, 90°=+X; elevación en grados sobre el horizonte. Con activo=false se vuelve al fondo y luces originales. "
            + "Las luces de estudio del motor (3 luces que siguen a la cámara) se atenúan con luces_estudio (0=apagadas, 1=normales).",
            U.schema(null,
                "preset", U.pEnum("Esquema de cielo", SkyGen.PRESETS),
                "activo", U.pBool("false = desactivar el cielo y volver al estado original"),
                "azimut", U.pNum("Dirección del sol en grados (0=+Z, 90=+X)", -360.0, 360.0),
                "elevacion", U.pNum("Altura del sol en grados (-20..90)", -20.0, 90.0),
                "nubes", U.pNum("Cobertura de nubes 0..1", 0.0, 1.0),
                "escala_nubes", U.pNum("Tamaño de las nubes (mayor = más pequeñas) 0.5..4", 0.3, 6.0),
                "estrellas", U.pNum("Densidad de estrellas 0..1", 0.0, 1.0),
                "color_cenit", U.pColor("Color del cenit"), "color_horizonte", U.pColor("Color del horizonte"),
                "color_suelo", U.pColor("Color bajo el horizonte"), "color_sol", U.pColor("Color de la luz solar"),
                "tamano_sol", U.pNum("Diámetro visual del sol en grados", 0.0, 12.0),
                "brillo_sol", U.pNum("Resplandor atmosférico alrededor del sol 0..3", 0.0, 3.0),
                "intensidad_sol", U.pNum("Fuerza de la luz solar relativa (1 = pleno día)", 0.0, 3.0),
                "intensidad_cielo", U.pNum("Brillo del cielo visible (cd/m², 35000 por defecto)", 1000.0, 200000.0),
                "ibl_escala", U.pNum("Multiplicador de la luz ambiental del cielo", 0.0, 8.0),
                "luz_solar", U.pBool("Crear/usar el sol direccional con sombras (por defecto sí)"),
                "luces_estudio", U.pNum("Factor de las luces de estudio del motor (0 apagadas, 1 normal)", 0.0, 2.0),
                "calidad", U.pEnum("Resolución del cielo", "128", "256", "512"),
                "semilla", U.pInt("Semilla de las nubes", 0, 100000)),
            false, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    Boolean act = U.bool(a, "activo");
                    if (act != null && !act) { EnvFx.skyOff(); refresh(); return EnvFx.describeSky(); }
                    SkyGen.Params p;
                    String pr = U.str(a, "preset");
                    if (pr != null || !EnvFx.skyOn || EnvFx.sky == null) p = SkyGen.preset(pr == null ? "despejado" : pr);
                    else p = EnvFx.sky.copy();
                    Float v;
                    if ((v = U.num(a, "azimut")) != null) p.sunAz = v;
                    if ((v = U.num(a, "elevacion")) != null) p.sunEl = U.clamp(v, -20f, 90f);
                    if ((v = U.num(a, "nubes")) != null) p.clouds = U.clamp(v, 0f, 1f);
                    if ((v = U.num(a, "escala_nubes")) != null) p.cloudScale = U.clamp(v, 0.3f, 6f);
                    if ((v = U.num(a, "estrellas")) != null) p.stars = U.clamp(v, 0f, 1f);
                    if ((v = U.num(a, "tamano_sol")) != null) p.sunSize = U.clamp(v, 0f, 12f);
                    if ((v = U.num(a, "brillo_sol")) != null) p.sunGlow = U.clamp(v, 0f, 3f);
                    if ((v = U.num(a, "intensidad_sol")) != null) p.sunLight = U.clamp(v, 0f, 3f);
                    float[] c;
                    if ((c = U.color(a, "color_cenit")) != null) p.zenith = U.toLinear(c);
                    if ((c = U.color(a, "color_horizonte")) != null) p.horizon = U.toLinear(c);
                    if ((c = U.color(a, "color_suelo")) != null) p.ground = U.toLinear(c);
                    if ((c = U.color(a, "color_sol")) != null) p.sunColor = U.toLinear(c);
                    Integer q = U.integer(a, "calidad"); if (q != null) p.size = q;
                    Integer sd = U.integer(a, "semilla"); if (sd != null) p.seed = sd;
                    return EnvFx.setSky(p, U.num(a, "intensidad_cielo"), U.num(a, "ibl_escala"), U.bool(a, "luz_solar"), U.num(a, "luces_estudio"));
                    // (refresh en finally del hilo de render)
                }
            });

        reg("ambiente_post", "Post-proceso y atmósfera",
            "Efectos de imagen: bloom, niebla (distancia/altura), profundidad de campo, viñeta, reflejos en pantalla, oclusión ambiental (SSAO/GTAO), etalonaje de color, anti-aliasing y tipo de sombras. "
            + "Cada grupo es un objeto; solo se cambian los campos que envíes. reiniciar=true devuelve todo al estado original. Sin cielo activo, la niebla usa el color indicado.",
            U.schema(null,
                "reiniciar", U.pBool("Volver a los valores originales de la app"),
                "bloom", U.pObj("{activo, intensidad 0..1, niveles 3..9, destellos(bool), estrella(bool), umbral(bool: solo zonas muy brillantes)}"),
                "niebla", U.pObj("{activa, densidad 0..0.5 (típico 0.01-0.08), inicio(m), altura(m: niebla por debajo), caida_altura (>0), color, desde_cielo(bool), opacidad_max 0..1, brillo_sol(>0 activa dispersión hacia el sol)}"),
                "profundidad_campo", U.pObj("{activa, intensidad 0.1..10, distancia_foco(m, omitir=auto: distancia al objetivo), calidad 2..8}"),
                "vineta", U.pObj("{activa, punto_medio 0..1, redondez 0..1, suavidad 0..1, color}"),
                "reflejos_pantalla", U.pObj("{activo, grosor, distancia_max, paso}"),
                "oclusion_ambiental", U.pObj("{activa, radio(m), intensidad, potencia, calidad 0..3, tipo: sao|gtao, sombras_contacto(bool)}"),
                "color", U.pObj("{tonemapper: pbr_neutral|aces|aces_legacy|filmic|agx|agx_golden|agx_punchy|lineal, contraste 0..2, saturacion 0..2, vibrancia -1..1, temperatura -1..1 (frío..cálido), tinte -1..1, exposicion(EV post)}"),
                "antialiasing", U.pObj("{msaa: 0|2|4|8, fxaa(bool), taa(bool)}"),
                "sombras", U.pObj("{tipo: pcf|vsm|dpcf|pcss, suavizado 0..4 (penumbra)}")),
            false, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    if (U.bool(a, false, "reiniciar")) EnvFx.resetPost();
                    mergePost(a);
                    refresh();
                    return EnvFx.describePost();
                }
            });

        reg("ambiente_estado", "Estado del ambiente", "Devuelve el cielo, los efectos de post y las luces dinámicas actuales.",
            U.schema(null), true, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    JSONObject o = new JSONObject();
                    o.put("cielo", EnvFx.describeSky()); o.put("post", EnvFx.describePost());
                    JSONArray ls = new JSONArray();
                    for (EnvFx.Light l : EnvFx.allLights()) ls.put(EnvFx.lightJson(l));
                    o.put("luces", ls);
                    return o;
                }
            });

        reg("luz_crear", "Crear luz",
            "Crea una luz dinámica en coordenadas del mundo. Tipos: puntual, foco (spot, con sombras), direccional (rayos paralelos con sombras), sol. "
            + "intensidad es relativa: 1 = iluminación de pleno sol a 1 m (para puntual/foco la luz cae con el cuadrado de la distancia: a 5 m con intensidad 1 llega 1/25). "
            + "Para exteriores usa intensidades 0.5-8; en interiores bajar el brillo con ambiente_cielo luces_estudio=0 y un cielo 'noche'.",
            U.schema(new String[]{"tipo"},
                "tipo", U.pEnum("Tipo de luz", "puntual", "foco", "direccional", "sol"),
                "posicion", U.pVec("Posición [x,y,z] (puntual/foco)", 3),
                "direccion", U.pVec("Dirección hacia donde apunta [x,y,z] (foco/direccional/sol)", 3),
                "objetivo", U.pVec("Alternativa a direccion: punto al que apunta (se calcula desde la posición)", 3),
                "color", U.pColor("Color de la luz"),
                "intensidad", U.pNum("Intensidad relativa (1 = sol a 1 m)", 0.0, 500.0),
                "alcance", U.pNum("Alcance máximo en metros (puntual/foco)", 0.1, 1000.0),
                "cono_interior", U.pNum("Ángulo del cono interior (grados, foco)", 0.0, 89.0),
                "cono_exterior", U.pNum("Ángulo del cono exterior (grados, foco)", 1.0, 89.0),
                "sombras", U.pBool("Proyectar sombras (foco/direccional/sol)")),
            false, false, false, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    String t = U.str(a, "tipo");
                    if (t == null || !(t.equals("puntual") || t.equals("foco") || t.equals("direccional") || t.equals("sol")))
                        throw new ToolError("tipo inválido", "Usa puntual, foco, direccional o sol");
                    EnvFx.Light l = EnvFx.newLight(t);
                    fillLight(l, a);
                    EnvFx.touchLight(l);
                    refresh();
                    return EnvFx.lightJson(l);
                }
            });

        reg("luz_editar", "Editar luz", "Modifica una luz creada (o 'sol'). Mismos parámetros que luz_crear más id y activa.",
            U.schema(new String[]{"id"},
                "id", U.pStr("Id de la luz (p.ej. luz_1, sol)"), "activa", U.pBool("Encender/apagar"),
                "posicion", U.pVec("Posición", 3), "direccion", U.pVec("Dirección", 3), "objetivo", U.pVec("Punto al que apunta", 3),
                "color", U.pColor("Color"), "intensidad", U.pNum("Intensidad relativa", 0.0, 500.0), "alcance", U.pNum("Alcance (m)", 0.1, 1000.0),
                "cono_interior", U.pNum("Cono interior (°)", 0.0, 89.0), "cono_exterior", U.pNum("Cono exterior (°)", 1.0, 89.0), "sombras", U.pBool("Sombras")),
            false, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    String id = U.str(a, "id");
                    EnvFx.Light l = id == null ? null : EnvFx.getLight(id);
                    if (l == null) throw new ToolError("Luz no encontrada: " + id, "Usa luz_listar");
                    fillLight(l, a);
                    EnvFx.touchLight(l);
                    refresh();
                    return EnvFx.lightJson(l);
                }
            });

        reg("luz_eliminar", "Eliminar luz", "Elimina una luz dinámica por id (el 'sol' del cielo solo se apaga).",
            U.schema(new String[]{"id"}, "id", U.pStr("Id de la luz")), false, true, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    String id = U.str(a, "id");
                    if (id == null || !EnvFx.removeLight(id)) throw new ToolError("Luz no encontrada: " + id, "Usa luz_listar");
                    refresh();
                    return new JSONObject().put("eliminada", id);
                }
            });

        reg("luz_listar", "Listar luces", "Lista las luces dinámicas (no incluye las 3 luces de estudio del motor).",
            U.schema(null), true, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    JSONArray ls = new JSONArray();
                    for (EnvFx.Light l : EnvFx.allLights()) ls.put(EnvFx.lightJson(l));
                    return new JSONObject().put("luces", ls).put("total", ls.length());
                }
            });
    }

    static String join(String[] a) { StringBuilder sb = new StringBuilder(); for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(", "); sb.append(a[i]); } return sb.toString(); }

    static void fillLight(EnvFx.Light l, JSONObject a) throws Exception {
        float[] v;
        if ((v = U.vec(a, 3, "posicion", "position")) != null) l.pos = v;
        if ((v = U.vec(a, 3, "direccion", "direction")) != null) l.dir = U.norm3(v[0], v[1], v[2]);
        else if ((v = U.vec(a, 3, "objetivo", "target")) != null) l.dir = U.norm3(v[0] - l.pos[0], v[1] - l.pos[1], v[2] - l.pos[2]);
        float[] c = U.color(a, "color"); if (c != null) l.color = U.toLinear(c);
        Float f;
        if ((f = U.num(a, "intensidad", "intensity")) != null) l.intensity = U.clamp(f, 0f, 500f);
        if ((f = U.num(a, "alcance", "radius")) != null) l.radius = U.clamp(f, 0.1f, 1000f);
        if ((f = U.num(a, "cono_interior")) != null) l.inner = f;
        if ((f = U.num(a, "cono_exterior")) != null) l.outer = f;
        if (l.inner > l.outer) l.inner = l.outer;
        Boolean b;
        if ((b = U.bool(a, "sombras", "shadows")) != null) l.shadows = b;
        if ((b = U.bool(a, "activa", "on")) != null) l.on = b;
    }

    static void mergePost(JSONObject a) {
        EnvFx.Post p = EnvFx.post;
        synchronized (EnvFx.LOCK) {
            JSONObject o; Float f; Boolean b; Integer n; String s; float[] c;
            if ((o = U.obj(a, "bloom")) != null) {
                p.bloom = U.bool(o, true, "activo", "activa");
                if ((f = U.num(o, "intensidad")) != null) p.bloomStrength = U.clamp(f, 0f, 1f);
                if ((n = U.integer(o, "niveles")) != null) p.bloomLevels = Math.max(3, Math.min(11, n));
                if ((b = U.bool(o, "destellos")) != null) p.lensFlare = b;
                if ((b = U.bool(o, "estrella")) != null) p.starburst = b;
                if ((b = U.bool(o, "umbral")) != null) p.bloomThreshold = b;
                if ((f = U.num(o, "umbral_valor")) != null) p.bloomHighlight = f;
            }
            if ((o = U.obj(a, "niebla", "fog")) != null) {
                p.fog = U.bool(o, true, "activa", "activo");
                if ((f = U.num(o, "densidad")) != null) p.fogDensity = U.clamp(f, 0f, 1f);
                if ((f = U.num(o, "inicio")) != null) p.fogStart = Math.max(0f, f);
                if ((f = U.num(o, "altura")) != null) p.fogHeight = f;
                if ((f = U.num(o, "caida_altura")) != null) p.fogFalloff = Math.max(0.01f, f);
                if ((f = U.num(o, "opacidad_max")) != null) p.fogMaxOpacity = U.clamp(f, 0f, 1f);
                if ((f = U.num(o, "brillo_sol")) != null) p.fogScatter = f;
                if ((c = U.color(o, "color")) != null) { p.fogColor = U.toLinear(c); p.fogFromSky = false; }
                if ((b = U.bool(o, "desde_cielo")) != null) { p.fogFromSky = b; if (b) p.fogColor = null; }
                if ((b = U.bool(o, "desde_ibl")) != null) p.fogFromIbl = b;
            }
            if ((o = U.obj(a, "profundidad_campo", "dof")) != null) {
                p.dof = U.bool(o, true, "activa", "activo");
                if ((f = U.num(o, "intensidad")) != null) p.dofStrength = U.clamp(f, 0.05f, 20f);
                if ((f = U.num(o, "distancia_foco")) != null) p.dofFocus = f;
                if (U.has(o, "auto") && U.bool(o, false, "auto")) p.dofFocus = -1f;
                if ((n = U.integer(o, "calidad")) != null) p.dofRings = Math.max(2, Math.min(10, n));
            }
            if ((o = U.obj(a, "vineta", "viñeta", "vignette")) != null) {
                p.vignette = U.bool(o, true, "activa", "activo");
                if ((f = U.num(o, "punto_medio")) != null) p.vigMid = U.clamp(f, 0f, 1f);
                if ((f = U.num(o, "redondez")) != null) p.vigRound = U.clamp(f, 0f, 1f);
                if ((f = U.num(o, "suavidad")) != null) p.vigFeather = U.clamp(f, 0.05f, 1f);
                if ((c = U.color(o, "color")) != null) p.vigColor = new float[]{c[0], c[1], c[2], 1f};
            }
            if ((o = U.obj(a, "reflejos_pantalla", "ssr")) != null) {
                p.ssr = U.bool(o, true, "activo", "activa");
                if ((f = U.num(o, "grosor")) != null) p.ssrThickness = f;
                if ((f = U.num(o, "distancia_max")) != null) p.ssrMax = f;
                if ((f = U.num(o, "paso")) != null) p.ssrStride = f;
            }
            if ((o = U.obj(a, "oclusion_ambiental", "ssao", "ao")) != null) {
                p.ao = U.bool(o, true, "activa", "activo");
                if ((f = U.num(o, "radio")) != null) p.aoRadius = Math.max(0.01f, f);
                if ((f = U.num(o, "intensidad")) != null) p.aoIntensity = Math.max(0f, f);
                if ((f = U.num(o, "potencia")) != null) p.aoPower = Math.max(0.1f, f);
                if ((n = U.integer(o, "calidad")) != null) p.aoQuality = Math.max(0, Math.min(3, n));
                if ((s = U.str(o, "tipo")) != null) p.aoGtao = s.equalsIgnoreCase("gtao");
                if ((b = U.bool(o, "sombras_contacto")) != null) p.aoContact = b;
            }
            if ((o = U.obj(a, "color", "grading")) != null) {
                p.gradeSet = true;
                if ((s = U.str(o, "tonemapper", "mapeo")) != null) p.tone = s.toLowerCase();
                if ((f = U.num(o, "contraste")) != null) p.contrast = U.clamp(f, 0f, 2f);
                if ((f = U.num(o, "saturacion")) != null) p.saturation = U.clamp(f, 0f, 2f);
                if ((f = U.num(o, "vibrancia")) != null) p.vibrance = U.clamp(f, -1f, 1f);
                if ((f = U.num(o, "temperatura")) != null) p.temperature = U.clamp(f, -1f, 1f);
                if ((f = U.num(o, "tinte")) != null) p.tint = U.clamp(f, -1f, 1f);
                if ((f = U.num(o, "exposicion")) != null) p.gradeExposure = U.clamp(f, -5f, 5f);
            }
            if ((o = U.obj(a, "antialiasing", "aa")) != null) {
                if ((n = U.integer(o, "msaa")) != null) p.msaa = n;
                if ((b = U.bool(o, "fxaa")) != null) p.fxaa = b;
                if ((b = U.bool(o, "taa")) != null) p.taa = b;
            }
            if ((o = U.obj(a, "sombras", "shadows")) != null) {
                if ((s = U.str(o, "tipo")) != null) p.shadowType = s.toLowerCase();
                if ((f = U.num(o, "suavizado")) != null) p.softShadow = Math.max(0f, f);
            }
        }
        EnvFx.bumpPost();
    }

    static void registerExtra() {
        try { registerPbr(); } catch (Throwable t) { Log.e(TAG, "registro pbr", t); }
        try { registerTerrain(); } catch (Throwable t) { Log.e(TAG, "registro terreno", t); }
        try { registerCam(); } catch (Throwable t) { Log.e(TAG, "registro cam", t); }
        try { registerArq(); } catch (Throwable t) { Log.e(TAG, "registro arq", t); }
        try { registerFx(); } catch (Throwable t) { Log.e(TAG, "registro fx", t); }
        try { registerPj(); } catch (Throwable t) { Log.e(TAG, "registro personaje", t); }
        try { registerHelp(); } catch (Throwable t) { Log.e(TAG, "registro ayuda", t); }
    }

    static void registerTerrain() {
        reg("terreno_crear", "Crear terreno",
            "Genera un terreno por mapa de alturas (ruido fractal) con erosión opcional y lo añade a la escena centrado en su posición. Tipos: " + join(Terrain.TIPOS)
            + ". El id devuelto sirve para esculpir, erosionar, consultar alturas, apoyar objetos y dispersar vegetación. Acepta también posicion, nombre y color como cualquier objeto. "
            + "Para un aspecto realista aplica después material_pbr (p.ej. preset roca con capa nieve en altura).",
            U.schema(null,
                "tipo", U.pEnum("Forma del relieve", Terrain.TIPOS),
                "ancho", U.pNum("Tamaño en X (m)", 2.0, 5000.0), "largo", U.pNum("Tamaño en Z (m)", 2.0, 5000.0),
                "altura", U.pNum("Desnivel máximo (m)", 0.1, 3000.0),
                "resolucion", U.pInt("Vértices por lado 17..385 (def. 129; 385 ≈ 295k triángulos)", 17, 385),
                "semilla", U.pInt("Semilla aleatoria", 0, 1000000),
                "escala_rasgos", U.pNum("Tamaño aproximado de las formas principales (m)", 2.0, 5000.0),
                "octavas", U.pInt("Detalle fractal 1..8", 1, 8), "rugosidad", U.pNum("Persistencia 0.2..0.9", 0.2, 0.9),
                "borde", U.pNum("Caída a cero hacia los bordes 0..1 (isla=1)", 0.0, 1.0),
                "erosion_hidraulica", U.pInt("Gotas de erosión por agua (0..400000; 30000-100000 da valles y cauces)", 0, 400000),
                "erosion_termica", U.pInt("Iteraciones de deslizamiento de talud 0..60", 0, 60),
                "talud_grados", U.pNum("Ángulo de reposo para erosión térmica", 10.0, 60.0),
                "contraste_relieve", U.pNum("Exponente del relieve (>1 valles más anchos, <1 cumbres más anchas)", 0.3, 3.0),
                "elevacion_base", U.pNum("Altura mínima sobre el origen (m)", -1000.0, 1000.0),
                "nombre", U.pStr("Nombre del objeto"), "posicion", U.pVec("Posición del centro", 3), "color", U.pColor("Color base")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Terrain.create(a); } });

        reg("terreno_esculpir", "Esculpir terreno",
            "Pincel sobre un terreno de terreno_crear. Modos: subir, bajar, aplanar (a altura_objetivo o a la del centro), suavizar, ruido. Coordenadas del mundo. Admite un trazo de varios puntos.",
            U.schema(new String[]{"id"},
                "id", U.pStr("Id del terreno"), "modo", U.pEnum("Acción del pincel", "subir", "bajar", "aplanar", "suavizar", "ruido"),
                "centro", U.pVec("Punto [x,z] del mundo", 2), "trazo", U.pArr("Varios puntos [[x,z],...] (máx. 200)", U.pVec(null, 2)),
                "radio", U.pNum("Radio del pincel (m)", 0.1, 2000.0), "fuerza", U.pNum("Metros por aplicación (subir/bajar/ruido) o 0..1 (aplanar/suavizar)", -1000.0, 1000.0),
                "altura_objetivo", U.pNum("Altura Y del mundo para aplanar"), "semilla", U.pInt("Semilla del modo ruido", 0, 100000)),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Terrain.sculpt(a); } });

        reg("terreno_erosionar", "Erosionar terreno", "Aplica erosión hidráulica (gotas) y/o térmica (taludes) a un terreno existente, creando cauces y laderas más naturales.",
            U.schema(new String[]{"id"}, "id", U.pStr("Id del terreno"), "hidraulica", U.pInt("Gotas 0..400000 (def. 30000)", 0, 400000),
                "termica", U.pInt("Iteraciones 0..60", 0, 60), "talud_grados", U.pNum("Ángulo de reposo", 10.0, 60.0), "semilla", U.pInt("Semilla", 0, 100000)),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Terrain.erode(a); } });

        reg("terreno_altura", "Altura del terreno", "Devuelve altura Y, normal y pendiente del terreno en puntos [x,z] del mundo (hasta 500). Útil para colocar edificios, caminos y personajes.",
            U.schema(new String[]{"id", "puntos"}, "id", U.pStr("Id del terreno"), "puntos", U.pArr("Puntos [[x,z],...]", U.pVec(null, 2))),
            true, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Terrain.heights(a); } });

        reg("apoyar_en_terreno", "Apoyar objetos en el terreno", "Baja/sube cada objeto para que su base toque el terreno en su posición (x,z).",
            U.schema(new String[]{"terreno_id", "objetos"}, "terreno_id", U.pStr("Id del terreno"), "objetos", U.pArr("Ids de objetos", U.pStr(null)),
                "desplazamiento_y", U.pNum("Altura extra sobre el suelo (m)")),
            false, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Terrain.place(a); } });

        reg("vegetacion_dispersar", "Dispersar vegetación / rocas",
            "Crea de golpe bosques, arbustos, palmeras, hierba o rocas procedurales (cada instancia con tamaño, giro e inclinación distintos) y los fusiona en pocas mallas para rendir bien. "
            + "Tipos: " + join(Flora.TIPOS) + ". Sobre un terreno respeta altura, pendiente y altitud. 'agrupamiento' crea claros y manchas de bosque. Devuelve los ids creados (troncos y follaje separados).",
            U.schema(null,
                "tipo", U.pEnum("Especie", Flora.TIPOS), "cantidad", U.pInt("Instancias (1..20000, limitadas por max_triangulos)", 1, 20000),
                "terreno_id", U.pStr("Terreno sobre el que plantar"),
                "area", U.pObj("{rect:[x0,z0,x1,z1]} o {centro:[x,z], radio} en coordenadas del mundo (por defecto, todo el terreno)"),
                "altura_min", U.pNum("Altura mínima de cada ejemplar (m)"), "altura_max", U.pNum("Altura máxima (m)"),
                "separacion", U.pNum("Distancia mínima entre ejemplares (m)"), "pendiente_max", U.pNum("Pendiente máxima del suelo en grados", 0.0, 90.0),
                "altitud_min", U.pNum("Altura Y mínima del terreno donde crecen"), "altitud_max", U.pNum("Altura Y máxima"),
                "agrupamiento", U.pNum("0 = reparto uniforme, 1 = manchas densas con claros", 0.0, 1.0),
                "y_base", U.pNum("Altura del suelo si no hay terreno"), "semilla", U.pInt("Semilla", 0, 1000000),
                "color_follaje", U.pColor("Color del follaje/roca/hierba"), "color_tronco", U.pColor("Color del tronco"),
                "variantes_color", U.pInt("Divide en 1..3 objetos de tono ligeramente distinto", 1, 3),
                "max_triangulos", U.pInt("Presupuesto de triángulos (def. 250000)", 1000, 600000), "nombre", U.pStr("Nombre base"),
                "calidad", U.pInt("Detalle de árboles/helechos 0 (bajo) .. 2 (alto); def. 1", 0, 2),
                "junto_a", U.pArr("Plantar solo pegado a estos objetos (muros, torres): rincones, bases de muro", U.pStr(null)), "distancia", U.pNum("Con junto_a: distancia máxima al objeto (m, def. 1.5)", 0.1, 50.0),
                "lod_distancia", U.pNum("Si >0 crea también una versión simplificada que se ve más allá de esta distancia (m) y oculta la detallada", 5.0, 2000.0)),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Flora.scatter(a); } });
    }

    static void registerCam() {
        reg("camara_vista", "Vistas de cámara con nombre",
            "Guarda, recupera, lista o borra vistas de cámara con nombre (persisten entre sesiones). guardar usa la cámara actual (o ojo/objetivo/fov explícitos); ir mueve la cámara del visor a esa vista.",
            U.schema(null, "accion", U.pEnum("Qué hacer", "guardar", "ir", "listar", "borrar"), "nombre", U.pStr("Nombre de la vista"),
                "ojo", U.pVec("Posición de la cámara (solo guardar)", 3), "objetivo", U.pVec("Punto al que mira (solo guardar)", 3), "fov", U.pNum("Campo de visión en grados", 5.0, 120.0)),
            false, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = CamPlus.view(a); refresh(); return r; } });

        McpTools.INSTANCE.reg("camara_recorrido", "Recorrido de cámara (secuencia de imágenes)",
            "Renderiza una secuencia de fotogramas PNG moviendo la cámara por keyframes con spline suave, o en órbita alrededor de un punto. Guarda los PNG en la carpeta de exportación y devuelve una vista previa. "
            + "Hasta 60 fotogramas por llamada: para secuencias largas encadena llamadas con desde_frame y frames_totales. Admite los mismos ajustes de render que captura_pantalla (modo, iluminacion...) más los de ambiente_post (profundidad de campo enfoca al objetivo).",
            U.schema(null,
                "puntos", U.pArr("Keyframes [{ojo:[x,y,z], objetivo:[x,y,z], fov}] o [{vista:'nombre'}]", U.pObj(null)),
                "orbita", U.pObj("{centro:[x,y,z], radio, altura (sobre el centro), grados (360=vuelta completa), inicio_grados, fov, objetivo_y}"),
                "frames", U.pInt("Fotogramas a renderizar en esta llamada (1..60)", 1, 60),
                "frames_totales", U.pInt("Longitud total de la animación si se renderiza por tramos", 1, 100000),
                "desde_frame", U.pInt("Primer fotograma de este tramo (0 = inicio)", 0, 100000),
                "ancho", U.pInt("Ancho px (160..1920)", 160, 1920), "alto", U.pInt("Alto px (120..1080)", 120, 1080),
                "interpolacion", U.pEnum("Tipo de curva", "spline", "lineal"), "aceleracion", U.pEnum("Perfil de velocidad", "lineal", "suave"),
                "bucle", U.pBool("Cerrar el recorrido en bucle"), "carpeta", U.pStr("Nombre de la carpeta de salida"), "vista_previa", U.pBool("Incluir imagen de vista previa (def. sí)")),
            false, false, false, new Function1<Args, ToolResult>() {
                @Override public ToolResult invoke(Args args) {
                    try { return CamPlus.sequence(args.getJ()); }
                    catch (ToolError te) { return ToolResult.Companion.error(te.getMessage(), te.getHint()); }
                    catch (Throwable t) { Log.e(TAG, "recorrido", t); return ToolResult.Companion.error(t.getClass().getSimpleName() + ": " + t.getMessage(), null); }
                }
            });
    }

    // ---------------------------------------------------------------------
    static Object[] with(Object[] base, Object... extra) { Object[] r = new Object[base.length + extra.length]; System.arraycopy(base, 0, r, 0, base.length); System.arraycopy(extra, 0, r, base.length, extra.length); return r; }
    static Object[] common() {
        return new Object[]{"posicion", U.pVec("Posición del punto base [x,y,z]", 3), "giro", U.pNum("Giro sobre el eje Y en grados", -360.0, 360.0), "pieza", U.pStr("Nombre del objeto"),
            "color", U.pColor("Color de la piedra/material principal"), "textura", U.pEnum("Aplicar automáticamente esta textura PBR a la piedra", PbrGen.PRESETS), "escala_textura", U.pNum("Metros por repetición de la textura (def. 2)", 0.05, 50.0)};
    }

    static void registerArq() {
        reg("arco_gotico", "Arco gótico",
            "Arco apuntado con trazas reales (centros de curvatura) y jambas. tipo: ojival (equilátero), lanceolado (esbelto), rebajado, tudor, redondo. Con muro=true genera un muro con vano en forma de arco (puerta/portal) en lugar del anillo suelto. Mira hacia +Z local.",
            U.schema(null, with(common(), "ancho", U.pNum("Luz del arco (m)", 0.3, 40.0), "tipo", U.pEnum("Forma", "ojival", "lanceolado", "rebajado", "tudor", "redondo"), "factor", U.pNum("Radio/luz si no usas tipo: 0.5 redondo, 1 equilátero, 1.5 lanceolado", 0.5, 3.0),
                "altura_arranque", U.pNum("Altura de las jambas hasta el arranque (m)", 0.0, 40.0), "grosor_arco", U.pNum("Espesor del anillo (m)", 0.05, 4.0), "profundidad", U.pNum("Fondo del muro/arco (m)", 0.05, 10.0),
                "muro", U.pBool("Muro con vano en vez de anillo suelto"), "muro_alto", U.pNum("Alto del muro (m)"), "muro_ancho", U.pNum("Ancho del muro (m)"), "segmentos", U.pInt("Segmentos de la curva", 4, 32))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq.arco(a); } });
        reg("ventana_gotica", "Ventana gótica con tracería y vidrieras",
            "Ventana apuntada con montantes, sub-arcos, óculo o trébol y vidrieras de colores (translúcidas y con brillo propio). Crea además luces cálidas reales hacia fuera (y dentro) para que el resplandor ilumine la piedra vecina. Partes: piedra + vidrio1..5. Mira hacia +Z local.",
            U.schema(null, with(common(), "ancho", U.pNum("Ancho (m)", 0.3, 12.0), "alto", U.pNum("Alto total hasta el vértice (m)", 0.6, 30.0), "luces", U.pInt("Número de calles verticales 1..4", 1, 4),
                "tipo", U.pEnum("Forma del arco", "ojival", "lanceolado", "rebajado", "tudor", "redondo"), "traceria", U.pEnum("Remate", "oculo", "trebol", "ninguna"), "grosor_marco", U.pNum("Espesor del marco (m)", 0.04, 1.0), "profundidad", U.pNum("Fondo (m)", 0.08, 3.0),
                "vidrio", U.pBool("Incluir vidrieras (def. sí)"), "paleta", U.pInt("0 medieval, 1 cálida, 2 fría", 0, 2), "emisivo", U.pBool("Vidrio con brillo propio"), "emision", U.pNum("Intensidad del brillo del vidrio", 0.0, 5.0),
                "luz", U.pBool("Crear luces cálidas asociadas (def. sí)"), "luz_color", U.pColor("Color de la luz"), "luz_intensidad", U.pNum("Intensidad relativa", 0.0, 50.0), "luz_alcance", U.pNum("Alcance (m)", 1.0, 100.0), "luz_interior", U.pBool("Luz también hacia el interior (def. sí)"), "semilla", U.pInt("Variación de colores", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = Arq.ventana(a); refresh(); return r; } });
        reg("puerta_madera", "Puerta de madera con herrajes",
            "Puerta de tablones con cabezas de clavo, bandas de hierro, aldaba y marco de piedra opcional (ojival o recto). Partes: madera, hierro, piedra.",
            U.schema(null, with(common(), "ancho", U.pNum("Ancho (m)", 0.4, 8.0), "alto", U.pNum("Alto total (m)", 0.8, 12.0), "ojival", U.pBool("Remate apuntado (def. sí)"), "tipo", U.pEnum("Forma del arco", "ojival", "lanceolado", "rebajado", "tudor", "redondo"),
                "tablones", U.pInt("Número de tablones", 3, 16), "bandas", U.pInt("Bandas de hierro 2..5", 2, 5), "grosor", U.pNum("Grosor de la hoja (m)", 0.03, 0.6), "marco", U.pBool("Incluir marco de piedra (def. sí)"),
                "color_madera", U.pColor("Madera"), "color_hierro", U.pColor("Herrajes"), "semilla", U.pInt("Variación", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq.puerta(a); } });
        reg("boveda_cruceria", "Bóveda de crucería",
            "Bóveda de crucería con casquetes, nervios diagonales, formeros y perpiaños y claves. Hasta 5×5 tramos. Se coloca a la altura de arranque sobre columnas o muros. Mira hacia abajo (intradós visible desde -Y).",
            U.schema(null, with(common(), "largo_x", U.pNum("Luz en X de cada tramo (m)", 0.8, 40.0), "largo_z", U.pNum("Luz en Z de cada tramo (m)", 0.8, 40.0), "arranque", U.pNum("Altura del arranque (m)", 0.0, 60.0),
                "tipo", U.pEnum("Perfil de los arcos", "ojival", "lanceolado", "rebajado", "tudor", "redondo"), "factor", U.pNum("Radio/luz", 0.5, 3.0), "bahias_x", U.pInt("Tramos en X 1..5", 1, 5), "bahias_z", U.pInt("Tramos en Z 1..5", 1, 5),
                "espesor", U.pNum("Espesor de la plementería (m)", 0.03, 2.0), "nervios", U.pBool("Con nervios (def. sí)"), "tercerones", U.pBool("Añadir tercerones"), "ancho_nervio", U.pNum("Ancho del nervio (m)"), "alto_nervio", U.pNum("Canto del nervio (m)"), "resolucion", U.pInt("Malla de la plementería 4..24", 4, 24))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.boveda(a); } });
        reg("contrafuerte_volante", "Contrafuerte volante",
            "Arbotante: pilar escalonado con pináculo y arco volante que se apoya en el muro (plano x=0, el pilar queda en x=distancia hacia +X local). repetir crea una serie a lo largo del muro (eje Z).",
            U.schema(null, with(common(), "alto_muro", U.pNum("Altura del muro (m)", 2.0, 80.0), "alto_pilar", U.pNum("Altura del pilar (m)", 2.0, 80.0), "distancia", U.pNum("Distancia muro-pilar (m)", 1.0, 30.0), "ancho", U.pNum("Ancho del pilar (m)"), "profundidad_pilar", U.pNum("Fondo del pilar (m)"),
                "curvatura", U.pNum("Curvatura del arco volante (m)"), "grosor_arco", U.pNum("Espesor del arco (m)"), "repetir", U.pInt("Número de contrafuertes 1..14", 1, 14), "separacion", U.pNum("Separación entre ellos (m)"))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.contrafuerte(a); } });
        reg("pinaculo", "Pináculo", "Pináculo gótico con cornisa, aguja, crochets y remate. cantidad crea una hilera.",
            U.schema(null, with(common(), "base", U.pNum("Lado de la base (m)", 0.1, 8.0), "alto", U.pNum("Altura (m)", 0.3, 40.0), "cantidad", U.pInt("Cantidad en hilera 1..40", 1, 40), "separacion", U.pNum("Separación (m)"), "crochets", U.pBool("Con crochets (def. sí)"), "semilla", U.pInt("Variación", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.pinaculo(a); } });
        reg("almenas", "Almenas irregulares", "Merlones con silueta irregular sobre un parapeto, en línea recta, polilínea o círculo (torres). Coordenadas locales (x,z).",
            U.schema(null, with(common(), "largo", U.pNum("Longitud si es recta (m)"), "puntos", U.pArr("Polilínea [[x,z],...]", U.pVec(null, 2)), "cerrado", U.pBool("Cerrar la polilínea"), "radio", U.pNum("Si se indica: almenas circulares de este radio (m)"),
                "ancho_merlon", U.pNum("Ancho del merlón (m)"), "hueco", U.pNum("Hueco entre merlones (m)"), "alto_merlon", U.pNum("Alto del merlón (m)"), "grosor", U.pNum("Grosor (m)"), "alto_parapeto", U.pNum("Alto del parapeto bajo los merlones (m)"),
                "irregularidad", U.pNum("Variación de tamaño y desgaste 0..0.6", 0.0, 0.6), "semilla", U.pInt("Variación", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.almenas(a); } });
        reg("gargola", "Gárgola", "Gárgola de piedra con cuerpo, cabeza con cuernos y orejas, patas, alas y cola; semilla cambia la pose. Sale hacia +Z desde el muro (z≈0).",
            U.schema(null, with(common(), "tamano", U.pNum("Escala (1 ≈ 1.3 m de largo)", 0.2, 6.0), "semilla", U.pInt("Variación", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.gargola(a); } });
        reg("escalera_caracol", "Escalera de caracol", "Escalera de caracol con peldaños en cuña, poste central, baranda helicoidal con balaustres y muro exterior opcional.",
            U.schema(null, with(common(), "radio", U.pNum("Radio exterior (m)", 0.5, 10.0), "radio_poste", U.pNum("Radio del poste (m)"), "alto", U.pNum("Altura total (m)", 0.5, 80.0), "pasos_vuelta", U.pInt("Peldaños por vuelta 6..28", 6, 28), "contrahuella", U.pNum("Altura de cada peldaño (m)"),
                "grosor_peldano", U.pNum("Grosor del peldaño (m)"), "sentido", U.pEnum("Sentido de giro al subir", "horario", "antihorario"), "baranda", U.pBool("Con baranda (def. sí)"), "muro_exterior", U.pBool("Con muro cilíndrico"))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.caracol(a); } });
        reg("torre", "Torre", "Torre redonda o cuadrada con talud en la base, matacanes sobre modillones, almenas y techo cónico/piramidal opcional (partes: piedra, techo).",
            U.schema(null, with(common(), "forma", U.pEnum("Planta", "redonda", "cuadrada"), "radio", U.pNum("Radio (o semilado) en m", 0.8, 40.0), "alto", U.pNum("Altura (m)", 2.0, 200.0), "talud", U.pNum("Ensanche de la base 0..1", 0.0, 1.0), "lados", U.pInt("Caras si es redonda", 12, 40),
                "almenas", U.pBool("Almenas (def. sí)"), "matacanes", U.pBool("Matacanes (def. sí)"), "techo", U.pEnum("Cubierta", "ninguno", "cono", "piramide"), "altura_techo", U.pNum("Altura de la cubierta (m)"), "alero", U.pNum("Vuelo del alero (m)"), "color_techo", U.pColor("Color de la cubierta"), "semilla", U.pInt("Variación", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.torre(a); } });
        reg("tejado", "Tejado", "Tejado a dos aguas, cuatro aguas, pirámide o cono con alero, grosor, cumbrera y hastiales de piedra. tejas=true añade tejas individuales escalonadas (más pesado). Recomendado: textura 'pizarra' o 'teja' con material_pbr.",
            U.schema(null, with(common(), "tipo", U.pEnum("Forma", "dos_aguas", "cuatro_aguas", "piramide", "conico"), "largo", U.pNum("Largo en X (m)", 0.5, 100.0), "ancho", U.pNum("Ancho en Z (m)", 0.5, 100.0), "pendiente", U.pNum("Inclinación en grados", 5.0, 80.0), "alero", U.pNum("Vuelo del alero (m)"), "grosor", U.pNum("Grosor del faldón (m)"),
                "cumbrera", U.pBool("Cumbrera (def. sí)"), "frontones", U.pBool("Hastiales de piedra (dos aguas)"), "tejas", U.pBool("Tejas individuales"), "teja_ancho", U.pNum("Ancho de teja (m)"), "teja_alto", U.pNum("Largo de teja (m)"), "max_triangulos", U.pInt("Presupuesto de tejas", 1000, 200000), "altura", U.pNum("Altura en piramide/cono (m)"), "semilla", U.pInt("Variación", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.tejado(a); } });
        reg("chimenea", "Chimenea", "Chimenea con fuste, cornisas de remate y conductos.", U.schema(null, with(common(), "ancho", U.pNum("Lado (m)"), "alto", U.pNum("Altura (m)"), "conductos", U.pInt("Tiros 1..4", 1, 4))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.chimenea(a); } });
        reg("muro_sillares", "Muro de sillares", "Muro de piedra tallada bloque a bloque (hiladas de altura variable, bloques escalonados, juntas e irregularidad) a lo largo de una polilínea, con talud y almenas opcionales. Sustituye a los muros de caja lisa.",
            U.schema(null, with(common(), "puntos", U.pArr("Trazado [[x,z],...] en coordenadas locales", U.pVec(null, 2)), "largo", U.pNum("Longitud si es recta (m)"), "alto", U.pNum("Altura (m)", 0.3, 100.0), "grosor", U.pNum("Grosor (m)", 0.1, 20.0), "alto_hilada", U.pNum("Altura de hilada (m)", 0.08, 3.0),
                "largo_bloque", U.pVec("[mín,máx] largo de bloque (m)", 2), "irregularidad", U.pNum("0..0.5", 0.0, 0.5), "junta", U.pNum("Junta (m)"), "talud", U.pNum("Inclinación hacia dentro 0..0.5", 0.0, 0.5), "almenas", U.pBool("Coronar con almenas"), "max_triangulos", U.pInt("Presupuesto (def. 90000)", 1000, 400000), "semilla", U.pInt("Variación", 0, 100000))),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Arq2.muro(a); } });
    }

    static void registerFx() {
        reg("decal_crear", "Decal (grietas, musgo, hollín...)",
            "Pega una textura con transparencia sobre una cara de un objeto o en un punto con normal. Tipos: " + join(DecalGen.TIPOS) + "; o textura_archivo/textura_base64 (PNG con alfa, para grafitis o manchas propias). Se proyecta en coordenadas del mundo y sigue al objeto decal si lo mueves.",
            U.schema(null, "objeto", U.pStr("Objeto sobre el que pegar"), "cara", U.pEnum("Cara del objeto", "+x", "-x", "+y", "-y", "+z", "-z"), "posicion", U.pVec("Punto del mundo (si no usas objeto)", 3), "normal", U.pVec("Normal de la superficie (con posicion)", 3),
                "tipo", U.pEnum("Tipo", DecalGen.TIPOS), "textura_archivo", U.pStr("Ruta de un PNG con alfa"), "textura_base64", U.pStr("PNG con alfa en base64"), "tamano", U.pVec("[ancho,alto] en m", 2), "desplazamiento", U.pVec("[u,v] desde el centro de la cara (m)", 2),
                "rotacion", U.pNum("Giro sobre la normal (grados)"), "opacidad", U.pNum("0..1", 0.0, 1.0), "color", U.pColor("Tinte"), "rugosidad", U.pNum("0..1", 0.0, 1.0), "separacion", U.pNum("Separación de la superficie (m, def. 0.025)", 0.001, 0.5), "semilla", U.pInt("Variación", 0, 100000), "nombre", U.pStr("Nombre")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = MatLib.decal(a); refresh(); return r; } });
        reg("agua_crear", "Agua con reflejos",
            "Superficie de agua (rectángulo o disco) con ondas animadas, color según profundidad, espuma y reflejos del cielo y de la escena visible (reflejos en pantalla, se activan solos). Con transparencia>0 se vuelve translúcida pero sin reflejo de escena.",
            U.schema(null, "forma", U.pEnum("Forma", "rectangulo", "disco"), "ancho", U.pNum("Ancho (m)"), "largo", U.pNum("Largo (m)"), "radio", U.pNum("Radio del disco (m)"), "posicion", U.pVec("Centro [x,y,z]; y = nivel del agua", 3),
                "color_profundo", U.pColor("Color en profundidad"), "color_superficie", U.pColor("Color superficial"), "ondas", U.pNum("Fuerza de las ondas 0..3", 0.0, 3.0), "velocidad", U.pNum("Velocidad"), "escala_olas", U.pNum("Tamaño de las olas (m)"),
                "espuma", U.pNum("0..1", 0.0, 1.0), "rugosidad", U.pNum("0.01..0.5", 0.01, 0.5), "transparencia", U.pNum("0 opaca .. 0.95", 0.0, 0.95), "activar_reflejos", U.pBool("Activar reflejos en pantalla (def. sí)"), "nombre", U.pStr("Nombre")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = MatLib.agua(a); refresh(); return r; } });
        reg("rayos_luz", "Rayos de luz (god rays)",
            "Haces de luz volumétricos aditivos (conos con degradado) que entran por un punto o por ventanas siguiendo una dirección (por defecto la del sol del cielo). Combínalos con niebla y bloom para el efecto de rayos entre torres.",
            U.schema(null, "origen", U.pVec("Punto de entrada [x,y,z]", 3), "ventanas", U.pArr("Objetos (vidrieras/huecos) de los que parten los haces", U.pStr(null)), "direccion", U.pVec("Dirección de la luz", 3), "largo", U.pNum("Longitud (m)", 0.5, 500.0),
                "radio_inicio", U.pNum("Radio inicial (m)"), "radio_fin", U.pNum("Radio final (m)"), "cantidad", U.pInt("Haces 1..14", 1, 14), "dispersion", U.pNum("Radio de reparto de los haces (m)"), "color", U.pColor("Color"), "intensidad", U.pNum("Brillo (def. 0.35)", 0.0, 10.0),
                "borde", U.pNum("Suavidad lateral (def. 1.6)"), "caida", U.pNum("Desvanecimiento a lo largo (def. 1.3)"), "semilla", U.pInt("Variación", 0, 100000), "nombre", U.pStr("Nombre")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = MatLib.rayos(a); refresh(); return r; } });
        reg("luz_emisiva", "Objetos emisivos con luz real",
            "Hace que unos objetos (ventanas, farolas, antorchas) emitan brillo propio y crea una luz puntual real junto a cada uno que ilumina la piedra cercana.",
            U.schema(new String[]{"objetos"}, "objetos", U.pArr("Ids de los objetos", U.pStr(null)), "color", U.pColor("Color cálido (def. #ffb45a)"), "emision", U.pNum("Brillo del objeto 0..5", 0.0, 5.0), "luz", U.pBool("Crear luces (def. sí)"), "intensidad", U.pNum("Intensidad relativa de la luz"), "alcance", U.pNum("Alcance (m)"),
                "eje", U.pEnum("Hacia dónde se desplaza la luz respecto al objeto", "+x", "-x", "+y", "-y", "+z", "-z"), "distancia", U.pNum("Desplazamiento (m)"), "luz_interior", U.pBool("Añadir también una luz al lado opuesto")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = MatLib.luzEmisiva(a); refresh(); return r; } });
        reg("efecto_quitar", "Quitar decal/agua/rayos", "Devuelve los objetos a su material normal (decals, agua, rayos). No borra los objetos.",
            U.schema(null, "id", U.pStr("Objeto"), "ids", U.pArr("Varios", U.pStr(null)), "todos", U.pBool("Todos")), false, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = MatLib.quitar(a); refresh(); return r; } });
        reg("hiedra", "Hiedra trepadora", "Hiedra con tallos ramificados y hojas que trepa por una cara (+x,-x,+z,-z) de un objeto (muro, torre). Crea tallos y dos tonos de hoja.",
            U.schema(new String[]{"objeto"}, "objeto", U.pStr("Muro o torre"), "cara", U.pEnum("Cara", "+x", "-x", "+z", "-z"), "altura_max", U.pNum("Altura máxima que alcanza (m)"), "semillas", U.pInt("Puntos de arranque en la base 1..40", 1, 40),
                "densidad", U.pNum("Densidad de hojas 0.05..1", 0.05, 1.0), "hoja_tamano", U.pNum("Tamaño de hoja (m)"), "max_hojas", U.pInt("Tope de hojas (def. 2500, máx. 8000)", 100, 8000), "color_hojas", U.pColor("Verde de las hojas"), "color_tallos", U.pColor("Tallos"), "separacion", U.pNum("Separación del muro (m)"), "semilla", U.pInt("Variación", 0, 100000), "nombre", U.pStr("Nombre")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = Ivy.grow(a); refresh(); return r; } });
        reg("lod_configurar", "LOD por distancia", "Oculta objetos más allá de distancia_max (y opcionalmente más cerca que distancia_min) de la cámara de cada vista. Para versiones cercanas/lejanas usa vegetacion_dispersar con lod_distancia. Filament ya descarta lo que queda fuera de cuadro; esto ahorra triángulos lejanos.",
            U.schema(null, "id", U.pStr("Objeto"), "ids", U.pArr("Varios", U.pStr(null)), "todos", U.pBool("Todos"), "nombre_contiene", U.pStr("Filtro de nombre con todos=true"), "distancia_max", U.pNum("Distancia máxima visible (m; 0 = sin límite)"), "distancia_min", U.pNum("Distancia mínima visible (m)"), "histeresis", U.pNum("0..0.5 para evitar parpadeo", 0.0, 0.5)),
            false, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = Lod.configure(a); refresh(); return r; } });
        reg("lod_listar", "Listar reglas LOD", "Muestra las reglas de LOD activas.", U.schema(null), true, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Lod.list(); } });
        reg("lod_quitar", "Quitar reglas LOD", "Elimina reglas de LOD y vuelve a mostrar los objetos.", U.schema(null, "id", U.pStr("Objeto"), "ids", U.pArr("Varios", U.pStr(null)), "todos", U.pBool("Todos")), false, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = Lod.remove(a); refresh(); return r; } });
        reg("estadisticas_escena", "Estadísticas de escena", "Triángulos totales, objetos más pesados y recomendaciones de optimización.", U.schema(null, "top", U.pInt("Objetos a listar (def. 12)", 3, 40)), true, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { return Lod.stats(a); } });
    }

    // ---------------------------------------------------------------------
    static JSONObject pjSchemaProps() {
        JSONObject cuerpo = U.pObj("Morfología (multiplicadores; 1 = media, sin límite práctico): {busto (tamaño), busto_proyeccion, busto_separacion, busto_altura (m), busto_caida (-1..2, 2 = colgante/alargado), cintura, caderas, gluteos, muslos, pantorrillas, vientre, hombros, brazos, cuello, torso (largo), piernas (largo), cabeza, espalda}");
        return cuerpo;
    }
    static Object[] pjProps() {
        return new Object[]{
            "nombre", U.pStr("Nombre del personaje"), "posicion", U.pVec("Posición de los pies [x,y,z]", 3), "giro", U.pNum("Giro sobre Y en grados (0 = mira a +Z)", -360.0, 360.0), "altura", U.pNum("Altura sin tacón (m, def. 1.70)", 0.5, 4.0),
            "calidad", U.pEnum("Resolución de la malla (baja ≈ 40k, media ≈ 80k, alta ≈ 200k triángulos)", "baja", "media", "alta"),
            "cuerpo", pjSchemaProps(),
            "piel", U.pObj("{tono: clara|media|morena|oscura, color: #hex}"),
            "rostro", U.pObj("{color_ojos, color_labios, color_cejas}"),
            "pelo", U.pObj("{estilo: largo_suelto|bob|corto|coleta|ninguno, color, largo (m), raya: izq|der|centro, mechones (40..700), semilla}"),
            "ropa", U.pObj("{top:{tipo: escote_v|redondo|cuello_alto|hombros_fuera|ninguno, mangas: largas|tres_cuartos|cortas|sin, escote 0..1, color, estampado: floral_azul|…preset PBR, holgura}, falda:{tipo: lapiz|evase|ninguna, dobladillo (m desde el suelo), textura: punto_acanalado|…, color, vuelo}, vestido:{...como top + dobladillo}, pantalon:{color, dobladillo}, ropa_interior:{tipo: encaje|ninguna, color}}"),
            "calzado", U.pObj("{tipo: tacon_peeptoe|sandalia|cerrado|bota|descalzo, altura_tacon (m), color, lazo (bool), color_lazo}"),
            "accesorios", U.pObj("{gafas:{forma: redonda|cuadrada|ojo_gato, montura}, pendientes:{radio, color}, collares:[{largo (m), color, colgante}], pulseras:{cantidad}, unas:{color}}"),
            "pose", U.pObj("{preset: t|a|reposo|manos_cadera|caminar|sentada, brazo_izq|brazo_der:{elevacion° (0 horizontal, 90 abajo), adelante°, codo°, muneca°}, pierna_izq|pierna_der:{adelante°, lateral°, rodilla°}, mano: caida|abierta|puno}")};
    }

    static void registerPj() {
        reg("personaje_crear", "Crear personaje humano",
            "Genera una persona completa y editable: cuerpo suave con morfología libre (busto, caderas, cintura, glúteos, muslos…; sin límites prácticos), rostro (ojos, cejas, labios, nariz), pelo con mechones que caen sobre el cuerpo, ropa ajustada a la forma (blusa con escote y mangas, falda lápiz o evasé, vestido, pantalón, encaje), calzado (tacón peep-toe con tiras y lazo, sandalia, cerrado, bota), gafas, pendientes de aro, collares, uñas y pose (T, A, reposo, caminar, sentada…). El cuerpo base es un maniquí liso (sin detalle anatómico) cubierto por la ropa. Crea un objeto por parte (piel, pelo, top, falda, calzado, joyas…) con texturas PBR (piel con pecas, floral, punto acanalado). Devuelve el id para personaje_editar.",
            U.schema(null, pjProps()), false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = PjTools.create(a); refresh(); return r; } });
        Object[] editProps = with(new Object[]{"id", U.pStr("Id del personaje (personaje_crear/personaje_listar)")}, pjProps());
        reg("personaje_editar", "Editar personaje",
            "Cambia cualquier parámetro de un personaje existente (solo envía lo que cambia: se fusiona con lo anterior) y regenera sus mallas conservando los ids y los materiales que hayas personalizado. Ejemplos: {id, cuerpo:{busto:3.2}}, {id, pose:{preset:'caminar'}}, {id, ropa:{falda:{tipo:'evase', color:'#aa3344'}}}, {id, pelo:{estilo:'coleta'}}. Para quitar algo, pon su objeto a null o tipo 'ninguno'.",
            U.schema(new String[]{"id"}, editProps), false, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = PjTools.edit(a); refresh(); return r; } });
        reg("personaje_plantilla", "Plantilla de personaje",
            "Plantillas listas: referencia_cantera (pelirroja con gafas, blusa floral azul con escote V y mangas 3/4, falda lápiz de punto acanalado, tacones blancos con lazo, collares dorados, T-pose), mujer_media, atleta, silueta_extrema. Con crear=true la crea en la escena (puedes sobreescribir cualquier parámetro); sin crear devuelve la especificación para ajustarla.",
            U.schema(null, "plantilla", U.pEnum("Plantilla", "referencia_cantera", "mujer_media", "atleta", "silueta_extrema"), "crear", U.pBool("Crearla en la escena"), "posicion", U.pVec("Posición de los pies", 3), "giro", U.pNum("Giro Y (°)"), "nombre", U.pStr("Nombre"),
                "cuerpo", U.pObj("Sobreescribe morfología"), "pose", U.pObj("Sobreescribe pose"), "ropa", U.pObj("Sobreescribe ropa"), "pelo", U.pObj("Sobreescribe pelo"), "calzado", U.pObj("Sobreescribe calzado"), "accesorios", U.pObj("Sobreescribe accesorios"), "calidad", U.pEnum("Resolución", "baja", "media", "alta")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = PjTools.template(a); refresh(); return r; } });
        reg("personaje_listar", "Listar personajes", "Lista los personajes creados, sus partes y las plantillas disponibles.", U.schema(null), true, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { return PjTools.list(); } });
        reg("personaje_especificacion", "Especificación de un personaje", "Devuelve el JSON completo de parámetros de un personaje (para copiarlo, ajustarlo o crear variantes).", U.schema(new String[]{"id"}, "id", U.pStr("Id")), true, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { return PjTools.spec(a); } });
        reg("personaje_eliminar", "Eliminar personaje", "Borra un personaje y todos sus objetos.", U.schema(new String[]{"id"}, "id", U.pStr("Id")), false, true, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = PjTools.delete(a); refresh(); return r; } });
        reg("camara_personaje", "Cámara sobre un personaje",
            "Coloca la cámara del visor para encuadrar al personaje: frente, espalda, espalda_elevada, tres_cuartos_izq/der, lateral, torso, rostro. Ajusta distancia, altura_camara y fov si quieres; guardar_como guarda la vista con nombre para camara_recorrido.",
            U.schema(new String[]{"id"}, "id", U.pStr("Id del personaje"), "vista", U.pEnum("Encuadre", "frente", "espalda", "espalda_elevada", "tres_cuartos_izq", "tres_cuartos_der", "lateral", "torso", "rostro"), "distancia", U.pNum("Distancia (m)"), "altura_camara", U.pNum("Altura de la cámara sobre el suelo del personaje (m)"), "fov", U.pNum("Campo de visión (°)", 5.0, 120.0), "guardar_como", U.pStr("Nombre para guardar la vista")),
            false, false, true, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = PjTools.camera(a); refresh(); return r; } });
        reg("escenario_cantera", "Escenario de cantera con lago",
            "Monta de golpe un escenario como el de la referencia: cielo nublado suave, terreno de cantera con mesetas y paredes de roca con hierba en lo llano, plataforma de adoquines con parches de musgo (superficie en y=0), lago con reflejos, árboles, arbustos y rocas, y atmósfera (GTAO, niebla ligera, bloom, viñeta). Todo queda como objetos editables.",
            U.schema(null, "semilla", U.pInt("Semilla del paisaje", 0, 100000), "plataforma", U.pNum("Ancho de la plataforma de adoquines (m)", 6.0, 100.0), "vegetacion", U.pBool("Plantar árboles, arbustos y rocas (def. sí)"), "cielo", U.pEnum("Preset de cielo", SkyGen.PRESETS)),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = Scenes.cantera(a); refresh(); return r; } });
        reg("suelo_adoquines", "Plataforma de adoquines",
            "Plataforma/suelo de piedra con textura PBR de adoquines y parches de musgo proyectados (decals). La cara superior queda en la y de 'posicion'.",
            U.schema(null, "ancho", U.pNum("Ancho (m)"), "largo", U.pNum("Largo (m)"), "alto", U.pNum("Grosor (m)"), "posicion", U.pVec("Centro de la cara superior", 3), "textura", U.pEnum("Textura", "adoquin", "grava", "sillares", "ladrillo", "roca", "concreto"), "escala_textura", U.pNum("Metros por repetición"), "parches_musgo", U.pInt("Decals de musgo 0..40", 0, 40), "semilla", U.pInt("Variación", 0, 100000), "nombre", U.pStr("Nombre")),
            false, false, false, new H() { @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = Scenes.adoquines(a); refresh(); return r; } });
    }

    static void registerHelp() {
        reg("plus_ayuda", "Guía de las herramientas Plus",
            "Resumen del flujo recomendado para crear entornos realistas con las herramientas de ambiente, terreno, vegetación, materiales PBR y cámara.",
            U.schema(null), true, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception {
                    String g = "FLUJO PARA UN ENTORNO REALISTA:\n"
                        + "1) terreno_crear {tipo:'montanas', ancho:400, altura:90, erosion_hidraulica:60000, erosion_termica:8}  (id del terreno)\n"
                        + "2) material_pbr {id:<terreno>, preset:'roca', escala_m:6, capa:{preset:'nieve', pendiente_min:0.62, altura_min:55, altura_suavidad:12}}\n"
                        + "3) vegetacion_dispersar {terreno_id, tipo:'conifera', cantidad:1500, altitud_max:40, pendiente_max:30, agrupamiento:0.6} (+ 'roca', 'arbusto', 'hierba')\n"
                        + "4) construcciones: apoyar_en_terreno {terreno_id, objetos:[...]} (o terreno_altura para leer cotas)\n"
                        + "5) ambiente_cielo {preset:'atardecer', luces_estudio:0}  → cielo, sol con sombras y luz ambiental coherentes\n"
                        + "6) ambiente_post {niebla:{activa:true, densidad:0.012, altura:20}, bloom:{activo:true}, oclusion_ambiental:{activa:true, tipo:'gtao', sombras_contacto:true}, color:{tonemapper:'agx', contraste:1.1}, vineta:{activa:true}}\n"
                        + "7) luz_crear para antorchas/ventanas (puntual o foco) y camara_vista / camara_recorrido para presentar.\n"
                        + "CASTILLO GOTICO: muro_sillares + torre (almenas, matacanes, techo) + arco_gotico {muro:true} para portales + ventana_gotica (vidrieras con luz) + puerta_madera + tejado {textura:'pizarra'} + contrafuerte_volante + pinaculo + gargola + almenas + escalera_caracol + boveda_cruceria. Texturiza con material_pbr (presets sillares, pizarra, teja) o con la opcion textura de cada pieza.\n"
                        + "DETALLE Y VIDA: decal_crear (grietas, musgo, hollin, humedad, oxido...), hiedra sobre muros, vegetacion_dispersar con arbol_roble/arbol_pino/arbol_sauce/helecho/hierba_alta/maleza (usa junto_a para rincones y lod_distancia), agua_crear para el foso, rayos_luz para god rays, luz_emisiva para ventanas y antorchas.\n"
                        + "RENDIMIENTO: estadisticas_escena y lod_configurar; en el A51 manten < 350k triangulos.\n"
                        + "PERSONAJES: personaje_plantilla {plantilla:'referencia_cantera', crear:true, posicion:[0,0,0]} crea una mujer con la apariencia de la referencia (pelirroja, gafas, blusa floral azul, falda de punto acanalado, tacones blancos); personaje_crear para diseñar uno propio y personaje_editar {id, cuerpo:{busto, busto_caida, caderas, gluteos, cintura, muslos...}, pose:{...}, ropa:{...}} para modificarlo. Morfologia sin limites (multiplicadores). Escenario: escenario_cantera (lago, adoquines, roca, cielo nublado) y camara_personaje {id, vista:'frente'|'espalda_elevada'|'rostro'}. Para fotorrealismo: ambiente_post (GTAO, niebla, bloom), material_pbr y calidad 'alta'.\n"
                        + "NOTAS: el mapeo PBR es triplanar en coordenadas del mundo (sin UV). Capturas y visor comparten los efectos. 'ambiente_post reiniciar:true' y 'ambiente_cielo activo:false' vuelven al estado original.";
                    return new JSONObject().put("guia", g.replace("\\n", "\n"));
                }
            });
    }

    static void registerPbr() {
        JSONObject mapDef = U.pObj("{ruta (archivo en el móvil) | base64 (PNG/JPG)}");
        reg("material_pbr", "Material PBR con texturas",
            "Aplica un material físico con texturas (albedo, normal, rugosidad/metal/AO) a uno o varios objetos con mapeo triplanar (sin UV). "
            + "Presets procedurales: " + join(PbrGen.PRESETS) + "; o mapas propios (albedo/normal/rugosidad/metalico/ao como ruta o base64). "
            + "Soporta una CAPA superior que se mezcla por pendiente y altura (nieve en cumbres y superficies planas, musgo, polvo...). "
            + "escala_m = tamaño real en metros de una repetición de la textura. Sustituye el material del objeto; material_pbr_quitar lo devuelve.",
            U.schema(null,
                "id", U.pStr("Id o nombre del objeto"), "ids", U.pArr("Varios objetos", U.pStr(null)), "todos", U.pBool("Aplicar a todos los objetos"),
                "nombre_contiene", U.pStr("Con todos=true: solo objetos cuyo nombre contenga este texto"),
                "preset", U.pEnum("Textura procedural", PbrGen.PRESETS),
                "albedo", mapDef, "normal", mapDef, "rugosidad", mapDef, "metalico", mapDef, "ao", mapDef,
                "normal_dx", U.pBool("El normal map es estilo DirectX (invierte el verde)"),
                "color", U.pColor("Tinte multiplicado sobre la textura"),
                "escala_m", U.pNum("Metros por repetición de la textura (def. 2)", 0.05, 100.0),
                "nitidez_mezcla", U.pNum("Nitidez de la mezcla triplanar 1..16 (def. 4)", 1.0, 16.0),
                "normal_fuerza", U.pNum("Relieve del normal map 0..4", 0.0, 4.0),
                "rugosidad_factor", U.pNum("Multiplicador de rugosidad", 0.0, 3.0),
                "metalico_factor", U.pNum("Multiplicador de metalicidad", 0.0, 3.0),
                "resolucion", U.pEnum("Resolución de texturas procedurales", "256", "512", "1024"),
                "semilla", U.pInt("Semilla de las texturas procedurales", 0, 100000),
                "capa", U.pObj("Capa superior: {preset|mapas, color, escala_m, pendiente_min 0..1 (normal.y mínima: 0.7=solo superficies casi planas), suavidad, altura_min(m), altura_suavidad, irregularidad 0..1}")),
            false, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = PbrMat.apply(a); refresh(); return r; }
            });
        reg("material_pbr_quitar", "Quitar material PBR", "Devuelve los objetos a su material normal (color/metal/rugosidad).",
            U.schema(null, "id", U.pStr("Objeto"), "ids", U.pArr("Varios", U.pStr(null)), "todos", U.pBool("Todos los que tengan material PBR")),
            false, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception { JSONObject r = PbrMat.remove(a); refresh(); return r; }
            });
        reg("material_pbr_listar", "Listar materiales PBR", "Lista los objetos con material PBR y los presets disponibles.",
            U.schema(null), true, false, true, new H() {
                @Override JSONObject run(JSONObject a) throws Exception { return PbrMat.list(); }
            });
    }
}
