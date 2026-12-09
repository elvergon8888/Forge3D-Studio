package com.forge3d.studio.plus;

import android.graphics.Bitmap;
import android.util.Log;
import com.forge3d.studio.engine.SceneObject;
import com.forge3d.studio.mcp.ToolError;
import com.google.android.filament.Engine;
import com.google.android.filament.MaterialInstance;
import com.google.android.filament.RenderableManager;
import com.google.android.filament.Texture;
import com.google.android.filament.TextureSampler;
import com.google.android.filament.filamat.MaterialBuilder;
import com.google.android.filament.filamat.MaterialPackage;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Material PBR triplanar con mapas (albedo/normal/ORM) y capa superior por pendiente/altura. */
public final class PbrMat {
    private PbrMat() {}
    private static final String TAG = "Forge3DPlus";
    private static final Object LOCK = new Object();

    static final class Spec {
        String keyA, keyB; float[] tintA = {1, 1, 1}, tintB = {1, 1, 1};
        float tiling = 0.5f, tilingB = 0.5f, sharp = 4f, normalStrength = 1f, roughScale = 1f, metalScale = 1f, breakup = 0.5f;
        float[] layer = {0.7f, 0.15f, -1e6f, 1f}; boolean layerOn = false; String desc = "";
    }
    static final class Gpu { MaterialInstance mi; int entity; Spec spec; }

    private static final HashMap<String, Spec> specs = new HashMap<String, Spec>();
    private static final HashMap<String, PbrGen.Set> cpuSets = new HashMap<String, PbrGen.Set>();
    private static final HashMap<String, Texture[]> gpuSets = new HashMap<String, Texture[]>();
    private static final List<String> removeQ = new ArrayList<String>();
    private static final HashMap<String, Gpu> gpuObj = new HashMap<String, Gpu>();
    private static com.google.android.filament.Material gMat;
    private static boolean matFailed = false; private static String matError = null;
    private static int frame = 0; private static String lastErr = null;
    private static Method mEntity, mMi;

