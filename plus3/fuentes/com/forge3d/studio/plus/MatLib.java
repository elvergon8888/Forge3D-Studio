package com.forge3d.studio.plus;

import android.util.Log;
import com.forge3d.studio.engine.SceneObject;
import com.forge3d.studio.mcp.AppModel;
import com.forge3d.studio.mcp.ToolError;
import com.google.android.filament.Engine;
import com.google.android.filament.MaterialInstance;
import com.google.android.filament.RenderableManager;
import com.google.android.filament.Texture;
import com.google.android.filament.TextureSampler;
import com.google.android.filament.filamat.MaterialBuilder;
import com.google.android.filament.filamat.MaterialPackage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Materiales especiales por objeto: decals proyectados, agua con reflejos y rayos de luz volumetricos. */
public final class MatLib {
    private MatLib() {}
    private static final String TAG = "Forge3DPlus";
    private static final Object LOCK = new Object();

    static final class Ov {
        String kind; Map<String, float[]> p = new LinkedHashMap<String, float[]>(); String texKey; float[] local; boolean follow; int ver = 0;
    }
    static final class G { MaterialInstance mi; int entity; int ver = -1; float[] lastPos; }
    private static final HashMap<String, Ov> ovs = new HashMap<String, Ov>();
    private static final HashMap<String, G> gpu = new HashMap<String, G>();
    private static final List<String> removeQ = new ArrayList<String>();
    private static final HashMap<String, com.google.android.filament.Material> mats = new HashMap<String, com.google.android.filament.Material>();
    private static final HashMap<String, String> matErr = new HashMap<String, String>();
    private static final HashMap<String, DecalGen.Img> cpuTex = new HashMap<String, DecalGen.Img>();
    private static final HashMap<String, Texture> gpuTex = new HashMap<String, Texture>();
    private static int frame = 0; private static String lastErr = null;

    // ---------------- shaders ----------------
    private static final String WATER =
        "void material(inout MaterialInputs material) {\n"
        + "    mat3 frame = getWorldTangentFrame();\n    highp vec3 wp = getWorldPosition();\n    float t = getUserTime().x * materialParams.speed;\n    vec2 p = wp.xz * materialParams.tiling;\n    vec2 d = vec2(0.0);\n"
        + "    const vec2 dirs[4] = vec2[4](vec2(0.9, 0.4), vec2(-0.3, 0.95), vec2(0.7, -0.7), vec2(-0.95, -0.2));\n    const float fr[4] = float[4](1.0, 1.9, 3.1, 5.3);\n    const float am[4] = float[4](0.5, 0.3, 0.18, 0.1);\n    const float sp[4] = float[4](1.0, 1.3, 1.7, 2.2);\n"
        + "    for (int i = 0; i < 4; i++) {\n        float ph = dot(dirs[i], p) * fr[i] + t * sp[i];\n        d += dirs[i] * cos(ph) * fr[i] * am[i];\n    }\n"
        + "    vec3 nW = normalize(vec3(-d.x * materialParams.ripple, 1.0, -d.y * materialParams.ripple));\n"
        + "    material.normal = normalize(vec3(dot(frame[0], nW), dot(frame[1], nW), dot(frame[2], nW)));\n    prepareMaterial(material);\n"
        + "    float k = clamp(0.5 + 0.5 * (d.x + d.y), 0.0, 1.0);\n    vec3 c = mix(materialParams.deep, materialParams.shallow, k * 0.35);\n"
        + "    float f = smoothstep(0.9, 1.4, abs(d.x) + abs(d.y)) * materialParams.foam;\n    material.baseColor = vec4(mix(c, vec3(0.9), f), materialParams.alpha);\n"
        + "    material.roughness = mix(materialParams.rough, 0.6, f);\n    material.metallic = 0.0;\n}\n";
    private static final String DECAL =
        "void material(inout MaterialInputs material) {\n    prepareMaterial(material);\n    highp vec3 wp = getWorldPosition();\n    vec3 r = wp - materialParams.origin;\n"
        + "    vec2 uv = vec2(dot(r, materialParams.axisU), dot(r, materialParams.axisV)) / materialParams.size + 0.5;\n    vec4 c = texture(materialParams_decal, clamp(uv, 0.0, 1.0));\n"
        + "    float inside = step(0.0, uv.x) * step(uv.x, 1.0) * step(0.0, uv.y) * step(uv.y, 1.0);\n"
        + "    material.baseColor = vec4(c.rgb * materialParams.tint, c.a * materialParams.opacity * inside);\n    material.roughness = materialParams.rough;\n    material.metallic = 0.0;\n}\n";
    private static final String SHAFT =
        "void material(inout MaterialInputs material) {\n    mat3 frame = getWorldTangentFrame();\n    prepareMaterial(material);\n    highp vec3 wp = getWorldPosition();\n    vec3 N = normalize(frame[2]);\n"
        + "    vec3 V = normalize(getWorldCameraPosition() - wp);\n    float t = clamp(dot(wp - materialParams.origin, materialParams.dir) / materialParams.len, 0.0, 1.0);\n"
        + "    float a = pow(abs(dot(N, V)), materialParams.edge) * pow(1.0 - t, materialParams.falloff) * smoothstep(0.0, 0.06, t);\n"
        + "    material.baseColor = vec4(0.0, 0.0, 0.0, 1.0);\n    material.emissive = vec4(materialParams.color * a * materialParams.intensity, 0.0);\n}\n";

