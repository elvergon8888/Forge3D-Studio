package com.forge3d.studio.plus;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Utilidades: matematicas, color, lectura de argumentos JSON y constructores de esquemas. */
public final class U {
    private U() {}

    public static int mod(int a, int n) { int r = a % n; return r < 0 ? r + n : r; }
    public static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }
    public static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    public static float smooth(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }
    public static float s2l(float c) { return c <= 0.04045f ? c / 12.92f : (float) Math.pow((c + 0.055f) / 1.055f, 2.4f); }
    public static float l2s(float c) {
        if (c <= 0f) return 0f;
        if (c >= 1f) return 1f;
        return c <= 0.0031308f ? c * 12.92f : (float) (1.055 * Math.pow(c, 1.0 / 2.4) - 0.055);
    }
    public static float[] hexToSrgb(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.startsWith("#")) s = s.substring(1);
        try {
            if (s.length() == 3) s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
            if (s.length() != 6) return null;
            int v = Integer.parseInt(s, 16);
            return new float[]{((v >> 16) & 255) / 255f, ((v >> 8) & 255) / 255f, (v & 255) / 255f};
        } catch (Exception e) { return null; }
    }
    public static float[] toLinear(float[] c) { return new float[]{s2l(c[0]), s2l(c[1]), s2l(c[2])}; }
    public static float[] norm3(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        if (l < 1e-9f) return new float[]{0, 1, 0};
        return new float[]{x / l, y / l, z / l};
    }

    // ---------- lectura de argumentos ----------
    public static boolean has(JSONObject j, String... keys) {
        if (j == null) return false;
        for (String k : keys) if (j.has(k) && !j.isNull(k)) return true;
        return false;
    }
    private static Object raw(JSONObject j, String... keys) {
        if (j == null) return null;
        for (String k : keys) if (j.has(k) && !j.isNull(k)) return j.opt(k);
        return null;
    }
    public static Float num(JSONObject j, String... keys) {
        Object o = raw(j, keys);
        if (o instanceof Number) return ((Number) o).floatValue();
        if (o instanceof String) { try { return Float.parseFloat((String) o); } catch (Exception e) { return null; } }
        return null;
    }
    public static float num(JSONObject j, float def, String... keys) { Float f = num(j, keys); return f == null ? def : f; }
    public static Integer integer(JSONObject j, String... keys) { Float f = num(j, keys); return f == null ? null : Integer.valueOf(Math.round(f)); }
    public static int integer(JSONObject j, int def, String... keys) { Integer f = integer(j, keys); return f == null ? def : f; }
    public static Boolean bool(JSONObject j, String... keys) {
        Object o = raw(j, keys);
        if (o instanceof Boolean) return (Boolean) o;
        if (o instanceof String) {
            String s = ((String) o).toLowerCase();
            if (s.equals("true") || s.equals("si") || s.equals("sí") || s.equals("1")) return Boolean.TRUE;
            if (s.equals("false") || s.equals("no") || s.equals("0")) return Boolean.FALSE;
        }
        if (o instanceof Number) return ((Number) o).intValue() != 0;
        return null;
    }
    public static boolean bool(JSONObject j, boolean def, String... keys) { Boolean b = bool(j, keys); return b == null ? def : b; }
    public static String str(JSONObject j, String... keys) {
        Object o = raw(j, keys);
        return o == null ? null : String.valueOf(o);
    }
    public static String strOr(JSONObject j, String def, String... keys) { String s = str(j, keys); return s == null ? def : s; }
    public static float[] vec(JSONObject j, int n, String... keys) {
        Object o = raw(j, keys);
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            if (a.length() < n) return null;
            float[] r = new float[n];
            for (int i = 0; i < n; i++) r[i] = (float) a.optDouble(i, 0.0);
            return r;
        }
        return null;
    }
    public static JSONObject obj(JSONObject j, String... keys) {
        Object o = raw(j, keys);
        return o instanceof JSONObject ? (JSONObject) o : null;
    }
    public static JSONArray arr(JSONObject j, String... keys) {
        Object o = raw(j, keys);
        return o instanceof JSONArray ? (JSONArray) o : null;
    }
    /** Color sRGB: "#RRGGBB" o [r,g,b] en 0..1 (o 0..255). Devuelve sRGB 0..1. */
    public static float[] color(JSONObject j, String... keys) {
        Object o = raw(j, keys);
        if (o instanceof String) return hexToSrgb((String) o);
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            if (a.length() >= 3) {
                float r = (float) a.optDouble(0), g = (float) a.optDouble(1), b = (float) a.optDouble(2);
                if (r > 1f || g > 1f || b > 1f) { r /= 255f; g /= 255f; b /= 255f; }
                return new float[]{clamp(r, 0, 1), clamp(g, 0, 1), clamp(b, 0, 1)};
            }
        }
        return null;
    }
    public static String hex(float[] srgb) {
        int r = Math.round(clamp(srgb[0], 0, 1) * 255), g = Math.round(clamp(srgb[1], 0, 1) * 255), b = Math.round(clamp(srgb[2], 0, 1) * 255);
        return String.format("#%02X%02X%02X", r, g, b);
    }
    public static JSONArray jarr(float[] a) {
        JSONArray r = new JSONArray();
        for (float v : a) { try { r.put(Math.round(v * 10000.0) / 10000.0); } catch (Exception e) { } }
        return r;
    }

    // ---------- esquemas JSON ----------
    public static JSONObject prop(String type, String desc) {
        JSONObject o = new JSONObject();
        try { o.put("type", type); if (desc != null) o.put("description", desc); } catch (Exception e) { }
        return o;
    }
    public static JSONObject pNum(String desc, Double min, Double max) {
        JSONObject o = prop("number", desc);
        try { if (min != null) o.put("minimum", min); if (max != null) o.put("maximum", max); } catch (Exception e) { }
        return o;
    }
    public static JSONObject pNum(String desc) { return prop("number", desc); }
    public static JSONObject pInt(String desc, Integer min, Integer max) {
        JSONObject o = prop("integer", desc);
        try { if (min != null) o.put("minimum", min); if (max != null) o.put("maximum", max); } catch (Exception e) { }
        return o;
    }
    public static JSONObject pBool(String desc) { return prop("boolean", desc); }
    public static JSONObject pStr(String desc) { return prop("string", desc); }
    public static JSONObject pEnum(String desc, String... values) {
        JSONObject o = prop("string", desc);
        try { JSONArray a = new JSONArray(); for (String v : values) a.put(v); o.put("enum", a); } catch (Exception e) { }
        return o;
    }
    public static JSONObject pVec(String desc, int n) {
        JSONObject o = prop("array", desc);
        try {
            JSONObject it = new JSONObject(); it.put("type", "number");
            o.put("items", it); o.put("minItems", n); o.put("maxItems", n);
        } catch (Exception e) { }
        return o;
    }
    public static JSONObject pColor(String desc) {
        JSONObject o = prop("string", desc + " (#RRGGBB o [r,g,b] 0..1)");
        return o;
    }
    public static JSONObject pObj(String desc) {
        JSONObject o = prop("object", desc);
        return o;
    }
    public static JSONObject pArr(String desc, JSONObject items) {
        JSONObject o = prop("array", desc);
        try { o.put("items", items); } catch (Exception e) { }
        return o;
    }
    /** objeto = {type:object, properties:{...}, required:[...]} ; props en pares nombre, esquema. */
    public static JSONObject schema(String[] required, Object... nameSchemaPairs) {
        JSONObject s = new JSONObject();
        try {
            s.put("type", "object");
            JSONObject p = new JSONObject();
            for (int i = 0; i + 1 < nameSchemaPairs.length; i += 2) p.put((String) nameSchemaPairs[i], nameSchemaPairs[i + 1]);
            s.put("properties", p);
            if (required != null && required.length > 0) {
                JSONArray r = new JSONArray();
                for (String q : required) r.put(q);
                s.put("required", r);
            }
        } catch (Exception e) { }
        return s;
    }
    public static List<String> list(String... s) { List<String> l = new ArrayList<String>(); for (String x : s) l.add(x); return l; }

    // ---------- ruido ----------
    public static int hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }
    public static float hash01(int x, int y, int seed) { return (hash(x, y, seed) & 0xFFFFFF) / 16777215f; }
    public static float vnoise(float x, float y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi;
        float ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy);
        float a = hash01(xi, yi, seed), b = hash01(xi + 1, yi, seed), c = hash01(xi, yi + 1, seed), d = hash01(xi + 1, yi + 1, seed);
        return lerp(lerp(a, b, ux), lerp(c, d, ux), uy);
    }
    /** ruido periodico (tileable) con periodo entero p en las dos direcciones. */
    public static float pnoise(float x, float y, int p, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi;
        float ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy);
        int x0 = U.mod(xi, p), x1 = U.mod(xi + 1, p), y0 = U.mod(yi, p), y1 = U.mod(yi + 1, p);
        float a = hash01(x0, y0, seed), b = hash01(x1, y0, seed), c = hash01(x0, y1, seed), d = hash01(x1, y1, seed);
        return lerp(lerp(a, b, ux), lerp(c, d, ux), uy);
    }
    public static float fbm(float x, float y, int oct, int seed) {
        float s = 0, a = 0.5f, f = 1f, n = 0;
        for (int i = 0; i < oct; i++) { s += a * vnoise(x * f, y * f, seed + i * 17); n += a; a *= 0.5f; f *= 2.03f; }
        return s / n;
    }
    public static float pfbm(float x, float y, int period, int oct, int seed) {
        float s = 0, a = 0.5f, n = 0; int f = 1;
        for (int i = 0; i < oct; i++) { s += a * pnoise(x * f, y * f, period * f, seed + i * 31); n += a; a *= 0.5f; f *= 2; }
        return s / n;
    }
}
