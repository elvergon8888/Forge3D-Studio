package com.forge3d.studio.plus;

import android.util.Log;
import com.forge3d.studio.engine.Camera3D;
import com.forge3d.studio.engine.RenderSettings;
import com.google.android.filament.AgxToneMapper;
import com.google.android.filament.Camera;
import com.google.android.filament.ColorGrading;
import com.google.android.filament.EntityManager;
import com.google.android.filament.Engine;
import com.google.android.filament.IndirectLight;
import com.google.android.filament.LightManager;
import com.google.android.filament.Scene;
import com.google.android.filament.Skybox;
import com.google.android.filament.Texture;
import com.google.android.filament.View;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Entorno extendido de Forge3D: cielo + IBL procedural, luces dinamicas, niebla, bloom, SSAO, DoF,
 * viñeta, reflejos y etalonaje. Se aplica desde FilamentHost.updateRig (gancho al final).
 */
public final class EnvFx {
    private EnvFx() {}
    private static final String TAG = "Forge3DPlus";
    static final Object LOCK = new Object();

    // ---------------- reflexion sobre FilamentHost ----------------
    private static boolean reflTried = false, reflOk = false;
    private static Field fEngine, fScene, fIbl, fLightEnt, fRecs, fView, fCapView, fGrading;

    private static Field fld(Class<?> c, String n) throws Exception { Field f = c.getDeclaredField(n); f.setAccessible(true); return f; }
    private static boolean initRefl() {
        if (reflTried) return reflOk;
        reflTried = true;
        try {
            Class<?> c = Class.forName("com.forge3d.studio.engine.FilamentHost");
            fEngine = fld(c, "engine"); fScene = fld(c, "scene"); fIbl = fld(c, "ibl"); fLightEnt = fld(c, "lightEnt");
            fRecs = fld(c, "recs"); fView = fld(c, "view"); fCapView = fld(c, "capView"); fGrading = fld(c, "grading");
            reflOk = true;
        } catch (Throwable t) { Log.e(TAG, "reflexion FilamentHost fallo", t); reflOk = false; }
        return reflOk;
    }
    @SuppressWarnings("unchecked")
    static Map<String, Object> recsMap() { try { if (!initRefl()) return null; return (Map<String, Object>) fRecs.get(null); } catch (Throwable t) { return null; } }
    public static Object hostField(String name) {
        try { Class<?> c = Class.forName("com.forge3d.studio.engine.FilamentHost"); return fld(c, name).get(null); } catch (Throwable t) { return null; }
    }

    // ---------------- estado: cielo ----------------
    static boolean skyOn = false;
    static SkyGen.Params sky = SkyGen.preset("despejado");
    static float skyIntensity = 35000f;
    static float iblUser = 1f;
    static boolean sunLightOn = true;
    static float studio = 1f;
    private static volatile int skyVer = 0;

    private static final class PendingSky {
        int ver; ByteBuffer cube; ByteBuffer irr; int size; int irrSize;
    }
    private static volatile PendingSky pendingSky;

    // ---------------- estado: post ----------------
    static final class Post {
        Boolean bloom; float bloomStrength = 0.12f; int bloomLevels = 6; boolean bloomThreshold = false; float bloomHighlight = 1000f; boolean lensFlare = false; boolean starburst = false;
        Boolean fog; float fogDensity = 0.02f; float fogStart = 0f; float fogHeight = 0f; float fogFalloff = 1f; float[] fogColor; boolean fogFromSky = true; float fogMaxOpacity = 1f; float fogScatter = -1f; boolean fogFromIbl = false;
        Boolean dof; float dofStrength = 1f; float dofFocus = -1f; int dofRings = 4;
        Boolean vignette; float vigMid = 0.5f, vigRound = 0.6f, vigFeather = 0.5f; float[] vigColor = new float[]{0, 0, 0, 1};
        Boolean ssr; float ssrThickness = 0.1f, ssrBias = 0.01f, ssrMax = 3f, ssrStride = 2f;
        Boolean ao; float aoRadius = 0.3f, aoIntensity = 1f, aoPower = 1f, aoBias = 0.0005f; int aoQuality = 2; boolean aoGtao = false; boolean aoContact = false;
        String tone; float contrast = 1f, saturation = 1f, vibrance = 0f, temperature = 0f, tint = 0f, gradeExposure = 0f; boolean gradeSet = false;
        Integer msaa; Boolean fxaa; Boolean taa;
        String shadowType; float softShadow = -1f;
    }
    static final Post post = new Post();
    private static volatile int postVer = 0;

