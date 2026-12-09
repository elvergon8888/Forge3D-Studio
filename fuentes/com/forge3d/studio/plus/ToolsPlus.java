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
                "max_triangulos", U.pInt("Presupuesto de triángulos (def. 250000)", 1000, 600000), "nombre", U.pStr("Nombre base")),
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
