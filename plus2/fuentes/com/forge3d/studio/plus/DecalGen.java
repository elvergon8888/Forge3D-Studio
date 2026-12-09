package com.forge3d.studio.plus;

import android.graphics.Bitmap;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/** Texturas RGBA procedurales para decals (grietas, musgo, hollin, humedad...). */
public final class DecalGen {
    private DecalGen() {}
    public static final String[] TIPOS = {"grietas", "musgo", "hollin", "humedad", "oxido", "goteras", "liquen", "manchas", "runas"};
    public static final class Img { public String key; public int size; public ByteBuffer rgba; }

    private static float[] c(String hex) { return U.hexToSrgb(hex); }
    private static float[] ramp(float t, float[][] st) { t = U.clamp(t, 0f, 1f) * (st.length - 1); int i = Math.min((int) t, st.length - 2); float f = t - i; return new float[]{U.lerp(st[i][0], st[i + 1][0], f), U.lerp(st[i][1], st[i + 1][1], f), U.lerp(st[i][2], st[i + 1][2], f)}; }
    private static float[] vor(float x, float y, int n, int seed) {
        float px = x * n, py = y * n; int ix = (int) Math.floor(px), iy = (int) Math.floor(py); float f1 = 9, f2 = 9, id = 0;
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) { int cx = ix + i, cy = iy + j; float dx = cx + U.hash01(cx, cy, seed) - px, dy = cy + U.hash01(cx, cy, seed + 77) - py; float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < f1) { f2 = f1; f1 = d; id = U.hash01(cx, cy, seed + 5); } else if (d < f2) f2 = d; }
        return new float[]{f1, f2, id};
    }
    private static float distSeg(float px, float py, float ax, float ay, float bx, float by) {
        float vx = bx - ax, vy = by - ay, wx = px - ax, wy = py - ay; float t = U.clamp((wx * vx + wy * vy) / (vx * vx + vy * vy + 1e-9f), 0f, 1f);
        float dx = px - (ax + vx * t), dy = py - (ay + vy * t); return (float) Math.sqrt(dx * dx + dy * dy);
    }

    public static Img generate(String tipo, int S, int seed) {
        Img im = new Img(); im.size = S; im.rgba = ByteBuffer.allocateDirect(S * S * 4).order(ByteOrder.nativeOrder());
        Random rnd = new Random(seed * 7919L + 11);
        // glifos para runas
        float[][][] glyphs = null;
        if (tipo.equals("runas")) { glyphs = new float[6][][]; for (int g = 0; g < 6; g++) { int segs = 3 + rnd.nextInt(3); glyphs[g] = new float[segs][4]; float x = 0.15f + rnd.nextFloat() * 0.7f, y = 0.1f; for (int s = 0; s < segs; s++) { float nx = U.clamp(x + (rnd.nextFloat() - 0.5f) * 0.6f, 0.08f, 0.92f), ny = U.clamp(y + 0.8f / segs + (rnd.nextFloat() - 0.4f) * 0.15f, 0.05f, 0.95f); glyphs[g][s] = new float[]{x, y, nx, ny}; x = nx; y = ny; } } }
        for (int j = 0; j < S; j++) for (int i = 0; i < S; i++) {
            float u = (i + 0.5f) / S, v = 1f - (j + 0.5f) / S; // v hacia arriba
            float dxc = (u - 0.5f) * 2f, dyc = (v - 0.5f) * 2f; float rr = (float) Math.sqrt(dxc * dxc + dyc * dyc);
            float edge = 1f - U.smooth(0.72f, 0.98f, Math.max(Math.abs(dxc), Math.abs(dyc)));
            float[] col = {0.1f, 0.1f, 0.1f}; float al = 0f;
            if (tipo.equals("grietas")) {
                float wx = U.fbm(u * 6f, v * 6f, 3, seed) * 0.12f, wy = U.fbm(u * 6f + 9f, v * 6f, 3, seed + 2) * 0.12f;
                float[] vo = vor(u + wx, v + wy, 5, seed); float line = 1f - U.smooth(0.0f, 0.04f, vo[1] - vo[0]);
                float[] v2 = vor(u + wy, v + wx, 13, seed + 4); float fine = (1f - U.smooth(0.0f, 0.035f, v2[1] - v2[0])) * 0.6f;
                float mask = U.smooth(0.34f, 0.56f, U.fbm(u * 3f, v * 3f, 4, seed + 8)); al = Math.max(line, fine * mask) * mask * edge; col = mix(c("#12100f"), c("#3a342d"), U.fbm(u * 40f, v * 40f, 2, seed));
            } else if (tipo.equals("musgo")) {
                float m = U.fbm(u * 6f, v * 6f, 5, seed) + 0.22f * U.fbm(u * 34f, v * 34f, 3, seed + 3) + (1f - v) * 0.12f; al = U.smooth(0.55f, 0.66f, m) * edge; col = ramp(U.fbm(u * 18f, v * 18f, 3, seed + 6), new float[][]{c("#1c2e10"), c("#35571d"), c("#5c8a2c"), c("#7aa23c")});
            } else if (tipo.equals("hollin")) {
                float cx = 0.5f + (U.fbm(v * 4f, 0f, 3, seed) - 0.5f) * 0.3f; float width = 0.07f + 0.30f * v; float w = (float) Math.exp(-Math.pow((u - cx) / width, 2)); float fade = (1f - U.smooth(0.55f, 1f, v)) * U.smooth(0f, 0.05f, v);
                al = w * fade * (0.45f + 0.55f * U.fbm(u * 9f, v * 6f, 4, seed + 1)) * 0.88f * U.smooth(0f, 0.2f, edge + 0.0f); col = mix(c("#0b0a09"), c("#2a2623"), U.fbm(u * 20f, v * 20f, 2, seed));
            } else if (tipo.equals("humedad")) {
                float m = U.fbm(u * 5f, v * 5f, 5, seed); float drip = U.vnoise(u * 40f, v * 3f, seed + 4); al = (U.smooth(0.46f, 0.6f, m) * 0.5f + U.smooth(0.62f, 0.82f, drip) * 0.35f * (1f - v)) * edge; col = mix(c("#16202a"), c("#26323a"), U.fbm(u * 15f, v * 15f, 2, seed));
            } else if (tipo.equals("oxido")) {
                float n = U.vnoise(u * 22f, v * 2.6f, seed) * 0.7f + U.fbm(u * 8f, v * 8f, 3, seed + 3) * 0.5f; float top = U.smooth(0.0f, 0.5f, v); al = U.smooth(0.5f, 0.72f, n) * (0.4f + 0.6f * top) * 0.85f * edge; col = ramp(U.fbm(u * 25f, v * 25f, 3, seed + 5), new float[][]{c("#4a1f0e"), c("#8a3f1a"), c("#b4602a")});
            } else if (tipo.equals("goteras")) {
                float n = U.vnoise(u * 70f, v * 2.2f, seed); float vein = U.smooth(0.62f, 0.8f, n) * (0.5f + 0.5f * U.fbm(u * 6f, v * 4f, 3, seed + 2)); al = vein * 0.55f * (1f - 0.5f * v) * edge; col = mix(c("#1f2a22"), c("#3a4a36"), U.fbm(u * 18f, v * 18f, 2, seed));
            } else if (tipo.equals("liquen")) {
                float[] vo = vor(u, v, 15, seed); float cell = 1f - U.smooth(0.12f, 0.3f, vo[0]); float pick = vo[2] > 0.5f ? 1f : 0f; float cluster = U.smooth(0.45f, 0.65f, U.fbm(u * 4f, v * 4f, 3, seed + 1)); al = cell * pick * cluster * edge * 0.9f;
                col = vo[2] > 0.78f ? c("#c98a2e") : mix(c("#9cb07a"), c("#c8d4a0"), vo[2]);
            } else if (tipo.equals("manchas")) {
                float m = U.fbm(u * 4.5f, v * 4.5f, 5, seed); al = U.smooth(0.5f, 0.68f, m) * 0.55f * edge; col = mix(c("#3b3229"), c("#5e5445"), U.fbm(u * 14f, v * 14f, 3, seed + 3));
            } else { // runas
                int gx = Math.min(2, (int) (u * 3f)), gy = Math.min(1, (int) ((1f - v) * 2f)); int gi = (gx + gy * 3) % 6; float lu = u * 3f - gx, lv = (1f - v) * 2f - gy; float best = 9f;
                for (float[] sg : glyphs[gi]) best = Math.min(best, distSeg(lu, lv, sg[0], sg[1], sg[2], sg[3]));
                al = (1f - U.smooth(0.018f, 0.045f, best)) * (0.8f + 0.2f * U.vnoise(u * 90f, v * 90f, seed)) * edge; col = mix(c("#1c1710"), c("#4a3a22"), U.vnoise(u * 50f, v * 50f, seed + 1));
            }
            int o = (j * S + i) * 4; im.rgba.put(o, (byte) Math.round(U.clamp(col[0], 0f, 1f) * 255)); im.rgba.put(o + 1, (byte) Math.round(U.clamp(col[1], 0f, 1f) * 255)); im.rgba.put(o + 2, (byte) Math.round(U.clamp(col[2], 0f, 1f) * 255)); im.rgba.put(o + 3, (byte) Math.round(U.clamp(al, 0f, 1f) * 255));
        }
        im.rgba.rewind(); return im;
    }
    private static float[] mix(float[] a, float[] b, float t) { return new float[]{U.lerp(a[0], b[0], t), U.lerp(a[1], b[1], t), U.lerp(a[2], b[2], t)}; }

    public static Img fromBitmap(Bitmap b) {
        int m = Math.max(b.getWidth(), b.getHeight()); int S = m >= 1024 ? 1024 : (m >= 512 ? 512 : (m >= 256 ? 256 : 128));
        Bitmap s = Bitmap.createScaledBitmap(b, S, S, true); int[] px = new int[S * S]; s.getPixels(px, 0, S, 0, 0, S, S);
        Img im = new Img(); im.size = S; im.rgba = ByteBuffer.allocateDirect(S * S * 4).order(ByteOrder.nativeOrder());
        for (int i = 0; i < px.length; i++) { int p = px[i]; im.rgba.put((byte) ((p >> 16) & 255)).put((byte) ((p >> 8) & 255)).put((byte) (p & 255)).put((byte) ((p >> 24) & 255)); }
        im.rgba.rewind(); return im;
    }
}