    // ---------------- estado: luces ----------------
    public static final class Light {
        public String id, tipo = "puntual"; public boolean on = true, shadows = false;
        public float[] color = new float[]{1, 1, 1};   // lineal
        public float intensity = 1f;                   // relativo (1 = 100000 lux / cd a 1 m)
        public float[] pos = new float[]{0, 3, 0}, dir = new float[]{0, -1, 0};
        public float radius = 20f;                     // alcance (m) para puntual/foco
        public float inner = 20f, outer = 35f;         // conos (grados) foco
        public float sunRadius = 0.53f;
        public boolean system = false;
        int entity = 0; boolean dirty = true, inScene = false;
    }
    static final LinkedHashMap<String, Light> lights = new LinkedHashMap<String, Light>();
    static final List<Integer> removeQueue = new ArrayList<Integer>();
    private static volatile boolean lightsDirty = false;
    private static int lightSeq = 1;

    // ---------------- gpu ----------------
    private static Skybox gSky; private static IndirectLight gIbl; private static Texture gSkyTex, gIrrTex;
    private static boolean skyAttached = false, lastTransparent = false; private static float builtSkyIntensity = -1f;
    private static ColorGrading gGrade;
    private static final WeakHashMap<View, Integer> viewKey = new WeakHashMap<View, Integer>();
    private static boolean studioWasModified = false;
    private static String lastError = null;

    // =====================================================================
    //  GANCHO (hilo de render)
    // =====================================================================
    public static void afterRig(Camera3D cam3d, RenderSettings st, Camera fcam, View v) {
        try { tick(cam3d, st, fcam, v); }
        catch (Throwable t) {
            String m = t.getClass().getSimpleName() + ": " + t.getMessage();
            if (!m.equals(lastError)) { lastError = m; Log.e(TAG, "EnvFx.tick", t); }
        }
    }

    private static void tick(Camera3D cam3d, RenderSettings st, Camera fcam, View v) throws Exception {
        if (!initRefl()) return;
        Engine e = (Engine) fEngine.get(null); Scene sc = (Scene) fScene.get(null);
        if (e == null || sc == null) return;
        boolean transparent = st.getTransparent();
        IndirectLight appIbl = (IndirectLight) fIbl.get(null);

        // ----- cielo + IBL -----
        boolean wantSky; PendingSky ps;
        synchronized (LOCK) { wantSky = skyOn; ps = pendingSky; if (ps != null) pendingSky = null; }
        if (wantSky) {
            if (ps != null) buildSky(e, ps);
            if (gSkyTex != null) {
                if (builtSkyIntensity != skyIntensity) { rebuildSkybox(e); }
                if (!skyAttached || lastTransparent != transparent) {
                    sc.setIndirectLight(gIbl);
                    sc.setSkybox(transparent ? null : gSky);
                    skyAttached = true; lastTransparent = transparent;
                }
                float base = appIbl != null ? appIbl.getIntensity() : 30000f;
                gIbl.setIntensity(base * sky.iblScale * iblUser);
            }
        } else if (skyAttached) {
            sc.setSkybox(null);
            if (appIbl != null) sc.setIndirectLight(appIbl);
            destroySky(e);
            skyAttached = false;
        }

        // ----- luces de estudio del motor -----
        applyStudio(e);

        // ----- luces dinamicas -----
        if (lightsDirty) syncLights(e, sc);

        // ----- opciones de vista -----
        if (resetViews) { flushReset(e, v); resetViews = false; }
        applyView(e, v, cam3d, fcam, transparent);

        // ----- LOD por distancia (camara de esta vista) -----
        Lod.tick(e, cam3d, sc);

        // ----- texturas PBR por objeto -----
        PbrMat.tick(e);
    }