    private static final String CODE =
        "#define TRI(S, P, W) (texture(S, (P).zy) * (W).x + texture(S, (P).xz) * (W).y + texture(S, (P).xy) * (W).z)\n"
        + "void material(inout MaterialInputs material) {\n"
        + "    mat3 frame = getWorldTangentFrame();\n"
        + "    vec3 N = normalize(frame[2]);\n"
        + "    highp vec3 wp = getWorldPosition();\n"
        + "    vec3 w = pow(abs(N), vec3(materialParams.sharp));\n"
        + "    w = w / (w.x + w.y + w.z + 0.00001);\n"
        + "    vec3 pA = wp * materialParams.tiling;\n"
        + "    vec3 pB = wp * materialParams.tilingB;\n"
        + "    float mb = 0.0;\n"
        + "    if (materialParams.layerOn > 0.5) {\n"
        + "        float hA = TRI(materialParams_albedoA, pA, w).a;\n"
        + "        float slope = smoothstep(materialParams.layer.x - materialParams.layer.y, materialParams.layer.x + materialParams.layer.y, N.y);\n"
        + "        float alt = smoothstep(materialParams.layer.z - materialParams.layer.w, materialParams.layer.z + materialParams.layer.w, wp.y);\n"
        + "        float m0 = slope * alt;\n"
        + "        mb = smoothstep(0.35, 0.65, m0 + (hA - 0.5) * materialParams.breakup);\n"
        + "        if (m0 < 0.002) { mb = 0.0; }\n"
        + "    }\n"
        + "    vec3 tx = texture(materialParams_normalA, pA.zy).xyz * 2.0 - 1.0;\n"
        + "    vec3 ty = texture(materialParams_normalA, pA.xz).xyz * 2.0 - 1.0;\n"
        + "    vec3 tz = texture(materialParams_normalA, pA.xy).xyz * 2.0 - 1.0;\n"
        + "    tx.xy *= materialParams.normalStrength; ty.xy *= materialParams.normalStrength; tz.xy *= materialParams.normalStrength;\n"
        + "    tx = vec3(tx.xy + N.zy, abs(tx.z) * N.x);\n"
        + "    ty = vec3(ty.xy + N.xz, abs(ty.z) * N.y);\n"
        + "    tz = vec3(tz.xy + N.xy, abs(tz.z) * N.z);\n"
        + "    vec3 wn = normalize(tx.zyx * w.x + ty.xzy * w.y + tz.xyz * w.z);\n"
        + "    if (mb > 0.001) {\n"
        + "        vec3 bx = texture(materialParams_normalB, pB.zy).xyz * 2.0 - 1.0;\n"
        + "        vec3 by = texture(materialParams_normalB, pB.xz).xyz * 2.0 - 1.0;\n"
        + "        vec3 bz = texture(materialParams_normalB, pB.xy).xyz * 2.0 - 1.0;\n"
        + "        bx = vec3(bx.xy + N.zy, abs(bx.z) * N.x);\n"
        + "        by = vec3(by.xy + N.xz, abs(by.z) * N.y);\n"
        + "        bz = vec3(bz.xy + N.xy, abs(bz.z) * N.z);\n"
        + "        vec3 wnB = normalize(bx.zyx * w.x + by.xzy * w.y + bz.xyz * w.z);\n"
        + "        wn = normalize(mix(wn, wnB, mb));\n"
        + "    }\n"
        + "    material.normal = normalize(vec3(dot(frame[0], wn), dot(frame[1], wn), dot(frame[2], wn)));\n"
        + "    prepareMaterial(material);\n"
        + "    vec4 aA = TRI(materialParams_albedoA, pA, w);\n"
        + "    vec3 orm = TRI(materialParams_ormA, pA, w).rgb;\n"
        + "    vec3 base = aA.rgb * materialParams.tintA;\n"
        + "    if (mb > 0.001) {\n"
        + "        vec4 aB = TRI(materialParams_albedoB, pB, w);\n"
        + "        vec3 oB = TRI(materialParams_ormB, pB, w).rgb;\n"
        + "        base = mix(base, aB.rgb * materialParams.tintB, mb);\n"
        + "        orm = mix(orm, oB, mb);\n"
        + "    }\n"
        + "    material.baseColor = vec4(base, 1.0);\n"
        + "    material.roughness = clamp(orm.g * materialParams.roughScale, 0.045, 1.0);\n"
        + "    material.metallic = clamp(orm.b * materialParams.metalScale, 0.0, 1.0);\n"
        + "    material.ambientOcclusion = orm.r;\n"
        + "}\n";

    static void initRefl() throws Exception {
        if (mEntity != null) return;
        Class<?> c = Class.forName("com.forge3d.studio.engine.FilamentHost$ObjRec");
        mEntity = c.getDeclaredMethod("getEntity"); mEntity.setAccessible(true);
        mMi = c.getDeclaredMethod("getMi"); mMi.setAccessible(true);
    }
    static int entityOf(Object rec) throws Exception { initRefl(); return ((Integer) mEntity.invoke(rec)).intValue(); }
    static MaterialInstance origMi(Object rec) throws Exception { initRefl(); return (MaterialInstance) mMi.invoke(rec); }

