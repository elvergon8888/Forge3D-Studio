package com.forge3d.studio.plus;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Texturas PBR procedurales (tileables) y carga de mapas desde archivo / base64. */
public final class PbrGen {
    private PbrGen() {}
    public static final String[] PRESETS = {"roca", "ladrillo", "adoquin", "grava", "madera", "hierba", "tierra", "arena", "nieve", "musgo", "concreto", "metal_oxidado", "marmol", "pizarra", "teja", "sillares", "piel_clara", "piel_media", "piel_morena", "piel_oscura", "floral_azul", "punto_acanalado"};

    public static final class Set {
        public String key; public int size;
        public ByteBuffer albedo, normal, orm;   // RGBA8; albedo sRGB con altura en A
    }

    // ---------- ayudas ----------
    private static float[] ramp(float t, float[][] stops) {
        t = U.clamp(t, 0f, 1f) * (stops.length - 1);
        int i = Math.min((int) t, stops.length - 2); float f = t - i;
        return new float[]{U.lerp(stops[i][0], stops[i + 1][0], f), U.lerp(stops[i][1], stops[i + 1][1], f), U.lerp(stops[i][2], stops[i + 1][2], f)};
    }
    private static float[] c(String hex) { return U.hexToSrgb(hex); }
    private static float[] mix(float[] a, float[] b, float t) { return new float[]{U.lerp(a[0], b[0], t), U.lerp(a[1], b[1], t), U.lerp(a[2], b[2], t)}; }