    // ---------------- cielo ----------------
    private static void buildSky(Engine e, PendingSky ps) {
        destroySky(e);
        gSkyTex = new Texture.Builder().width(ps.size).height(ps.size).levels(levelsFor(ps.size)).sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .format(Texture.InternalFormat.SRGB8_A8).usage(Texture.Usage.DEFAULT | Texture.Usage.GEN_MIPMAPPABLE).build(e);
        gSkyTex.setImage(e, 0, 0, 0, 0, ps.size, ps.size, 6, new Texture.PixelBufferDescriptor(ps.cube, Texture.Format.RGBA, Texture.Type.UBYTE));
        gSkyTex.generateMipmaps(e);
        gIrrTex = new Texture.Builder().width(ps.irrSize).height(ps.irrSize).levels(1).sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .format(Texture.InternalFormat.SRGB8_A8).usage(Texture.Usage.DEFAULT).build(e);
        gIrrTex.setImage(e, 0, 0, 0, 0, ps.irrSize, ps.irrSize, 6, new Texture.PixelBufferDescriptor(ps.irr, Texture.Format.RGBA, Texture.Type.UBYTE));
        gIbl = new IndirectLight.Builder().reflections(gSkyTex).irradiance(gIrrTex).intensity(30000f).build(e);
        rebuildSkybox(e);
        skyAttached = false; // fuerza reasignar a la escena
    }
    private static void rebuildSkybox(Engine e) {
        Scene sc = null;
        try { sc = (Scene) fScene.get(null); } catch (Throwable t) { }
        if (gSky != null) { if (sc != null && skyAttached) sc.setSkybox(null); e.destroySkybox(gSky); gSky = null; }
        gSky = new Skybox.Builder().environment(gSkyTex).showSun(false).intensity(skyIntensity).build(e);
        builtSkyIntensity = skyIntensity;
        skyAttached = false;
    }
    private static void destroySky(Engine e) {
        if (gSky != null) { e.destroySkybox(gSky); gSky = null; }
        if (gIbl != null) { e.destroyIndirectLight(gIbl); gIbl = null; }
        if (gSkyTex != null) { e.destroyTexture(gSkyTex); gSkyTex = null; }
        if (gIrrTex != null) { e.destroyTexture(gIrrTex); gIrrTex = null; }
        builtSkyIntensity = -1f;
    }
    private static int levelsFor(int size) { int l = 1; while (size > 1) { size >>= 1; l++; } return l; }

    // ---------------- luces de estudio ----------------
    private static void applyStudio(Engine e) throws Exception {
        int[] ent = (int[]) fLightEnt.get(null);
        if (ent == null) return;
        float f; synchronized (LOCK) { f = studio; }
        if (f == 1f && !studioWasModified) return;
        LightManager lm = e.getLightManager();
        for (int i = 0; i < ent.length; i++) {
            if (ent[i] == 0) continue;
            int inst = lm.getInstance(ent[i]);
            if (inst == 0) continue;
            if (f != 1f) lm.setIntensity(inst, lm.getIntensity(inst) * f);
            if (i == 0) lm.setShadowCaster(inst, f > 0.001f);
        }
        studioWasModified = (f != 1f);
    }