    private static void ensureMaterial(Engine e) {
        if (gMat != null || matFailed) return;
        try {
            MaterialBuilder.init();
            try {
                MaterialBuilder mb = new MaterialBuilder().name("f3d_pbr_tri").platform(MaterialBuilder.Platform.MOBILE).targetApi(MaterialBuilder.TargetApi.OPENGL)
                    .optimization(MaterialBuilder.Optimization.PERFORMANCE).shading(MaterialBuilder.Shading.LIT).blending(MaterialBuilder.BlendingMode.OPAQUE)
                    .doubleSided(true).culling(MaterialBuilder.CullingMode.NONE);
                mb.parameter("tintA", MaterialBuilder.UniformType.FLOAT3);
                mb.parameter("tintB", MaterialBuilder.UniformType.FLOAT3);
                mb.parameter("tiling", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("tilingB", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("sharp", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("normalStrength", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("roughScale", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("metalScale", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("breakup", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("layerOn", MaterialBuilder.UniformType.FLOAT);
                mb.parameter("layer", MaterialBuilder.UniformType.FLOAT4);
                String[] sm = {"albedoA", "normalA", "ormA", "albedoB", "normalB", "ormB"};
                for (String s : sm) mb.parameter(s, MaterialBuilder.SamplerType.SAMPLER_2D, MaterialBuilder.SamplerFormat.FLOAT, MaterialBuilder.ParameterPrecision.DEFAULT);
                mb.require(MaterialBuilder.VertexAttribute.TANGENTS);
                mb.material(CODE);
                MaterialPackage pkg = mb.build();
                if (!pkg.isValid()) throw new IllegalStateException("material PBR inválido (compilación de shader)");
                gMat = new com.google.android.filament.Material.Builder().payload(pkg.getBuffer(), pkg.getBuffer().remaining()).build(e);
            } finally { MaterialBuilder.shutdown(); }
        } catch (Throwable t) {
            matFailed = true; matError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.e(TAG, "material PBR", t);
        }
    }

    private static int levelsFor(int size) { int l = 1; while (size > 1) { size >>= 1; l++; } return l; }
    private static Texture mk(Engine e, int size, java.nio.ByteBuffer buf, boolean srgb) {
        Texture t = new Texture.Builder().width(size).height(size).levels(levelsFor(size)).sampler(Texture.Sampler.SAMPLER_2D)
            .format(srgb ? Texture.InternalFormat.SRGB8_A8 : Texture.InternalFormat.RGBA8).usage(Texture.Usage.DEFAULT | Texture.Usage.GEN_MIPMAPPABLE).build(e);
        t.setImage(e, 0, new Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE));
        t.generateMipmaps(e);
        return t;
    }
    private static Texture[] textures(Engine e, String key) {
        Texture[] t = gpuSets.get(key);
        if (t != null) return t;
        PbrGen.Set s; synchronized (LOCK) { s = cpuSets.get(key); }
        if (s == null) return null;
        t = new Texture[]{mk(e, s.size, s.albedo.duplicate(), true), mk(e, s.size, s.normal.duplicate(), false), mk(e, s.size, s.orm.duplicate(), false)};
        gpuSets.put(key, t);
        return t;
    }

    private static void applyParams(MaterialInstance mi, Spec s, Texture[] a, Texture[] b) {
        mi.setParameter("tintA", s.tintA[0], s.tintA[1], s.tintA[2]);
        mi.setParameter("tintB", s.tintB[0], s.tintB[1], s.tintB[2]);
        mi.setParameter("tiling", s.tiling); mi.setParameter("tilingB", s.tilingB); mi.setParameter("sharp", s.sharp);
        mi.setParameter("normalStrength", s.normalStrength); mi.setParameter("roughScale", s.roughScale); mi.setParameter("metalScale", s.metalScale);
        mi.setParameter("breakup", s.breakup); mi.setParameter("layerOn", s.layerOn ? 1f : 0f);
        mi.setParameter("layer", s.layer[0], s.layer[1], s.layer[2], s.layer[3]);
        TextureSampler ts = new TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.REPEAT);
        ts.setAnisotropy(4f);
        mi.setParameter("albedoA", a[0], ts); mi.setParameter("normalA", a[1], ts); mi.setParameter("ormA", a[2], ts);
        mi.setParameter("albedoB", b[0], ts); mi.setParameter("normalB", b[1], ts); mi.setParameter("ormB", b[2], ts);
    }

    // =====================================================================
    //  hilo de render
    // =====================================================================
    public static void tick(Engine e) {
        try { MatLib.tick(e); } catch (Throwable t) { Log.e(TAG, "MatLib.tick", t); }
        boolean any; synchronized (LOCK) { any = !specs.isEmpty() || !gpuObj.isEmpty() || !removeQ.isEmpty(); }
        if (!any) return;
        try { tickImpl(e); } catch (Throwable t) {
            String m = t.getClass().getSimpleName() + ": " + t.getMessage();
            if (!m.equals(lastErr)) { lastErr = m; Log.e(TAG, "PbrMat.tick", t); }
        }
    }
    private static void tickImpl(Engine e) throws Exception {
        frame++;
        Map<String, Object> recs = EnvFx.recsMap();
        if (recs == null) return;
        initRefl();
        RenderableManager rm = e.getRenderableManager();
        List<String> rem; synchronized (LOCK) { rem = new ArrayList<String>(removeQ); removeQ.clear(); }
        for (String id : rem) {
            Gpu g = gpuObj.remove(id);
            if (g == null) continue;
            Object rec = recs.get(id);
            if (rec != null) {
                int ent = ((Integer) mEntity.invoke(rec)).intValue(); int ri = ent == 0 ? 0 : rm.getInstance(ent);
                MaterialInstance orig = (MaterialInstance) mMi.invoke(rec);
                if (ri != 0 && orig != null) rm.setMaterialInstanceAt(ri, 0, orig);
            }
            try { e.destroyMaterialInstance(g.mi); } catch (Throwable t) { }
        }
        HashMap<String, Spec> snap; synchronized (LOCK) { snap = new HashMap<String, Spec>(specs); }
        if (snap.isEmpty()) return;
        ensureMaterial(e);
        if (gMat == null) return;
        for (Map.Entry<String, Spec> en : snap.entrySet()) {
            String id = en.getKey(); Spec sp = en.getValue();
            Object rec = recs.get(id); if (rec == null) continue;
            int ent = ((Integer) mEntity.invoke(rec)).intValue(); if (ent == 0) continue;
            Texture[] ta = textures(e, sp.keyA); Texture[] tb = textures(e, sp.keyB != null ? sp.keyB : "flat"); if (ta == null || tb == null) continue;
            Gpu g = gpuObj.get(id);
            if (g == null) { g = new Gpu(); g.mi = gMat.createInstance(); gpuObj.put(id, g); }
            if (g.spec != sp) { applyParams(g.mi, sp, ta, tb); g.spec = sp; }
            int ri = rm.getInstance(ent);
            if (ri != 0 && (g.entity != ent || frame % 30 == 0)) {
                MaterialInstance cur = rm.getMaterialInstanceAt(ri, 0);
                if (cur == null || cur.getNativeObject() != g.mi.getNativeObject()) rm.setMaterialInstanceAt(ri, 0, g.mi);
                g.entity = ent;
            }
        }
        if (frame % 180 == 0) cleanup(e);
    }
    /** Elimina overrides de objetos borrados y texturas sin uso. */
    private static void cleanup(Engine e) {
        List<String> dead = new ArrayList<String>();
        try {
            Object lock = com.forge3d.studio.mcp.AppModel.INSTANCE.getLock();
            synchronized (lock) {
                com.forge3d.studio.engine.Scene sc = com.forge3d.studio.mcp.AppModel.INSTANCE.getScene();
                synchronized (LOCK) { for (String id : specs.keySet()) if (sc.byId(id) == null) dead.add(id); }
            }
        } catch (Throwable t) { return; }
        synchronized (LOCK) { for (String id : dead) { specs.remove(id); removeQ.add(id); } }
        java.util.HashSet<String> used = new java.util.HashSet<String>(); used.add("flat");
        synchronized (LOCK) { for (Spec s : specs.values()) { used.add(s.keyA); if (s.keyB != null) used.add(s.keyB); } }
        List<String> drop = new ArrayList<String>();
        for (String k : gpuSets.keySet()) if (!used.contains(k)) drop.add(k);
        for (Gpu g : gpuObj.values()) { if (g.spec != null) { used.add(g.spec.keyA); } }
        for (String k : drop) {
            if (used.contains(k)) continue;
            Texture[] t = gpuSets.remove(k); if (t != null) for (Texture x : t) { try { e.destroyTexture(x); } catch (Throwable q) { } }
            synchronized (LOCK) { cpuSets.remove(k); }
        }
    }

    // =====================================================================
    //  API de herramientas
    // =====================================================================
    private static Bitmap bitmapOf(JSONObject a, String key) throws Exception {
        Object v = a.opt(key);
        if (v == null || v == JSONObject.NULL) return null;
        String path = null, b64 = null;
        if (v instanceof JSONObject) { path = U.str((JSONObject) v, "ruta", "path"); b64 = U.str((JSONObject) v, "base64", "data"); }
        else { String s = String.valueOf(v); if (s.startsWith("data:") || s.length() > 400) b64 = s; else path = s; }
        return PbrGen.decode(path, b64);
    }
    private static String sig(JSONObject a) {
        StringBuilder sb = new StringBuilder();
        for (String k : new String[]{"albedo", "normal", "rugosidad", "metalico", "ao", "altura", "desplazamiento"}) {
            Object v = a.opt(k); if (v == null) continue;
            String s = String.valueOf(v); sb.append(k).append(':').append(s.length()).append(':').append(s.hashCode()).append(';');
        }
        return sb.toString();
    }
    /** Obtiene (o genera) el set de una definicion {preset | mapas}. */
    private static String setFor(JSONObject def, int size, int seed) throws Exception {
        String preset = U.str(def, "preset");
        PbrGen.Set s;
        if (preset != null) {
            boolean ok = false; for (String p : PbrGen.PRESETS) if (p.equals(preset.toLowerCase())) ok = true;
            if (!ok) throw new ToolError("Preset de textura desconocido: " + preset, "Disponibles: " + ToolsPlus.join(PbrGen.PRESETS));
            String key = "p:" + preset.toLowerCase() + ":" + size + ":" + seed;
            synchronized (LOCK) { if (cpuSets.containsKey(key) || gpuSets.containsKey(key)) return key; }
            s = PbrGen.generate(preset.toLowerCase(), size, seed);
        } else {
            String sg = sig(def);
            if (sg.length() == 0) throw new ToolError("Falta 'preset' o al menos un mapa (albedo/normal/rugosidad/metalico/ao)", null);
            String key = "f:" + sg.hashCode() + ":" + U.bool(def, false, "normal_dx");
            synchronized (LOCK) { if (cpuSets.containsKey(key) || gpuSets.containsKey(key)) return key; }
            s = PbrGen.fromMaps(key, bitmapOf(def, "albedo"), bitmapOf(def, "normal"), bitmapOf(def, "rugosidad"), bitmapOf(def, "metalico"), bitmapOf(def, "ao"), bitmapOf(def, def.has("altura") ? "altura" : "desplazamiento"),
                U.bool(def, false, "normal_dx"), U.num(def, 0.8f, "rugosidad_valor"), U.num(def, 0f, "metalico_valor"));
        }
        synchronized (LOCK) { cpuSets.put(s.key, s); if (!cpuSets.containsKey("flat")) cpuSets.put("flat", PbrGen.flat("flat", new float[]{1, 1, 1}, 0.8f, 0f)); }
        return s.key;
    }

    static List<String> targets(JSONObject a) throws Exception {
        List<String> ids = new ArrayList<String>();
        String one = U.str(a, "id", "objeto"); if (one != null) ids.add(one);
        JSONArray arr = U.arr(a, "ids", "objetos");
        if (arr != null) for (int i = 0; i < arr.length(); i++) ids.add(String.valueOf(arr.opt(i)));
        List<String> ok = new ArrayList<String>();
        Object lock = com.forge3d.studio.mcp.AppModel.INSTANCE.getLock();
        synchronized (lock) {
            com.forge3d.studio.engine.Scene sc = com.forge3d.studio.mcp.AppModel.INSTANCE.getScene();
            if (U.bool(a, false, "todos")) {
                String filt = U.str(a, "nombre_contiene");
                for (SceneObject o : sc.getObjects()) if (filt == null || o.getName().toLowerCase().contains(filt.toLowerCase())) ok.add(o.getId());
            } else {
                for (String id : ids) {
                    SceneObject o = sc.byId(id);
                    if (o == null) { for (SceneObject q : sc.getObjects()) if (q.getName().equalsIgnoreCase(id)) { o = q; break; } }
                    if (o == null) throw new ToolError("Objeto no encontrado: " + id, "Usa listar_objetos");
                    ok.add(o.getId());
                }
            }
        }
        if (ok.isEmpty()) throw new ToolError("Indica id, ids o todos=true", null);
        return ok;
    }

    public static JSONObject apply(JSONObject a) throws Exception {
        List<String> ids = targets(a);
        int size = U.integer(a, 512, "resolucion"); size = size <= 256 ? 256 : (size >= 1024 ? 1024 : 512);
        int seed = U.integer(a, 3, "semilla");
        Spec sp = new Spec();
        sp.keyA = setFor(a, size, seed);
        float[] c = U.color(a, "color"); if (c != null) sp.tintA = U.toLinear(c);
        Float f;
        float esc = U.num(a, 2.0f, "escala_m"); sp.tiling = 1f / Math.max(0.01f, esc);
        if ((f = U.num(a, "nitidez_mezcla")) != null) sp.sharp = U.clamp(f, 1f, 16f);
        if ((f = U.num(a, "normal_fuerza")) != null) sp.normalStrength = U.clamp(f, 0f, 4f);
        if ((f = U.num(a, "rugosidad_factor")) != null) sp.roughScale = U.clamp(f, 0f, 3f);
        if ((f = U.num(a, "metalico_factor")) != null) sp.metalScale = U.clamp(f, 0f, 3f);
        sp.desc = a.has("preset") ? U.str(a, "preset") : "mapas";
        JSONObject cap = U.obj(a, "capa");
        if (cap != null) {
            sp.keyB = setFor(cap, size, seed + 11);
            sp.layerOn = true;
            float[] cb = U.color(cap, "color"); if (cb != null) sp.tintB = U.toLinear(cb);
            sp.tilingB = 1f / Math.max(0.01f, U.num(cap, esc, "escala_m"));
            float pend = U.num(cap, 0.6f, "pendiente_min");   // normal.y minima: 1=solo planos horizontales, 0=todo
            float suav = U.num(cap, 0.12f, "suavidad");
            Float hmin = U.num(cap, "altura_min"); float hs = U.num(cap, 2f, "altura_suavidad");
            sp.layer = new float[]{U.clamp(pend, 0f, 1f), Math.max(0.01f, suav), hmin == null ? -1e6f : hmin, Math.max(0.01f, hs)};
            sp.breakup = U.clamp(U.num(cap, 0.5f, "irregularidad"), 0f, 1f);
            sp.desc += " + capa " + (cap.has("preset") ? U.str(cap, "preset") : "mapas");
            if (hmin != null && hmin > -1e5f) sp.layer[2] = hmin;
        }
        synchronized (LOCK) { for (String id : ids) specs.put(id, sp); }
        JSONObject o = new JSONObject();
        o.put("aplicado_a", new JSONArray(ids)); o.put("material", sp.desc); o.put("escala_m", esc); o.put("capa", sp.layerOn);
        o.put("nota", "Mapeo triplanar en coordenadas del mundo: la textura no necesita UV (y no se desliza al mover el objeto salvo que se mueva respecto al mundo).");
        return o;
    }
    public static JSONObject remove(JSONObject a) throws Exception {
        List<String> ids = new ArrayList<String>();
        if (U.bool(a, false, "todos")) { synchronized (LOCK) { ids.addAll(specs.keySet()); } }
        else ids = targets(a);
        int n = 0;
        synchronized (LOCK) { for (String id : ids) if (specs.remove(id) != null) { removeQ.add(id); n++; } }
        return new JSONObject().put("quitado_de", n);
    }
    public static JSONObject list() throws Exception {
        JSONObject o = new JSONObject(); JSONArray arr = new JSONArray();
        synchronized (LOCK) { for (Map.Entry<String, Spec> en : specs.entrySet()) arr.put(new JSONObject().put("id", en.getKey()).put("material", en.getValue().desc)); }
        o.put("objetos", arr); o.put("presets", new JSONArray(java.util.Arrays.asList(PbrGen.PRESETS)));
        if (matFailed) o.put("error_shader", matError);
        return o;
    }
}