    private static com.google.android.filament.Material material(Engine e, String kind) {
        com.google.android.filament.Material m = mats.get(kind); if (m != null || matErr.containsKey(kind)) return m;
        try {
            MaterialBuilder.init();
            try {
                MaterialBuilder b = new MaterialBuilder().name("f3d_" + kind).platform(MaterialBuilder.Platform.MOBILE).targetApi(MaterialBuilder.TargetApi.OPENGL)
                    .optimization(MaterialBuilder.Optimization.PERFORMANCE).shading(MaterialBuilder.Shading.LIT).doubleSided(true).culling(MaterialBuilder.CullingMode.NONE);
                b.require(MaterialBuilder.VertexAttribute.TANGENTS);
                if (kind.equals("agua") || kind.equals("agua_clara")) {
                    b.blending(kind.equals("agua") ? MaterialBuilder.BlendingMode.OPAQUE : MaterialBuilder.BlendingMode.TRANSPARENT);
                    if (kind.equals("agua")) b.reflectionMode(MaterialBuilder.ReflectionMode.SCREEN_SPACE);
                    for (String n : new String[]{"deep", "shallow"}) b.parameter(n, MaterialBuilder.UniformType.FLOAT3);
                    for (String n : new String[]{"ripple", "speed", "tiling", "rough", "foam", "alpha"}) b.parameter(n, MaterialBuilder.UniformType.FLOAT);
                    b.material(WATER);
                } else if (kind.equals("decal")) {
                    b.blending(MaterialBuilder.BlendingMode.FADE).depthWrite(false);
                    b.parameter("decal", MaterialBuilder.SamplerType.SAMPLER_2D, MaterialBuilder.SamplerFormat.FLOAT, MaterialBuilder.ParameterPrecision.DEFAULT);
                    for (String n : new String[]{"origin", "axisU", "axisV", "tint"}) b.parameter(n, MaterialBuilder.UniformType.FLOAT3);
                    b.parameter("size", MaterialBuilder.UniformType.FLOAT2); b.parameter("opacity", MaterialBuilder.UniformType.FLOAT); b.parameter("rough", MaterialBuilder.UniformType.FLOAT);
                    b.material(DECAL);
                } else {
                    b.blending(MaterialBuilder.BlendingMode.ADD).depthWrite(false);
                    for (String n : new String[]{"origin", "dir", "color"}) b.parameter(n, MaterialBuilder.UniformType.FLOAT3);
                    for (String n : new String[]{"len", "intensity", "edge", "falloff"}) b.parameter(n, MaterialBuilder.UniformType.FLOAT);
                    b.material(SHAFT);
                }
                MaterialPackage pkg = b.build(); if (!pkg.isValid()) throw new IllegalStateException("shader " + kind + " inválido");
                m = new com.google.android.filament.Material.Builder().payload(pkg.getBuffer(), pkg.getBuffer().remaining()).build(e); mats.put(kind, m);
            } finally { MaterialBuilder.shutdown(); }
        } catch (Throwable t) { matErr.put(kind, t.getClass().getSimpleName() + ": " + t.getMessage()); Log.e(TAG, "material " + kind, t); }
        return m;
    }