    // ---------------- luces dinamicas ----------------
    private static void syncLights(Engine e, Scene sc) {
        List<Light> todo = new ArrayList<Light>(); List<Integer> rem;
        synchronized (LOCK) {
            lightsDirty = false;
            for (Light l : lights.values()) if (l.dirty) { todo.add(l); l.dirty = false; }
            rem = new ArrayList<Integer>(removeQueue); removeQueue.clear();
        }
        LightManager lm = e.getLightManager();
        for (Integer ent : rem) {
            try { sc.remove(ent); lm.destroy(ent); EntityManager.get().destroy(ent); } catch (Throwable t) { Log.w(TAG, "quitar luz", t); }
        }
        for (Light l : todo) {
            try {
                if (l.entity == 0) l.entity = EntityManager.get().create();
                else { if (lm.hasComponent(l.entity)) lm.destroy(l.entity); }
                LightManager.Type tp = l.tipo.equals("sol") ? LightManager.Type.SUN : (l.tipo.equals("direccional") ? LightManager.Type.DIRECTIONAL
                    : (l.tipo.equals("foco") ? LightManager.Type.SPOT : LightManager.Type.POINT));
                LightManager.Builder b = new LightManager.Builder(tp).color(l.color[0], l.color[1], l.color[2]);
                float I = Math.max(0f, l.intensity);
                if (tp == LightManager.Type.SUN || tp == LightManager.Type.DIRECTIONAL) {
                    b.intensity(100000f * I).direction(l.dir[0], l.dir[1], l.dir[2]);
                    if (tp == LightManager.Type.SUN) b.sunAngularRadius(l.sunRadius).sunHaloSize(10f).sunHaloFalloff(80f);
                } else {
                    b.position(l.pos[0], l.pos[1], l.pos[2]).intensityCandela(100000f * I).falloff(Math.max(0.1f, l.radius));
                    if (tp == LightManager.Type.SPOT) {
                        float o = (float) Math.toRadians(U.clamp(l.outer, 1f, 89f)), in = (float) Math.toRadians(U.clamp(Math.min(l.inner, l.outer), 0f, 89f));
                        b.direction(l.dir[0], l.dir[1], l.dir[2]).spotLightCone(in, o);
                    }
                }
                boolean sh = l.shadows && tp != LightManager.Type.POINT;
                b.castShadows(sh);
                if (sh) {
                    LightManager.ShadowOptions so = new LightManager.ShadowOptions();
                    so.mapSize = (tp == LightManager.Type.SPOT) ? 1024 : 2048;
                    so.stable = false;
                    if (tp != LightManager.Type.SPOT) { so.shadowCascades = 3; so.screenSpaceContactShadows = true; so.stepCount = 8; so.shadowFar = 0f; }
                    b.shadowOptions(so);
                }
                b.build(e, l.entity);
                if (l.on && !l.inScene) { sc.addEntity(l.entity); l.inScene = true; }
                if (!l.on && l.inScene) { sc.remove(l.entity); l.inScene = false; }
            } catch (Throwable t) { Log.e(TAG, "luz " + l.id, t); }
        }
    }