    /** Voronoi periodico: devuelve {distF1, distF2, idHash01}. n celdas por lado. */
    private static float[] voronoi(float x, float y, int n, int seed) {
        float px = x * n, py = y * n; int ix = (int) Math.floor(px), iy = (int) Math.floor(py);
        float f1 = 9f, f2 = 9f; float id = 0f;
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
            int cx = ix + i, cy = iy + j; int wx = U.mod(cx, n), wy = U.mod(cy, n);
            float ox = U.hash01(wx, wy, seed), oy = U.hash01(wx, wy, seed + 77);
            float dx = cx + ox - px, dy = cy + oy - py; float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < f1) { f2 = f1; f1 = d; id = U.hash01(wx, wy, seed + 5); } else if (d < f2) f2 = d;
        }
        return new float[]{f1, f2, id};
    }

    /** Genera un set procedural. size potencia de 2 (256/512/1024). */
    public static Set generate(String preset, int size, int seed) {
        final int S = size; float[] H = new float[S * S]; float[][] col = new float[S * S][]; float[] rough = new float[S * S]; float[] metal = new float[S * S];
        float nstr; String p = preset;
        int per = 4; // periodo base de ruido
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            float u = (float) x / S, v = (float) y / S; int i = y * S + x;
            float h; float[] cc; float r = 0.8f, m = 0f;
            if (p.startsWith("piel_")) {
                String tone = p.equals("piel_media") ? "#d9a98a" : (p.equals("piel_morena") ? "#a9714f" : (p.equals("piel_oscura") ? "#6b4328" : "#ecc9b6")); float frDen = p.equals("piel_clara") ? 0.07f : (p.equals("piel_media") ? 0.03f : 0.012f);
                float n1 = U.pfbm(u * 5, v * 5, 5, 4, seed); float pore = U.pnoise(u * 180, v * 180, 180, seed + 4); float pore2 = U.pnoise(u * 90, v * 90, 90, seed + 8); float[] base = c(tone);
                float tint = 0.95f + 0.09f * n1; float red = 0.02f * U.pfbm(u * 9, v * 9, 9, 3, seed + 2);
                // pecas
                int cells = 48; float cx = u * cells, cy = v * cells; int ix = (int) Math.floor(cx), iy = (int) Math.floor(cy); float fr = 0f;
                for (int dj = -1; dj <= 1; dj++) for (int di = -1; di <= 1; di++) { int gx = ix + di, gy = iy + dj; if (U.hash01(Math.floorMod(gx, cells), Math.floorMod(gy, cells), seed + 31) < frDen) { float px = gx + 0.2f + 0.6f * U.hash01(Math.floorMod(gx, cells), Math.floorMod(gy, cells), seed + 32), py = gy + 0.2f + 0.6f * U.hash01(Math.floorMod(gx, cells), Math.floorMod(gy, cells), seed + 33); float dd = (float) Math.sqrt((cx - px) * (cx - px) + (cy - py) * (cy - py)); fr = Math.max(fr, 1f - U.smooth(0.10f, 0.26f, dd)); } }
                cc = new float[]{U.clamp(base[0] * tint + red - fr * 0.10f, 0f, 1f), U.clamp(base[1] * tint - fr * 0.17f, 0f, 1f), U.clamp(base[2] * tint - fr * 0.20f, 0f, 1f)};
                h = 0.5f + 0.18f * pore + 0.12f * pore2 + 0.05f * n1; r = 0.50f + 0.12f * pore2;
            } else if (p.equals("floral_azul")) {
                float[] navy = c("#10294a"); float[] teal = c("#1f8c8a"); float[] teal2 = c("#2fb0a8"); float[] white = c("#e9f1ef"); cc = navy; float leaf = 0f, vein = 0f; int n = 6; float uu = u * n, vv = v * n; int ix = (int) Math.floor(uu), iy = (int) Math.floor(vv);
                for (int dj = -1; dj <= 1; dj++) for (int di = -1; di <= 1; di++) { int gx = ix + di, gy = iy + dj; int wx = Math.floorMod(gx, n), wy = Math.floorMod(gy, n); float lcx = gx + 0.15f + 0.7f * U.hash01(wx, wy, seed + 1), lcy = gy + 0.15f + 0.7f * U.hash01(wx, wy, seed + 2); float ang = U.hash01(wx, wy, seed + 3) * 6.2832f; float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
                    float dx = uu - lcx, dy = vv - lcy; float lx = dx * ca + dy * sa, ly = -dx * sa + dy * ca; float la = 0.62f * (0.8f + 0.5f * U.hash01(wx, wy, seed + 4)), lb = 0.20f; float shape = (lx / la) * (lx / la) + (ly / (lb * (1f - 0.55f * Math.abs(lx / la)))) * (ly / (lb * (1f - 0.55f * Math.abs(lx / la)))); if (shape < 1f) { leaf = 1f; if (Math.abs(ly) < 0.018f) vein = 1f; } }
                float[] lc = mix(teal, teal2, U.hash01((int) (u * 40), (int) (v * 40), seed) * 0.5f + U.pnoise(u * 20, v * 20, 20, seed) * 0.5f); if (leaf > 0f) cc = vein > 0f ? mix(lc, white, 0.35f) : lc;
                int dn = 14; float du = u * dn, dv = v * dn; int dix = (int) Math.floor(du), diy = (int) Math.floor(dv); float dot = 0f;
                for (int dj = -1; dj <= 1; dj++) for (int di = -1; di <= 1; di++) { int gx = dix + di, gy = diy + dj; int wx = Math.floorMod(gx, dn), wy = Math.floorMod(gy, dn); if (U.hash01(wx, wy, seed + 9) > 0.55f) { float px = gx + 0.2f + 0.6f * U.hash01(wx, wy, seed + 10), py = gy + 0.2f + 0.6f * U.hash01(wx, wy, seed + 11); float dd = (float) Math.sqrt((du - px) * (du - px) + (dv - py) * (dv - py)); dot = Math.max(dot, 1f - U.smooth(0.10f, 0.14f, dd)); } }
                if (dot > 0f && leaf == 0f) cc = mix(cc, white, dot);
                float weave = U.pnoise(u * 160, v * 160, 160, seed + 6); cc = new float[]{cc[0] * (0.94f + 0.08f * weave), cc[1] * (0.94f + 0.08f * weave), cc[2] * (0.94f + 0.08f * weave)}; h = 0.5f + 0.12f * weave; r = 0.78f;
            } else if (p.equals("punto_acanalado")) {
                int ribs = 48; float rib = 0.5f + 0.5f * (float) Math.cos(u * ribs * 6.2832f); float knit = U.pnoise(u * 220, v * 120, 220, seed + 2); float[] base = c("#ecEAE4"); float k = 0.90f + 0.07f * rib + 0.04f * knit;
                cc = new float[]{base[0] * k, base[1] * k, base[2] * k * 0.99f}; h = 0.25f + 0.65f * rib + 0.06f * knit; r = 0.93f;
            } else if (p.equals("pizarra")) {
                int rows = 10, cols = 5; float rh = 1f / rows; int row = (int) (v / rh); float cv = (v / rh) - row; float off = (row % 2 == 0) ? 0f : 0.5f / cols; float uu = u + off; uu = uu - (float) Math.floor(uu); int ccl = (int) (uu * cols); float cu = uu * cols - ccl;
                int tid = row * 31 + ccl; float tv = U.hash01(tid, 5, seed); float gap = 1f - U.smooth(0.0f, 0.06f, Math.min(Math.min(cu, 1f - cu) * 0.6f, Math.min(cv, 1f - cv)));
                float n1 = U.pfbm(u * 24, v * 24, 24, 4, seed); float[] sl = mix(c("#3a4048"), c("#5a626c"), tv); sl = mix(sl, c("#2a2f35"), U.clamp((n1 - 0.55f) * 1.5f, 0f, 0.5f));
                cc = mix(sl, c("#16191c"), gap); h = U.lerp(0.4f + 0.5f * cv * (0.6f + 0.4f * tv) + 0.05f * n1, 0.05f, gap); r = U.lerp(0.55f, 0.9f, gap);
            } else if (p.equals("teja")) {
                int rows = 8, cols = 10; float rh = 1f / rows; int row = (int) (v / rh); float cv = (v / rh) - row; float off = (row % 2 == 0) ? 0f : 0.5f / cols; float uu = u + off; uu = uu - (float) Math.floor(uu); int ccl = (int) (uu * cols); float cu = uu * cols - ccl;
                int tid = row * 17 + ccl; float tv = U.hash01(tid, 8, seed); float curve = (float) Math.sin(cu * Math.PI); float rim = 1f - U.smooth(0.0f, 0.12f, Math.min(cv, 1f - cv) * 0.5f + (1f - curve) * 0.08f);
                float n1 = U.pfbm(u * 20, v * 20, 20, 4, seed + 2); float[] tc = mix(c("#a04a2a"), c("#c8683a"), tv); tc = mix(tc, c("#6a3020"), U.clamp((n1 - 0.55f) * 1.4f, 0f, 0.55f));
                cc = mix(tc, c("#3a1e14"), rim * 0.7f); h = 0.3f + 0.5f * curve * (0.6f + 0.4f * cv) + 0.05f * n1; r = 0.72f;
            } else if (p.equals("sillares")) {
                int rows = 6; float[] rhs = new float[rows]; float acc = 0; for (int q = 0; q < rows; q++) { rhs[q] = 0.8f + 0.5f * U.hash01(q, 3, seed); acc += rhs[q]; }
                float yy = v * acc; int row = 0; float yAcc = 0; while (row < rows - 1 && yy > yAcc + rhs[row]) { yAcc += rhs[row]; row++; } float cv = (yy - yAcc) / rhs[row];
                int cols = 3 + (int) (U.hash01(row, 9, seed) * 2.5f); float off = U.hash01(row, 4, seed); float uu = u * cols + off * cols; int ccl = (int) Math.floor(uu); float cu = uu - ccl; int tid = row * 23 + ((ccl % cols) + cols) % cols;
                float tv = U.hash01(tid, 1, seed); float gap = 1f - U.smooth(0.0f, 0.045f, Math.min(Math.min(cu, 1f - cu) * 0.35f, Math.min(cv, 1f - cv) * 0.5f)); float n1 = U.pfbm(u * 12, v * 12, 12, 5, seed + 4); float n2 = U.pfbm(u * 40, v * 40, 40, 3, seed + 7);
                float[] st = mix(c("#8a8478"), c("#b0a894"), tv); st = mix(st, c("#6e6a60"), U.clamp((n1 - 0.5f) * 1.2f, 0f, 0.5f)); st = mix(st, c("#a09076"), n2 * 0.25f);
                cc = mix(st, c("#4a463f"), gap); h = U.lerp(0.5f + 0.35f * U.smooth(0f, 0.5f, Math.min(Math.min(cu, 1f - cu), Math.min(cv, 1f - cv))) + 0.1f * n2, 0.05f, gap); r = U.lerp(0.9f, 1f, gap);
            } else if (p.equals("ladrillo")) {
                int rows = 8; float rh = 1f / rows; int row = (int) (v / rh); float bw = rh * 2.2f; float off = (row % 2 == 0) ? 0f : bw * 0.5f;
                float uu = (u + off) / bw; int cols = Math.round(1f / bw); float cu = uu - (float) Math.floor(uu); float cv = (v / rh) - row;
                float edge = Math.min(Math.min(cu, 1f - cu) * bw / rh, Math.min(cv, 1f - cv)); // distancia al borde en alto de ladrillo
                float mortar = 1f - U.smooth(0.035f, 0.07f, edge);
                int bid = (int) Math.floor(uu) + row * 31;
                float vr = U.hash01(bid, row, seed);
                float n1 = U.pfbm(u * 16, v * 16, 16, 4, seed);
                float[] brick = mix(c("#8e3f2c"), c("#b85c3a"), vr); brick = mix(brick, c("#6a2e22"), U.clamp((n1 - 0.5f) * 1.4f, 0f, 0.6f));
                float[] mort = mix(c("#9a958c"), c("#b8b3a8"), n1);
                cc = mix(brick, mort, mortar); h = U.lerp(0.55f + 0.3f * n1, 0.12f, mortar); r = U.lerp(0.78f, 0.95f, mortar); m = 0f;
            } else if (p.equals("adoquin")) {
                float[] vo = voronoi(u, v, 7, seed); float e = vo[1] - vo[0]; float gap = 1f - U.smooth(0.02f, 0.10f, e);
                float n1 = U.pfbm(u * 24, v * 24, 24, 3, seed + 3);
                float[] st = mix(c("#6d6a66"), c("#a29d94"), vo[2]); st = mix(st, c("#4e4c49"), U.clamp((n1 - 0.55f) * 1.2f, 0f, 0.5f));
                cc = mix(st, c("#2f2d2b"), gap); h = U.lerp(0.5f + 0.4f * U.smooth(0f, 0.45f, vo[0] < 0.5f ? 0.5f - vo[0] : 0f) + 0.1f * n1, 0.05f, gap); r = U.lerp(0.82f, 1f, gap);
            } else if (p.equals("grava")) {
                float[] vo = voronoi(u, v, 22, seed); float e = vo[1] - vo[0]; float gap = 1f - U.smooth(0.01f, 0.07f, e);
                float[] st = mix(c("#7a746c"), c("#b3aa9c"), vo[2]); st = mix(st, c("#5a4f45"), U.hash01((int) (vo[2] * 1000), 3, seed) * 0.5f);
                cc = mix(st, c("#2a2623"), gap); h = U.lerp(0.4f + 0.5f * (1f - vo[0]), 0.05f, gap); r = 0.9f;
            } else if (p.equals("madera")) {
                int planks = 4; float pw = 1f / planks; int pi = (int) (u / pw); float pu = (u / pw) - pi;
                float warp = U.pfbm(u * 6, v * 2, 6, 3, seed + pi) * 1.0f;
                float rings = (float) Math.sin((pu * 9f + warp * 7f + pi * 3f) * 3.1416f * 2f) * 0.5f + 0.5f;
                float fine = U.pfbm(u * 8, v * 96, 96, 3, seed + 11);
                float gap = 1f - U.smooth(0.012f, 0.03f, Math.min(pu, 1f - pu));
                float[] w = ramp(U.clamp(rings * 0.55f + fine * 0.5f, 0f, 1f), new float[][]{c("#5a3a22"), c("#7a4f2e"), c("#9a6a40"), c("#6a4426")});
                float tone = U.hash01(pi, 9, seed); w = mix(w, new float[]{w[0] * 0.8f, w[1] * 0.8f, w[2] * 0.8f}, tone * 0.5f);
                cc = mix(w, c("#241810"), gap); h = U.lerp(0.5f + 0.25f * fine - 0.1f * rings, 0.05f, gap); r = 0.55f + 0.2f * fine;
            } else if (p.equals("hierba")) {
                float n1 = U.pfbm(u * 8, v * 8, 8, 5, seed); float bl = U.pnoise(u * 160, v * 160, 160, seed + 4);
                float[] g = ramp(U.clamp(n1 * 0.7f + bl * 0.45f, 0f, 1f), new float[][]{c("#233d14"), c("#3b6a1f"), c("#5f8f2c"), c("#85ad3f")});
                cc = g; h = 0.4f + 0.45f * bl + 0.15f * n1; r = 0.92f;
            } else if (p.equals("tierra")) {
                float n1 = U.pfbm(u * 8, v * 8, 8, 5, seed); float[] vo = voronoi(u, v, 30, seed + 2);
                float peb = 1f - U.smooth(0.05f, 0.22f, vo[0]);
                float[] soil = ramp(n1, new float[][]{c("#3a2a1c"), c("#5a4128"), c("#7a5a38")});
                cc = mix(soil, mix(c("#6c6458"), c("#8a8070"), vo[2]), peb * 0.7f); h = 0.35f + 0.35f * n1 + 0.3f * peb; r = 0.95f;
            } else if (p.equals("arena")) {
                float n1 = U.pfbm(u * 6, v * 6, 6, 4, seed); float rip = (float) Math.sin((v * 14f + n1 * 4f) * 6.2832f) * 0.5f + 0.5f; float fine = U.pnoise(u * 220, v * 220, 220, seed + 6);
                float[] sd = ramp(U.clamp(n1 * 0.6f + fine * 0.35f, 0f, 1f), new float[][]{c("#bfa56e"), c("#d8c088"), c("#ead7a2")});
                cc = sd; h = 0.5f + 0.25f * rip + 0.15f * fine; r = 0.96f;
            } else if (p.equals("nieve")) {
                float n1 = U.pfbm(u * 10, v * 10, 10, 5, seed); float sp = U.pnoise(u * 240, v * 240, 240, seed + 8);
                float[] sn = mix(c("#e9eef6"), c("#ffffff"), n1); sn = mix(sn, c("#c9d6ea"), U.clamp((0.45f - n1) * 1.5f, 0f, 0.5f));
                float spark = sp > 0.93f ? 1.15f : 1f; cc = new float[]{Math.min(1f, sn[0] * spark), Math.min(1f, sn[1] * spark), Math.min(1f, sn[2] * spark)};
                h = 0.5f + 0.3f * n1; r = 0.65f;
            } else if (p.equals("musgo")) {
                float n1 = U.pfbm(u * 14, v * 14, 14, 5, seed); float fz = U.pnoise(u * 180, v * 180, 180, seed + 5);
                float[] g = ramp(U.clamp(n1 * 0.7f + fz * 0.5f, 0f, 1f), new float[][]{c("#1c2c10"), c("#2f4a18"), c("#4d7226"), c("#6a8f34")});
                cc = g; h = 0.35f + 0.4f * n1 + 0.25f * fz; r = 1f;
            } else if (p.equals("concreto")) {
                float n1 = U.pfbm(u * 8, v * 8, 8, 5, seed); float fz = U.pnoise(u * 200, v * 200, 200, seed + 2); float pit = fz > 0.9f ? 0.55f : 1f;
                float g = U.lerp(0.42f, 0.62f, n1) * pit; cc = new float[]{g, g * 0.99f, g * 0.97f}; h = 0.5f + 0.2f * n1 - (pit < 1f ? 0.25f : 0f); r = 0.85f;
            } else if (p.equals("metal_oxidado")) {
                float n1 = U.pfbm(u * 6, v * 6, 6, 6, seed); float n2 = U.pfbm(u * 20, v * 20, 20, 4, seed + 9);
                float rust = U.smooth(0.42f, 0.62f, n1 + (n2 - 0.5f) * 0.3f);
                float[] metalc = mix(c("#8a8d92"), c("#b4b7bc"), n2); float[] rustc = ramp(n2, new float[][]{c("#5a2a14"), c("#8a4420"), c("#b4602a")});
                cc = mix(metalc, rustc, rust); h = 0.5f + 0.3f * rust * n2; r = U.lerp(0.35f, 0.9f, rust); m = 1f - rust;
            } else if (p.equals("marmol")) {
                float n1 = U.pfbm(u * 4, v * 4, 4, 5, seed); float vein = (float) Math.abs(Math.sin((u * 5f + v * 3f + n1 * 6f) * 3.1416f)); vein = 1f - U.smooth(0f, 0.12f, vein);
                float[] mb = mix(c("#f1efea"), c("#d9d6cf"), n1); cc = mix(mb, c("#6e6a66"), vein * 0.7f); h = 0.5f + 0.05f * n1; r = 0.22f;
            } else { // roca
                float n1 = U.pfbm(u * 6, v * 6, 6, 6, seed); float rid = 1f - Math.abs(2f * U.pfbm(u * 4, v * 4, 4, 5, seed + 3) - 1f);
                float n2 = U.pfbm(u * 24, v * 24, 24, 4, seed + 7);
                float t = U.clamp(n1 * 0.55f + rid * 0.45f, 0f, 1f);
                cc = ramp(t, new float[][]{c("#3d3935"), c("#6b655d"), c("#8d867b"), c("#a39c90")});
                float vein = (float) Math.abs(Math.sin((u * 3f + v * 2f + n1 * 5f) * 3.1416f)); if (vein < 0.06f) cc = mix(cc, c("#c8c2b6"), 0.4f);
                cc = mix(cc, c("#2a2623"), U.clamp((0.4f - n2) * 1.2f, 0f, 0.5f));
                h = 0.2f + 0.6f * t + 0.2f * n2; r = 0.88f;
            }
            H[i] = U.clamp(h, 0f, 1f); col[i] = cc; rough[i] = r; metal[i] = m;
        }
        // fuerza de normal por preset
        if (p.equals("punto_acanalado")) nstr = 3.2f; else if (p.startsWith("piel_")) nstr = 0.9f; else if (p.equals("floral_azul")) nstr = 1.2f;
        else if (p.equals("ladrillo") || p.equals("adoquin") || p.equals("grava")) nstr = 6f; else if (p.equals("roca")) nstr = 5f; else if (p.equals("madera")) nstr = 2.5f;
        else if (p.equals("marmol")) nstr = 0.5f; else if (p.equals("nieve")) nstr = 1.2f; else nstr = 3f;
        Set s = new Set(); s.size = S; s.key = "p:" + p + ":" + S + ":" + seed;
        s.albedo = ByteBuffer.allocateDirect(S * S * 4).order(ByteOrder.nativeOrder());
        s.normal = ByteBuffer.allocateDirect(S * S * 4).order(ByteOrder.nativeOrder());
        s.orm = ByteBuffer.allocateDirect(S * S * 4).order(ByteOrder.nativeOrder());
        // AO a partir de la altura (cavidades oscuras)
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            int i = y * S + x;
            float hl = H[y * S + (x + S - 1) % S], hr = H[y * S + (x + 1) % S], hu = H[((y + S - 1) % S) * S + x], hd = H[((y + 1) % S) * S + x];
            float dx = (hr - hl) * 0.5f * nstr, dy = (hd - hu) * 0.5f * nstr;
            float[] nn = U.norm3(-dx * S / 64f, -dy * S / 64f, 1f);
            float avg = (hl + hr + hu + hd) * 0.25f; float ao = U.clamp(0.75f + (H[i] - avg) * 3f + 0.25f * H[i], 0.35f, 1f);
            s.albedo.put((byte) Math.round(col[i][0] * 255)).put((byte) Math.round(col[i][1] * 255)).put((byte) Math.round(col[i][2] * 255)).put((byte) Math.round(H[i] * 255));
            s.normal.put((byte) Math.round((nn[0] * 0.5f + 0.5f) * 255)).put((byte) Math.round((nn[1] * 0.5f + 0.5f) * 255)).put((byte) Math.round((nn[2] * 0.5f + 0.5f) * 255)).put((byte) 255);
            s.orm.put((byte) Math.round(ao * 255)).put((byte) Math.round(U.clamp(rough[i], 0.04f, 1f) * 255)).put((byte) Math.round(U.clamp(metal[i], 0f, 1f) * 255)).put((byte) 255);
        }
        s.albedo.rewind(); s.normal.rewind(); s.orm.rewind();
        return s;
    }

    /** Textura plana 1x1 para capas no usadas. */
    public static Set flat(String key, float[] srgb, float rough, float metal) {
        Set s = new Set(); s.size = 4; s.key = key;
        s.albedo = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()); s.normal = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()); s.orm = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder());
        for (int i = 0; i < 16; i++) {
            s.albedo.put((byte) Math.round(srgb[0] * 255)).put((byte) Math.round(srgb[1] * 255)).put((byte) Math.round(srgb[2] * 255)).put((byte) 128);
            s.normal.put((byte) 128).put((byte) 128).put((byte) 255).put((byte) 255);
            s.orm.put((byte) 255).put((byte) Math.round(rough * 255)).put((byte) Math.round(metal * 255)).put((byte) 255);
        }
        s.albedo.rewind(); s.normal.rewind(); s.orm.rewind();
        return s;
    }

    // ---------- carga desde archivo / base64 ----------
    public static Bitmap decode(String path, String b64) throws Exception {
        Bitmap b = null;
        if (b64 != null) {
            String d = b64; int k = d.indexOf(','); if (d.startsWith("data:") && k > 0) d = d.substring(k + 1);
            byte[] raw = android.util.Base64.decode(d, android.util.Base64.DEFAULT);
            b = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (b == null) throw new Exception("base64 no es una imagen válida");
        } else if (path != null) {
            File f = new File(path);
            if (!f.exists()) throw new Exception("No existe el archivo: " + path);
            b = BitmapFactory.decodeFile(path);
            if (b == null) throw new Exception("No se pudo decodificar la imagen: " + path);
        }
        return b;
    }
    private static int[] pixels(Bitmap src, int size) {
        Bitmap b = src;
        if (b.getWidth() != size || b.getHeight() != size) b = Bitmap.createScaledBitmap(src, size, size, true);
        int[] px = new int[size * size]; b.getPixels(px, 0, size, 0, 0, size, size);
        return px;
    }
    /** Compone un Set desde mapas sueltos (cualquiera puede ser null). */
    public static Set fromMaps(String key, Bitmap albedo, Bitmap normal, Bitmap rough, Bitmap metal, Bitmap ao, Bitmap height, boolean flipGreen, float defRough, float defMetal) {
        int size = 512; Bitmap ref = albedo != null ? albedo : (normal != null ? normal : (rough != null ? rough : (metal != null ? metal : (height != null ? height : ao))));
        if (ref != null) { int m = Math.max(ref.getWidth(), ref.getHeight()); size = m >= 1024 ? 1024 : (m >= 512 ? 512 : (m >= 256 ? 256 : 128)); }
        int[] a = albedo != null ? pixels(albedo, size) : null, n = normal != null ? pixels(normal, size) : null, r = rough != null ? pixels(rough, size) : null,
            m = metal != null ? pixels(metal, size) : null, o = ao != null ? pixels(ao, size) : null, hh = height != null ? pixels(height, size) : null;
        Set s = new Set(); s.size = size; s.key = key;
        s.albedo = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder()); s.normal = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder()); s.orm = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder());
        for (int i = 0; i < size * size; i++) {
            int hv = hh != null ? ((hh[i] >> 8) & 255) : 128;
            if (a != null) { int p = a[i]; s.albedo.put((byte) ((p >> 16) & 255)).put((byte) ((p >> 8) & 255)).put((byte) (p & 255)).put((byte) hv); }
            else s.albedo.put((byte) 200).put((byte) 200).put((byte) 200).put((byte) hv);
            if (n == null && hh != null) { int x = i % size, y = i / size; float hl = ((hh[y * size + (x + size - 1) % size] >> 8) & 255) / 255f, hr = ((hh[y * size + (x + 1) % size] >> 8) & 255) / 255f, hu = ((hh[((y + size - 1) % size) * size + x] >> 8) & 255) / 255f, hd = ((hh[((y + 1) % size) * size + x] >> 8) & 255) / 255f;
                float[] nn = U.norm3(-(hr - hl) * 3f * size / 256f, -(hd - hu) * 3f * size / 256f, 1f); s.normal.put((byte) Math.round((nn[0] * 0.5f + 0.5f) * 255)).put((byte) Math.round((nn[1] * 0.5f + 0.5f) * 255)).put((byte) Math.round((nn[2] * 0.5f + 0.5f) * 255)).put((byte) 255); }
            else if (n != null) { int p = n[i]; int g = (p >> 8) & 255; if (flipGreen) g = 255 - g; s.normal.put((byte) ((p >> 16) & 255)).put((byte) g).put((byte) (p & 255)).put((byte) 255); }
            else s.normal.put((byte) 128).put((byte) 128).put((byte) 255).put((byte) 255);
            int ov = o != null ? ((o[i] >> 8) & 255) : 255; int rv = r != null ? ((r[i] >> 8) & 255) : Math.round(defRough * 255); int mv = m != null ? ((m[i] >> 8) & 255) : Math.round(defMetal * 255);
            s.orm.put((byte) ov).put((byte) rv).put((byte) mv).put((byte) 255);
        }
        s.albedo.rewind(); s.normal.rewind(); s.orm.rewind();
        return s;
    }
}