    private static Texture decalTex(Engine e, String key) {
        Texture t = gpuTex.get(key); if (t != null) return t;
        DecalGen.Img img; synchronized (LOCK) { img = cpuTex.get(key); } if (img == null) return null;
        int lv = 1; int s = img.size; while (s > 1) { s >>= 1; lv++; }
        t = new Texture.Builder().width(img.size).height(img.size).levels(lv).sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.SRGB8_A8).usage(Texture.Usage.DEFAULT | Texture.Usage.GEN_MIPMAPPABLE).build(e);
        t.setImage(e, 0, new Texture.PixelBufferDescriptor(img.rgba.duplicate(), Texture.Format.RGBA, Texture.Type.UBYTE)); t.generateMipmaps(e); gpuTex.put(key, t); return t;
    }
    private static void setP(MaterialInstance mi, String n, float[] v) {
        if (v.length == 1) mi.setParameter(n, v[0]); else if (v.length == 2) mi.setParameter(n, v[0], v[1]); else if (v.length == 3) mi.setParameter(n, v[0], v[1], v[2]); else mi.setParameter(n, v[0], v[1], v[2], v[3]);
    }

    // =====================================================================
    //  hilo de render
    // =====================================================================
    public static void tick(Engine e) {
        boolean any; synchronized (LOCK) { any = !ovs.isEmpty() || !gpu.isEmpty() || !removeQ.isEmpty(); } if (!any) return;
        try { tickImpl(e); } catch (Throwable t) { String m = t.getClass().getSimpleName() + ": " + t.getMessage(); if (!m.equals(lastErr)) { lastErr = m; Log.e(TAG, "MatLib.tick", t); } }
    }
    private static void tickImpl(Engine e) throws Exception {
        frame++; Map<String, Object> recs = EnvFx.recsMap(); if (recs == null) return; RenderableManager rm = e.getRenderableManager();
        List<String> rem; synchronized (LOCK) { rem = new ArrayList<String>(removeQ); removeQ.clear(); }
        for (String id : rem) {
            G g = gpu.remove(id); if (g == null) continue; Object rec = recs.get(id);
            if (rec != null) { int ent = PbrMat.entityOf(rec); int ri = ent == 0 ? 0 : rm.getInstance(ent); MaterialInstance o = PbrMat.origMi(rec); if (ri != 0 && o != null) rm.setMaterialInstanceAt(ri, 0, o); }
            try { e.destroyMaterialInstance(g.mi); } catch (Throwable t) { }
        }
        HashMap<String, Ov> snap; synchronized (LOCK) { snap = new HashMap<String, Ov>(ovs); }
        Object lock = AppModel.INSTANCE.getLock();
        for (Map.Entry<String, Ov> en : snap.entrySet()) {
            String id = en.getKey(); Ov ov = en.getValue(); Object rec = recs.get(id); if (rec == null) continue; int ent = PbrMat.entityOf(rec); if (ent == 0) continue;
            com.google.android.filament.Material mat = material(e, ov.kind); if (mat == null) continue;
            Texture tx = null; if (ov.kind.equals("decal")) { tx = decalTex(e, ov.texKey); if (tx == null) continue; }
            G g = gpu.get(id); if (g == null) { g = new G(); g.mi = mat.createInstance(); gpu.put(id, g); }
            float[] pos = null;
            if (ov.follow) { synchronized (lock) { SceneObject o = AppModel.INSTANCE.getScene().byId(id); if (o != null) pos = o.getPosition().clone(); } }
            boolean moved = pos != null && (g.lastPos == null || pos[0] != g.lastPos[0] || pos[1] != g.lastPos[1] || pos[2] != g.lastPos[2]);
            if (g.ver != ov.ver || moved) {
                for (Map.Entry<String, float[]> p : ov.p.entrySet()) setP(g.mi, p.getKey(), p.getValue());
                if (ov.follow && pos != null && ov.local != null) { float[] w = {pos[0] + ov.local[0], pos[1] + ov.local[1], pos[2] + ov.local[2]}; setP(g.mi, "origin", w); g.lastPos = pos; }
                if (tx != null) { TextureSampler ts = new TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.CLAMP_TO_EDGE); g.mi.setParameter("decal", tx, ts); }
                g.ver = ov.ver;
            }
            int ri = rm.getInstance(ent);
            if (ri != 0 && (g.entity != ent || frame % 30 == 0)) { MaterialInstance cur = rm.getMaterialInstanceAt(ri, 0); if (cur == null || cur.getNativeObject() != g.mi.getNativeObject()) rm.setMaterialInstanceAt(ri, 0, g.mi); g.entity = ent; }
        }
        if (frame % 180 == 0) { // limpiar objetos borrados
            List<String> dead = new ArrayList<String>(); synchronized (lock) { com.forge3d.studio.engine.Scene sc = AppModel.INSTANCE.getScene(); synchronized (LOCK) { for (String id : ovs.keySet()) if (sc.byId(id) == null) dead.add(id); } }
            synchronized (LOCK) { for (String id : dead) { ovs.remove(id); removeQ.add(id); } }
        }
    }

    // =====================================================================
    //  utilidades de herramientas
    // =====================================================================
    private static SceneObject obj(String id) throws Exception {
        if (id == null) throw new ToolError("Falta el id del objeto", null);
        SceneObject o = AppModel.INSTANCE.getScene().byId(id);
        if (o == null) { for (SceneObject q : AppModel.INSTANCE.getScene().getObjects()) if (q.getName().equalsIgnoreCase(id)) { o = q; break; } }
        if (o == null) throw new ToolError("Objeto no encontrado: " + id, "Usa listar_objetos");
        return o;
    }
    private static String addMesh(MB mb, JSONObject a, String name, float[] pos) throws Exception {
        JSONObject args = new JSONObject().put("nombre", name).put("color", "#808080").put("rugosidad", 0.9).put("metalico", 0.0).put("posicion", new JSONArray(new double[]{pos[0], pos[1], pos[2]}));
        JSONObject r = com.forge3d.studio.mcp.Tk.INSTANCE.addNew(mb.m, "pieza", "generado", null, new com.forge3d.studio.mcp.Args(args), "efecto", null);
        return r.optString("id", null);
    }
    private static void put(String id, Ov ov) { synchronized (LOCK) { Ov old = ovs.get(id); ov.ver = old == null ? 1 : old.ver + 1; ovs.put(id, ov); } }

    // ---------------- DECAL ----------------
    private static final float[][] FACE = {
        {1, 0, 0, 0, 0, -1, 0, 1, 0}, {-1, 0, 0, 0, 0, 1, 0, 1, 0}, {0, 0, 1, 1, 0, 0, 0, 1, 0}, {0, 0, -1, -1, 0, 0, 0, 1, 0}, {0, 1, 0, 1, 0, 0, 0, 0, -1}, {0, -1, 0, 1, 0, 0, 0, 0, 1}};
    private static final String[] FACE_N = {"+x", "-x", "+z", "-z", "+y", "-y"};
    public static JSONObject decal(JSONObject a) throws Exception {
        String tipo = U.strOr(a, "grietas", "tipo"); float[] sz = U.vec(a, 2, "tamano"); if (sz == null) sz = new float[]{2f, 2f};
        float sep = U.num(a, 0.025f, "separacion"), rot = U.num(a, 0f, "rotacion"); int seed = U.integer(a, 1, "semilla"); float op = U.clamp(U.num(a, 1f, "opacidad"), 0f, 1f);
        float[] c = new float[3], n, u, v; float[] pos = U.vec(a, 3, "posicion"); String oid = U.str(a, "objeto", "id"); float[] off = U.vec(a, 2, "desplazamiento"); if (off == null) off = new float[]{0, 0};
        if (oid != null) {
            float[] bb = new float[6]; synchronized (AppModel.INSTANCE.getLock()) { SceneObject o = obj(oid); o.worldBounds(bb); }
            String cara = U.strOr(a, "+z", "cara"); int fi = -1; for (int i = 0; i < FACE_N.length; i++) if (FACE_N[i].equals(cara)) fi = i; if (fi < 0) throw new ToolError("cara inválida: " + cara, "Usa +x, -x, +y, -y, +z, -z");
            float[] f = FACE[fi]; n = new float[]{f[0], f[1], f[2]}; u = new float[]{f[3], f[4], f[5]}; v = new float[]{f[6], f[7], f[8]};
            float cx = (bb[0] + bb[3]) / 2f, cy = (bb[1] + bb[4]) / 2f, cz = (bb[2] + bb[5]) / 2f; c = new float[]{cx, cy, cz};
            for (int k = 0; k < 3; k++) { float half = (k == 0 ? bb[3] - bb[0] : (k == 1 ? bb[4] - bb[1] : bb[5] - bb[2])) / 2f; c[k] += n[k] * half; }
            if (a.has("posicion") && pos != null) { c = pos.clone(); }
            for (int k = 0; k < 3; k++) c[k] += u[k] * off[0] + v[k] * off[1];
        } else {
            if (pos == null) throw new ToolError("Indica 'objeto' + 'cara', o 'posicion' + 'normal'", null);
            float[] nn = U.vec(a, 3, "normal"); n = MB.nrm(nn != null ? nn : new float[]{0, 0, 1}); float[] ref = Math.abs(n[1]) > 0.9f ? new float[]{1, 0, 0} : new float[]{0, 1, 0};
            u = MB.nrm(MB.cross(ref, n)); v = MB.nrm(MB.cross(n, u)); c = pos.clone(); for (int k = 0; k < 3; k++) c[k] += u[k] * off[0] + v[k] * off[1];
        }
        double ra = Math.toRadians(rot); float cr = (float) Math.cos(ra), sr = (float) Math.sin(ra);
        float[] U2 = {u[0] * cr + v[0] * sr, u[1] * cr + v[1] * sr, u[2] * cr + v[2] * sr}, V2 = {-u[0] * sr + v[0] * cr, -u[1] * sr + v[1] * cr, -u[2] * sr + v[2] * cr};
        // textura
        String key; DecalGen.Img img;
        if (U.has(a, "textura_archivo", "textura_base64")) {
            android.graphics.Bitmap bm = PbrGen.decode(U.str(a, "textura_archivo"), U.str(a, "textura_base64")); img = DecalGen.fromBitmap(bm); key = "dc:f:" + System.identityHashCode(img) + ":" + System.nanoTime();
        } else {
            boolean ok = false; for (String t : DecalGen.TIPOS) if (t.equals(tipo)) ok = true; if (!ok) throw new ToolError("Tipo de decal desconocido: " + tipo, "Tipos: " + ToolsPlus.join(DecalGen.TIPOS));
            key = "dc:" + tipo + ":" + seed; synchronized (LOCK) { img = cpuTex.get(key); } if (img == null) img = DecalGen.generate(tipo, 512, seed);
        }
        synchronized (LOCK) { if (!cpuTex.containsKey(key)) { img.key = key; cpuTex.put(key, img); } }
        // malla: quad plano en el plano (U2,V2) alrededor del origen del objeto, desplazado a lo largo de la normal
        float w = sz[0], h = sz[1]; MB mb = new MB(0f); float[] nn2 = MB.nrm(MB.cross(U2, V2));
        float[] q0 = pt(U2, V2, nn2, -w / 2, -h / 2, sep), q1 = pt(U2, V2, nn2, w / 2, -h / 2, sep), q2 = pt(U2, V2, nn2, w / 2, h / 2, sep), q3 = pt(U2, V2, nn2, -w / 2, h / 2, sep);
        mb.quadDir(q0, q1, q2, q3, n); String id = addMesh(mb, a, U.strOr(a, "decal_" + tipo, "nombre"), c);
        if (id == null) throw new ToolError("No se pudo crear el decal", null);
        Ov ov = new Ov(); ov.kind = "decal"; ov.texKey = key; ov.follow = true; ov.local = new float[]{0, 0, 0};
        float[] tint = U.color(a, "color"); tint = tint != null ? U.toLinear(tint) : new float[]{1, 1, 1};
        ov.p.put("axisU", U2); ov.p.put("axisV", V2); ov.p.put("size", new float[]{w, h}); ov.p.put("tint", tint); ov.p.put("opacity", new float[]{op}); ov.p.put("rough", new float[]{U.num(a, 0.9f, "rugosidad")}); ov.p.put("origin", c);
        put(id, ov);
        return new JSONObject().put("id", id).put("tipo", tipo).put("posicion", U.jarr(c)).put("normal", U.jarr(n)).put("nota", "Pegado a la cara; si mueves el objeto decal la textura lo sigue. Para curvas usa varios decals pequeños.");
    }
    private static float[] pt(float[] u, float[] v, float[] n, float a, float b, float d) { return new float[]{u[0] * a + v[0] * b + n[0] * d, u[1] * a + v[1] * b + n[1] * d, u[2] * a + v[2] * b + n[2] * d}; }

    // ---------------- AGUA ----------------
    public static JSONObject agua(JSONObject a) throws Exception {
        boolean disco = U.strOr(a, "rectangulo", "forma").equals("disco"); float W = U.clamp(U.num(a, 40f, "ancho"), 0.5f, 5000f), Lz = U.clamp(U.num(a, W, "largo"), 0.5f, 5000f), R = U.num(a, W / 2f, "radio");
        float transp = U.clamp(U.num(a, 0f, "transparencia"), 0f, 0.95f); MB mb = new MB(0f); float[] up = {0, 1, 0};
        if (disco) { int s = 48; float[] c0 = {0, 0, 0}; for (int i = 0; i < s; i++) { double a0 = i * 2 * Math.PI / s, a1 = (i + 1) * 2 * Math.PI / s; mb.triDir(c0, new float[]{(float) Math.cos(a0) * R, 0, (float) Math.sin(a0) * R}, new float[]{(float) Math.cos(a1) * R, 0, (float) Math.sin(a1) * R}, up); } }
        else { int g = 8; for (int i = 0; i < g; i++) for (int j = 0; j < g; j++) { float x0 = -W / 2 + W * i / g, x1 = -W / 2 + W * (i + 1) / g, z0 = -Lz / 2 + Lz * j / g, z1 = -Lz / 2 + Lz * (j + 1) / g; mb.quadDir(new float[]{x0, 0, z0}, new float[]{x0, 0, z1}, new float[]{x1, 0, z1}, new float[]{x1, 0, z0}, up); } }
        float[] pos = U.vec(a, 3, "posicion"); if (pos == null) pos = new float[]{0, 0, 0};
        String id = addMesh(mb, a, U.strOr(a, "agua", "nombre"), pos); if (id == null) throw new ToolError("No se pudo crear el agua", null);
        float[] deep = U.color(a, "color_profundo"), sh = U.color(a, "color_superficie");
        Ov ov = new Ov(); ov.kind = transp > 0.01f ? "agua_clara" : "agua";
        ov.p.put("deep", U.toLinear(deep != null ? deep : U.hexToSrgb("#0c2a3a"))); ov.p.put("shallow", U.toLinear(sh != null ? sh : U.hexToSrgb("#2c6b73")));
        ov.p.put("ripple", new float[]{U.clamp(U.num(a, 0.5f, "ondas"), 0f, 3f)}); ov.p.put("speed", new float[]{U.num(a, 1f, "velocidad")}); ov.p.put("tiling", new float[]{1f / Math.max(0.2f, U.num(a, 3f, "escala_olas"))});
        ov.p.put("rough", new float[]{U.clamp(U.num(a, 0.04f, "rugosidad"), 0.01f, 0.5f)}); ov.p.put("foam", new float[]{U.clamp(U.num(a, 0.15f, "espuma"), 0f, 1f)}); ov.p.put("alpha", new float[]{1f - transp});
        put(id, ov);
        boolean ssr = false;
        if (U.bool(a, true, "activar_reflejos")) { ToolsPlus.mergePost(new JSONObject().put("reflejos_pantalla", new JSONObject().put("activo", true).put("grosor", 0.2).put("distancia_max", 8.0))); ssr = true; }
        return new JSONObject().put("id", id).put("forma", disco ? "disco" : "rectangulo").put("reflejos_pantalla_activados", ssr)
            .put("nota", "Refleja el cielo (IBL) y lo visible en pantalla (SSR). Para ver el castillo reflejado, que el castillo esté dentro del encuadre. Con transparencia>0 no hay SSR.");
    }

    // ---------------- RAYOS DE LUZ ----------------
    public static JSONObject rayos(JSONObject a) throws Exception {
        float[] dir = U.vec(a, 3, "direccion");
        if (dir == null) { SkyGen.Params sk = EnvFx.skyOn ? EnvFx.sky : null; if (sk != null) { float[] sd = sk.sunDir(); dir = new float[]{-sd[0], -sd[1], -sd[2]}; } else dir = new float[]{0.3f, -1f, 0.2f}; }
        dir = MB.nrm(dir); float len = U.clamp(U.num(a, 12f, "largo"), 0.5f, 500f), r0 = U.num(a, 0.35f, "radio_inicio"), r1 = U.num(a, r0 * 3f, "radio_fin"); int n = Math.max(1, Math.min(14, U.integer(a, 3, "cantidad"))); float spread = U.num(a, 1.2f, "dispersion");
        List<float[]> origins = new ArrayList<float[]>(); List<Float> radii = new ArrayList<Float>(); JSONArray vent = U.arr(a, "ventanas");
        Random rnd = new Random(U.integer(a, 1, "semilla") * 29L);
        if (vent != null && vent.length() > 0) {
            synchronized (AppModel.INSTANCE.getLock()) { for (int i = 0; i < vent.length(); i++) { SceneObject o = obj(String.valueOf(vent.opt(i))); float[] bb = new float[6]; o.worldBounds(bb);
                float wx = bb[3] - bb[0], wy = bb[4] - bb[1], wz = bb[5] - bb[2]; float rr = Math.max(0.2f, Math.max(wx, Math.max(wy, wz)) * 0.45f); origins.add(new float[]{(bb[0] + bb[3]) / 2f, (bb[1] + bb[4]) / 2f, (bb[2] + bb[5]) / 2f}); radii.add(rr); } }
        } else {
            float[] o0 = U.vec(a, 3, "origen"); if (o0 == null) throw new ToolError("Indica 'origen' [x,y,z] (punto de entrada de la luz) o 'ventanas' [ids]", null);
            for (int i = 0; i < n; i++) { float ox = n == 1 ? 0 : (rnd.nextFloat() - 0.5f) * 2f * spread, oz = n == 1 ? 0 : (rnd.nextFloat() - 0.5f) * 2f * spread; origins.add(new float[]{o0[0] + ox, o0[1], o0[2] + oz}); radii.add(r0 * (0.7f + rnd.nextFloat() * 0.6f)); }
        }
        float[] col = U.color(a, "color"); col = U.toLinear(col != null ? col : U.hexToSrgb("#fff1c8")); float inten = U.num(a, 0.35f, "intensidad"), edge = U.num(a, 1.6f, "borde"), fall = U.num(a, 1.3f, "caida");
        JSONArray ids = new JSONArray();
        for (int i = 0; i < origins.size(); i++) {
            float[] o = origins.get(i); float rs = radii.get(i), re = rs * (r1 / Math.max(0.01f, r0)); MB mb = new MB(0f);
            float[] ref = Math.abs(dir[1]) > 0.95f ? new float[]{1, 0, 0} : new float[]{0, 1, 0}; float[] ux = MB.nrm(MB.cross(ref, dir)), uy = MB.nrm(MB.cross(dir, ux)); int sides = 14;
            float[][] ring0 = new float[sides][], ring1 = new float[sides][]; float[][] nr = new float[sides][];
            for (int s = 0; s < sides; s++) { double q = s * 2 * Math.PI / sides; float cq = (float) Math.cos(q), sq = (float) Math.sin(q); float[] d = {ux[0] * cq + uy[0] * sq, ux[1] * cq + uy[1] * sq, ux[2] * cq + uy[2] * sq}; nr[s] = d;
                ring0[s] = new float[]{d[0] * rs, d[1] * rs, d[2] * rs}; ring1[s] = new float[]{dir[0] * len + d[0] * re, dir[1] * len + d[1] * re, dir[2] * len + d[2] * re}; }
            for (int s = 0; s < sides; s++) { int s2 = (s + 1) % sides; mb.triS(ring0[s], ring1[s], ring1[s2], nr[s], nr[s], nr[s2]); mb.triS(ring0[s], ring1[s2], ring0[s2], nr[s], nr[s2], nr[s2]); }
            String id = addMesh(mb, a, U.strOr(a, "rayo", "nombre") + "_" + (i + 1), o); if (id == null) continue;
            Ov ov = new Ov(); ov.kind = "rayos"; ov.follow = true; ov.local = new float[]{0, 0, 0};
            ov.p.put("origin", o); ov.p.put("dir", dir); ov.p.put("len", new float[]{len}); ov.p.put("color", col); ov.p.put("intensity", new float[]{inten}); ov.p.put("edge", new float[]{edge}); ov.p.put("falloff", new float[]{fall});
            put(id, ov); ids.put(id);
        }
        return new JSONObject().put("objetos", ids).put("direccion", U.jarr(dir)).put("nota", "Aditivos: se ven mejor con niebla (ambiente_post.niebla) y bloom activado.");
    }

    // ---------------- LUCES EMISIVAS ----------------
    public static JSONObject luzEmisiva(JSONObject a) throws Exception {
        JSONArray ids = U.arr(a, "objetos", "ids"); if (ids == null) throw new ToolError("Indica 'objetos' [ids]", null);
        float[] col = U.color(a, "color"); float[] colS = col != null ? col : U.hexToSrgb("#ffb45a"); float[] lin = U.toLinear(colS);
        float inten = U.num(a, 1.0f, "intensidad"), rad = U.num(a, 9f, "alcance"), em = U.num(a, 1.2f, "emision"), dist = U.num(a, 0.8f, "distancia"); String eje = U.strOr(a, "+z", "eje"); boolean luz = U.bool(a, true, "luz"); boolean inner = U.bool(a, false, "luz_interior");
        JSONArray made = new JSONArray(); JSONArray lights = new JSONArray();
        synchronized (AppModel.INSTANCE.getLock()) {
            AppModel.INSTANCE.checkpoint("luz_emisiva");
            for (int i = 0; i < ids.length(); i++) {
                SceneObject o = obj(String.valueOf(ids.opt(i))); float[] bb = new float[6]; o.worldBounds(bb);
                if (em > 0f) { o.getMaterial().setEmissive(new float[]{lin[0] * em, lin[1] * em, lin[2] * em}); made.put(o.getId()); }
                if (luz) {
                    float[] c = {(bb[0] + bb[3]) / 2f, (bb[1] + bb[4]) / 2f, (bb[2] + bb[5]) / 2f}; float sgn = eje.startsWith("-") ? -1f : 1f; int ax = eje.contains("x") ? 0 : (eje.contains("y") ? 1 : 2);
                    for (int s = 0; s < (inner ? 2 : 1); s++) { float[] p = c.clone(); p[ax] += sgn * dist * (s == 0 ? 1f : -1f);
                        EnvFx.Light l = EnvFx.newLight("puntual"); l.pos = p; l.color = lin; l.intensity = inten * (s == 0 ? 1f : 0.7f); l.radius = rad; l.shadows = false; EnvFx.touchLight(l); lights.put(l.id); }
                }
            }
            AppModel.INSTANCE.notifyChanged();
        }
        return new JSONObject().put("emisivos", made).put("luces", lights).put("nota", "Las luces no tienen sombra; baja 'intensidad' si queman la piedra cercana.");
    }

    public static JSONObject quitar(JSONObject a) throws Exception {
        List<String> ids = new ArrayList<String>();
        if (U.bool(a, false, "todos")) { synchronized (LOCK) { ids.addAll(ovs.keySet()); } } else ids = PbrMat.targets(a);
        int n = 0; synchronized (LOCK) { for (String id : ids) if (ovs.remove(id) != null) { removeQ.add(id); n++; } }
        return new JSONObject().put("quitado_de", n);
    }
}