    // ---------------- opciones de vista ----------------
    private static void applyView(Engine e, View v, Camera3D cam3d, Camera fcam, boolean transparent) throws Exception {
        int ver = postVer * 2 + (transparent ? 1 : 0);
        Integer cur = viewKey.get(v);
        boolean full = (cur == null || cur.intValue() != ver);
        Post p = post;
        if (full) {
            viewKey.put(v, ver);
            // bloom
            if (p.bloom != null) {
                View.BloomOptions o = new View.BloomOptions();
                o.enabled = p.bloom && !transparent; o.strength = p.bloomStrength; o.levels = p.bloomLevels; o.threshold = p.bloomThreshold; o.highlight = p.bloomHighlight;
                o.lensFlare = p.lensFlare; o.starburst = p.starburst; o.resolution = 384;
                v.setBloomOptions(o);
            }
            // niebla
            if (p.fog != null) {
                View.FogOptions o = new View.FogOptions();
                o.enabled = p.fog && !transparent; o.density = p.fogDensity; o.distance = p.fogStart; o.height = p.fogHeight; o.heightFalloff = p.fogFalloff;
                o.maximumOpacity = p.fogMaxOpacity; o.cutOffDistance = Float.POSITIVE_INFINITY;
                float[] c = p.fogColor;
                if (c == null || p.fogFromSky) { c = (skyOn && sky != null) ? sky.horizon : new float[]{0.75f, 0.8f, 0.85f}; if (p.fogColor != null && !p.fogFromSky) c = p.fogColor; }
                o.color = new float[]{c[0], c[1], c[2]};
                if (p.fogScatter > 0f) { o.inScatteringStart = 0f; o.inScatteringSize = p.fogScatter; } else { o.inScatteringStart = 0f; o.inScatteringSize = -1f; }
                o.fogColorFromIbl = p.fogFromIbl;
                v.setFogOptions(o);
            }
            // profundidad de campo
            if (p.dof != null) {
                View.DepthOfFieldOptions o = new View.DepthOfFieldOptions();
                o.enabled = p.dof; o.cocScale = p.dofStrength; o.maxApertureDiameter = 0.1f;
                o.backgroundRingCount = p.dofRings; o.foregroundRingCount = p.dofRings; o.fastGatherRingCount = Math.max(2, p.dofRings / 2);
                v.setDepthOfFieldOptions(o);
            }
            // vineta
            if (p.vignette != null) {
                View.VignetteOptions o = new View.VignetteOptions();
                o.enabled = p.vignette; o.midPoint = p.vigMid; o.roundness = p.vigRound; o.feather = p.vigFeather; o.color = p.vigColor.clone();
                v.setVignetteOptions(o);
            }
            // reflejos en pantalla
            if (p.ssr != null) {
                View.ScreenSpaceReflectionsOptions o = new View.ScreenSpaceReflectionsOptions();
                o.enabled = p.ssr; o.thickness = p.ssrThickness; o.bias = p.ssrBias; o.maxDistance = p.ssrMax; o.stride = p.ssrStride;
                v.setScreenSpaceReflectionsOptions(o);
            }
            // anti-aliasing
            if (p.msaa != null) {
                View.MultiSampleAntiAliasingOptions o = new View.MultiSampleAntiAliasingOptions();
                o.enabled = p.msaa > 1; o.sampleCount = Math.max(2, p.msaa);
                v.setMultiSampleAntiAliasingOptions(o);
            }
            if (p.fxaa != null) v.setAntiAliasing(p.fxaa ? View.AntiAliasing.FXAA : View.AntiAliasing.NONE);
            if (p.taa != null) { View.TemporalAntiAliasingOptions o = new View.TemporalAntiAliasingOptions(); o.enabled = p.taa; v.setTemporalAntiAliasingOptions(o); }
            // sombras
            if (p.shadowType != null) {
                View.ShadowType stp = p.shadowType.equals("vsm") ? View.ShadowType.VSM : (p.shadowType.equals("dpcf") ? View.ShadowType.DPCF
                    : (p.shadowType.equals("pcss") ? View.ShadowType.PCSS : View.ShadowType.PCF));
                v.setShadowType(stp);
            }
            if (p.softShadow >= 0f) { View.SoftShadowOptions o = new View.SoftShadowOptions(); o.penumbraScale = p.softShadow; v.setSoftShadowOptions(o); }
            // etalonaje
            if (p.gradeSet) applyGrade(e);
        }
        // AO: el motor lo reescribe en cada fotograma -> reaplicar
        if (p.ao != null) {
            View.AmbientOcclusionOptions o = new View.AmbientOcclusionOptions();
            o.enabled = p.ao; o.radius = p.aoRadius; o.intensity = p.aoIntensity; o.power = p.aoPower; o.bias = p.aoBias;
            o.quality = p.aoQuality >= 3 ? View.QualityLevel.ULTRA : (p.aoQuality == 2 ? View.QualityLevel.HIGH : (p.aoQuality == 1 ? View.QualityLevel.MEDIUM : View.QualityLevel.LOW));
            o.upsampling = View.QualityLevel.HIGH; o.bilateralThreshold = 0.05f;
            if (p.aoGtao) o.aoType = View.AmbientOcclusionOptions.AmbientOcclusionType.GTAO;
            o.ssctEnabled = p.aoContact;
            if (p.aoContact) { o.ssctLightConeRad = 1.0f; o.ssctShadowDistance = 0.3f; o.ssctContactDistanceMax = 1.0f; o.ssctIntensity = 0.8f; float[] sd = sky != null ? sky.sunDir() : new float[]{0.4f, 0.8f, 0.4f}; o.ssctLightDirection = new float[]{-sd[0], -sd[1], -sd[2]}; }
            v.setAmbientOcclusionOptions(o);
        }
        // foco de la camara para DoF
        if (p.dof != null && p.dof) {
            float d = p.dofFocus > 0f ? p.dofFocus : (cam3d != null ? cam3d.getDistance() : 5f);
            fcam.setFocusDistance(Math.max(0.05f, d));
        }
    }

    private static void applyGrade(Engine e) throws Exception {
        Post p = post;
        ColorGrading.Builder b = new ColorGrading.Builder();
        String t = p.tone == null ? "pbr_neutral" : p.tone;
        if (t.equals("aces")) b.toneMapper(new com.google.android.filament.ACESToneMapper());
        else if (t.equals("aces_legacy")) b.toneMapper(new com.google.android.filament.ACESLegacyToneMapper());
        else if (t.equals("filmic")) b.toneMapper(new com.google.android.filament.FilmicToneMapper());
        else if (t.equals("lineal")) b.toneMapper(new com.google.android.filament.LinearToneMapper());
        else if (t.equals("agx")) b.toneMapper(new AgxToneMapper(AgxToneMapper.AgxLook.NONE));
        else if (t.equals("agx_golden")) b.toneMapper(new AgxToneMapper(AgxToneMapper.AgxLook.GOLDEN));
        else if (t.equals("agx_punchy")) b.toneMapper(new AgxToneMapper(AgxToneMapper.AgxLook.PUNCHY));
        else b.toneMapper(new com.google.android.filament.PBRNeutralToneMapper());
        b.contrast(p.contrast).saturation(p.saturation).vibrance(p.vibrance).whiteBalance(p.temperature, p.tint).exposure(p.gradeExposure);
        ColorGrading ng = b.build(e);
        View a = (View) fView.get(null), c = (View) fCapView.get(null);
        if (a != null) a.setColorGrading(ng);
        if (c != null) c.setColorGrading(ng);
        ColorGrading old = gGrade; gGrade = ng;
        if (old != null) { try { e.destroyColorGrading(old); } catch (Throwable t2) { } }
    }

    /** Restaura el etalonaje original de la app. */
    private static void restoreGrade(Engine e) throws Exception {
        ColorGrading orig = (ColorGrading) fGrading.get(null);
        View a = (View) fView.get(null), c = (View) fCapView.get(null);
        if (orig != null) { if (a != null) a.setColorGrading(orig); if (c != null) c.setColorGrading(orig); }
        if (gGrade != null) { try { e.destroyColorGrading(gGrade); } catch (Throwable t) { } gGrade = null; }
    }

    // =====================================================================
    //  API para las herramientas MCP (hilos de servidor)
    // =====================================================================
    /** Define el cielo. Genera los cubemaps aqui (CPU) y los sube en el siguiente fotograma. */
    public static JSONObject setSky(SkyGen.Params p, Float skyI, Float iblScale, Boolean sunLight, Float studioFactor) throws Exception {
        int size = p.size <= 128 ? 128 : (p.size >= 512 ? 512 : 256);
        p.size = size;
        long t0 = System.currentTimeMillis();
        PendingSky ps = new PendingSky();
        ps.size = size; ps.irrSize = 16;
        ps.cube = SkyGen.cube(p, size);
        ps.irr = SkyGen.irradiance(p, ps.irrSize);
        synchronized (LOCK) {
            sky = p; skyOn = true;
            if (skyI != null) skyIntensity = U.clamp(skyI, 1000f, 200000f);
            if (iblScale != null) iblUser = U.clamp(iblScale, 0f, 8f);
            if (sunLight != null) sunLightOn = sunLight;
            if (studioFactor != null) studio = U.clamp(studioFactor, 0f, 2f);
            ps.ver = ++skyVer;
            pendingSky = ps;
            updateSunLightLocked();
        }
        JSONObject o = describeSky();
        o.put("generado_ms", System.currentTimeMillis() - t0);
        return o;
    }
    public static void skyOff() {
        synchronized (LOCK) {
            skyOn = false; pendingSky = null;
            Light s = lights.get("sol"); if (s != null) { s.on = false; s.dirty = true; lightsDirty = true; }
            studio = 1f;
        }
    }
    private static void updateSunLightLocked() {
        Light s = lights.get("sol");
        if (!skyOn || !sunLightOn) { if (s != null && s.on) { s.on = false; s.dirty = true; lightsDirty = true; } return; }
        if (s == null) { s = new Light(); s.id = "sol"; s.tipo = "sol"; s.system = true; s.shadows = true; lights.put("sol", s); }
        float[] sd = sky.sunDir();
        s.dir = new float[]{-sd[0], -sd[1], -sd[2]};
        s.color = sky.sunColor.clone();
        s.intensity = sky.sunLight * U.smooth(-8f, 0f, sky.sunEl);
        s.on = s.intensity > 0.0005f; s.dirty = true; lightsDirty = true;
    }
    public static JSONObject describeSky() throws Exception {
        JSONObject o = new JSONObject();
        synchronized (LOCK) {
            o.put("activo", skyOn);
            if (sky != null) {
                o.put("preset", sky.preset); o.put("sol_azimut", sky.sunAz); o.put("sol_elevacion", sky.sunEl); o.put("nubes", sky.clouds);
                o.put("sol_intensidad", sky.sunLight); o.put("estrellas", sky.stars); o.put("calidad_px", sky.size);
                o.put("cenit", U.hex(toSrgb(sky.zenith))); o.put("horizonte", U.hex(toSrgb(sky.horizon))); o.put("suelo", U.hex(toSrgb(sky.ground)));
                o.put("color_sol", U.hex(toSrgb(sky.sunColor)));
            }
            o.put("intensidad_cielo", skyIntensity); o.put("ibl_escala", iblUser); o.put("luz_solar", sunLightOn); o.put("luces_estudio", studio);
        }
        return o;
    }
    private static float[] toSrgb(float[] l) { return new float[]{U.l2s(l[0]), U.l2s(l[1]), U.l2s(l[2])}; }

    public static void bumpPost() { postVer++; }
    public static void setStudio(float f) { synchronized (LOCK) { studio = U.clamp(f, 0f, 2f); } }

    /** Reinicia todos los efectos de post a los valores de la app. */
    public static void resetPost() {
        synchronized (LOCK) {
            Post n = new Post();
            post.bloom = null; post.fog = null; post.dof = null; post.vignette = null; post.ssr = null; post.ao = null; post.gradeSet = false; post.tone = null;
            post.msaa = null; post.fxaa = null; post.taa = null; post.shadowType = null; post.softShadow = -1f;
            post.contrast = n.contrast; post.saturation = n.saturation; post.vibrance = n.vibrance; post.temperature = 0f; post.tint = 0f; post.gradeExposure = 0f;
        }
        resetViews = true;
        postVer++;
    }
    private static volatile boolean resetViews = false;
    /** Aplica en el hilo de render los valores neutros tras resetPost (se llama desde tick via flag). */
    static void flushReset(Engine e, View v) throws Exception {
        if (!resetViews) return;
        View.BloomOptions b = new View.BloomOptions(); b.enabled = false; v.setBloomOptions(b);
        View.FogOptions f = new View.FogOptions(); f.enabled = false; v.setFogOptions(f);
        View.DepthOfFieldOptions d = new View.DepthOfFieldOptions(); d.enabled = false; v.setDepthOfFieldOptions(d);
        View.VignetteOptions g = new View.VignetteOptions(); g.enabled = false; v.setVignetteOptions(g);
        View.ScreenSpaceReflectionsOptions s = new View.ScreenSpaceReflectionsOptions(); s.enabled = false; v.setScreenSpaceReflectionsOptions(s);
        restoreGrade(e);
    }

    // ---------------- registro de luces ----------------
    public static JSONObject lightJson(Light l) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", l.id); o.put("tipo", l.tipo); o.put("activa", l.on); o.put("color", U.hex(toSrgb(l.color))); o.put("intensidad", l.intensity);
        if (l.tipo.equals("sol") || l.tipo.equals("direccional") || l.tipo.equals("foco")) o.put("direccion", U.jarr(l.dir));
        if (!l.tipo.equals("sol") && !l.tipo.equals("direccional")) { o.put("posicion", U.jarr(l.pos)); o.put("alcance", l.radius); }
        if (l.tipo.equals("foco")) { o.put("cono_interior", l.inner); o.put("cono_exterior", l.outer); }
        o.put("sombras", l.shadows); if (l.system) o.put("sistema", true);
        return o;
    }
    public static Light getLight(String id) { synchronized (LOCK) { return lights.get(id); } }
    public static Light newLight(String tipo) throws Exception {
        synchronized (LOCK) {
            int n = 0; for (Light l : lights.values()) if (!l.system) n++;
            if (n >= 32) throw new Exception("Máximo 32 luces dinámicas");
            Light l = new Light(); l.id = "luz_" + (lightSeq++); l.tipo = tipo;
            if (tipo.equals("sol") || tipo.equals("direccional")) { l.dir = U.norm3(-0.4f, -1f, -0.3f); l.shadows = true; }
            if (tipo.equals("foco")) { l.dir = new float[]{0, -1, 0}; l.shadows = true; }
            lights.put(l.id, l); return l;
        }
    }
    public static void touchLight(Light l) { synchronized (LOCK) { l.dirty = true; lightsDirty = true; } }
    public static boolean removeLight(String id) {
        synchronized (LOCK) {
            Light l = lights.get(id); if (l == null) return false;
            if (l.system) { l.on = false; l.dirty = true; lightsDirty = true; if (id.equals("sol")) sunLightOn = false; return true; }
            lights.remove(id); if (l.entity != 0) removeQueue.add(l.entity); lightsDirty = true; return true;
        }
    }
    public static List<Light> allLights() { synchronized (LOCK) { return new ArrayList<Light>(lights.values()); } }
    public static JSONObject describePost() throws Exception {
        JSONObject o = new JSONObject(); Post p = post;
        synchronized (LOCK) {
            if (p.bloom != null) o.put("bloom", new JSONObject().put("activo", p.bloom).put("intensidad", p.bloomStrength).put("niveles", p.bloomLevels));
            if (p.fog != null) o.put("niebla", new JSONObject().put("activa", p.fog).put("densidad", p.fogDensity).put("inicio", p.fogStart).put("altura", p.fogHeight).put("caida_altura", p.fogFalloff));
            if (p.dof != null) o.put("profundidad_campo", new JSONObject().put("activa", p.dof).put("intensidad", p.dofStrength).put("distancia_foco", p.dofFocus > 0 ? (Object) p.dofFocus : (Object) "auto"));
            if (p.vignette != null) o.put("vineta", new JSONObject().put("activa", p.vignette).put("punto_medio", p.vigMid).put("suavidad", p.vigFeather));
            if (p.ssr != null) o.put("reflejos_pantalla", new JSONObject().put("activo", p.ssr));
            if (p.ao != null) o.put("oclusion_ambiental", new JSONObject().put("activa", p.ao).put("radio", p.aoRadius).put("intensidad", p.aoIntensity).put("tipo", p.aoGtao ? "gtao" : "sao"));
            if (p.gradeSet) o.put("color", new JSONObject().put("tonemapper", p.tone == null ? "pbr_neutral" : p.tone).put("contraste", p.contrast).put("saturacion", p.saturation).put("vibrancia", p.vibrance).put("temperatura", p.temperature).put("tinte", p.tint));
            if (p.msaa != null) o.put("msaa", p.msaa);
            if (p.fxaa != null) o.put("fxaa", p.fxaa);
            if (p.taa != null) o.put("taa", p.taa);
            if (p.shadowType != null) o.put("sombras_tipo", p.shadowType);
        }
        return o;
    }
}
