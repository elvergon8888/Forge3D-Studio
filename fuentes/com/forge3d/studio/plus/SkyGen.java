package com.forge3d.studio.plus;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Parametros de cielo y generacion CPU del cubemap (cielo + irradiancia). */
public final class SkyGen {
    private SkyGen() {}

    public static final String[] PRESETS = {"despejado", "mediodia", "atardecer", "amanecer", "nublado", "crepusculo", "noche", "niebla", "desierto", "tormenta"};

    public static final class Params {
        public String preset = "despejado";
        public float[] zenith, horizon, ground;      // lineal
        public float[] sunColor;                      // lineal
        public float sunAz = 135f, sunEl = 45f;       // grados
        public float sunSize = 2.2f;                  // diametro angular visual (grados)
        public float sunGlow = 0.6f;
        public float sunLight = 1.0f;                 // intensidad relativa (1 = 100000 lux)
        public float clouds = 0.25f, cloudScale = 1.6f;
        public float[] cloudLight, cloudDark;         // lineal
        public float stars = 0f;
        public float iblScale = 1f;
        public int seed = 7;
        public int size = 256;

        public Params copy() {
            Params p = new Params();
            p.preset = preset; p.zenith = zenith.clone(); p.horizon = horizon.clone(); p.ground = ground.clone(); p.sunColor = sunColor.clone();
            p.sunAz = sunAz; p.sunEl = sunEl; p.sunSize = sunSize; p.sunGlow = sunGlow; p.sunLight = sunLight; p.clouds = clouds; p.cloudScale = cloudScale;
            p.cloudLight = cloudLight.clone(); p.cloudDark = cloudDark.clone(); p.stars = stars; p.iblScale = iblScale; p.seed = seed; p.size = size;
            return p;
        }
        public float[] sunDir() {
            double az = Math.toRadians(sunAz), el = Math.toRadians(sunEl);
            return new float[]{(float) (Math.sin(az) * Math.cos(el)), (float) Math.sin(el), (float) (Math.cos(az) * Math.cos(el))};
        }
    }

    private static float[] L(String hex) { return U.toLinear(U.hexToSrgb(hex)); }

    public static Params preset(String name) {
        Params p = new Params();
        String n = name == null ? "despejado" : name.toLowerCase();
        p.preset = n;
        if (n.equals("mediodia")) {
            p.zenith = L("#2a64cc"); p.horizon = L("#a8c8ee"); p.ground = L("#6b6458"); p.sunColor = L("#fff6e6");
            p.sunEl = 72; p.sunAz = 160; p.sunLight = 1.0f; p.clouds = 0.2f; p.cloudLight = L("#ffffff"); p.cloudDark = L("#aab6c8");
        } else if (n.equals("atardecer")) {
            p.zenith = L("#2c4a90"); p.horizon = L("#ff9650"); p.ground = L("#3d3029"); p.sunColor = L("#ffa860");
            p.sunEl = 5; p.sunAz = 250; p.sunLight = 0.55f; p.sunGlow = 1.2f; p.sunSize = 3.2f; p.clouds = 0.4f; p.cloudLight = L("#ffc890"); p.cloudDark = L("#6a4660");
        } else if (n.equals("amanecer")) {
            p.zenith = L("#4a70b4"); p.horizon = L("#ffc8a0"); p.ground = L("#4a423c"); p.sunColor = L("#ffd0a0");
            p.sunEl = 7; p.sunAz = 100; p.sunLight = 0.5f; p.sunGlow = 1.0f; p.sunSize = 3f; p.clouds = 0.35f; p.cloudLight = L("#ffe0c8"); p.cloudDark = L("#8a7088");
        } else if (n.equals("nublado")) {
            p.zenith = L("#8896a6"); p.horizon = L("#c8ced6"); p.ground = L("#5b5e60"); p.sunColor = L("#f0f2f6");
            p.sunEl = 50; p.sunAz = 140; p.sunLight = 0.22f; p.sunGlow = 0f; p.sunSize = 0f; p.clouds = 0.96f; p.cloudLight = L("#d8dce2"); p.cloudDark = L("#7c8590"); p.iblScale = 1.15f;
        } else if (n.equals("tormenta")) {
            p.zenith = L("#4a5260"); p.horizon = L("#7c838e"); p.ground = L("#3a3d40"); p.sunColor = L("#cfd6e0");
            p.sunEl = 40; p.sunAz = 140; p.sunLight = 0.12f; p.sunGlow = 0f; p.sunSize = 0f; p.clouds = 1f; p.cloudScale = 1.2f; p.cloudLight = L("#8c93a0"); p.cloudDark = L("#3c424e"); p.iblScale = 0.8f;
        } else if (n.equals("crepusculo")) {
            p.zenith = L("#121a3c"); p.horizon = L("#b05c70"); p.ground = L("#1c1620"); p.sunColor = L("#ff8060");
            p.sunEl = -2; p.sunAz = 255; p.sunLight = 0.12f; p.sunGlow = 1.4f; p.sunSize = 3f; p.clouds = 0.3f; p.cloudLight = L("#c07080"); p.cloudDark = L("#2a2840"); p.stars = 0.35f; p.iblScale = 0.55f;
        } else if (n.equals("noche")) {
            p.zenith = L("#040810"); p.horizon = L("#101c34"); p.ground = L("#05070a"); p.sunColor = L("#a8bfff");
            p.sunEl = 38; p.sunAz = 200; p.sunLight = 0.025f; p.sunGlow = 0.35f; p.sunSize = 3f; p.clouds = 0.15f; p.cloudLight = L("#2a3550"); p.cloudDark = L("#0a0f1c"); p.stars = 1f; p.iblScale = 0.35f;
        } else if (n.equals("niebla")) {
            p.zenith = L("#b4bcc4"); p.horizon = L("#d6dade"); p.ground = L("#9ea3a8"); p.sunColor = L("#f4f4f4");
            p.sunEl = 35; p.sunAz = 140; p.sunLight = 0.18f; p.sunGlow = 0f; p.sunSize = 0f; p.clouds = 0.5f; p.cloudLight = L("#e0e3e6"); p.cloudDark = L("#a8adb2"); p.iblScale = 1.2f;
        } else if (n.equals("desierto")) {
            p.zenith = L("#3a7ac4"); p.horizon = L("#f0dcb4"); p.ground = L("#c9a574"); p.sunColor = L("#fff0d0");
            p.sunEl = 60; p.sunAz = 150; p.sunLight = 1.0f; p.clouds = 0.08f; p.cloudLight = L("#ffffff"); p.cloudDark = L("#d0c8c0");
        } else {
            p.preset = "despejado";
            p.zenith = L("#3a78d0"); p.horizon = L("#b9d4f0"); p.ground = L("#6b6458"); p.sunColor = L("#fff4e0");
            p.sunEl = 45; p.sunAz = 135; p.sunLight = 1.0f; p.clouds = 0.28f; p.cloudLight = L("#ffffff"); p.cloudDark = L("#a4b0c4");
        }
        return p;
    }

    // convencion de caras identica a la del motor (FilamentHost.envDir)
    public static void faceDir(int face, float u, float v, float[] o) {
        switch (face) {
            case 0: o[0] = 1; o[1] = -v; o[2] = -u; break;
            case 1: o[0] = -1; o[1] = -v; o[2] = u; break;
            case 2: o[0] = u; o[1] = 1; o[2] = v; break;
            case 3: o[0] = u; o[1] = -1; o[2] = -v; break;
            case 4: o[0] = u; o[1] = -v; o[2] = 1; break;
            default: o[0] = -u; o[1] = -v; o[2] = -1; break;
        }
        float l = (float) Math.sqrt(o[0] * o[0] + o[1] * o[1] + o[2] * o[2]);
        o[0] /= l; o[1] /= l; o[2] /= l;
    }

    /** Radiancia lineal del cielo en la direccion d. */
    public static void radiance(Params p, float[] sun, float dx, float dy, float dz, boolean withSun, boolean withClouds, float[] out) {
        float y = dy;
        float t = (float) Math.pow(U.clamp(y, 0f, 1f), 0.5);
        float r, g, b;
        if (y >= 0f) {
            float k = (float) Math.pow(U.clamp(y, 0f, 1f), 0.45);
            r = U.lerp(p.horizon[0], p.zenith[0], k); g = U.lerp(p.horizon[1], p.zenith[1], k); b = U.lerp(p.horizon[2], p.zenith[2], k);
        } else {
            float k = U.smooth(0f, -0.35f, y);
            r = U.lerp(p.horizon[0], p.ground[0], k); g = U.lerp(p.horizon[1], p.ground[1], k); b = U.lerp(p.horizon[2], p.ground[2], k);
        }
        float cosA = dx * sun[0] + dy * sun[1] + dz * sun[2];
        // brillo atmosferico alrededor del sol
        if (p.sunGlow > 0f && cosA > 0f) {
            float w1 = (float) Math.pow(cosA, 6.0) * 0.22f * p.sunGlow;
            float w2 = (float) Math.pow(cosA, 48.0) * 0.55f * p.sunGlow;
            float hor = 1f - U.clamp(Math.abs(y) * 2.2f, 0f, 1f);
            float k = (w1 * (0.4f + 0.6f * hor) + w2);
            r += p.sunColor[0] * k; g += p.sunColor[1] * k; b += p.sunColor[2] * k;
        }
        if (withClouds && p.clouds > 0.01f && y > 0.0f) {
            float px = dx / (y + 0.18f) * p.cloudScale, pz = dz / (y + 0.18f) * p.cloudScale;
            float n = U.fbm(px + 11.3f, pz - 4.7f, 5, p.seed);
            float cov = U.clamp(p.clouds, 0f, 1f);
            float dens = U.smooth(1f - cov * 0.95f - 0.08f, 1f - cov * 0.95f + 0.22f, n) * U.smooth(0.0f, 0.14f, y);
            if (dens > 0.002f) {
                float n2 = U.fbm(px + 11.3f + sun[0] * 0.18f, pz - 4.7f + sun[2] * 0.18f, 5, p.seed);
                float lit = U.clamp(0.62f + (n - n2) * 5f, 0f, 1f);
                float cr = U.lerp(p.cloudDark[0], p.cloudLight[0], lit), cg = U.lerp(p.cloudDark[1], p.cloudLight[1], lit), cb = U.lerp(p.cloudDark[2], p.cloudLight[2], lit);
                float a = U.clamp(dens * (0.55f + 0.5f * cov), 0f, 1f);
                r = U.lerp(r, cr, a); g = U.lerp(g, cg, a); b = U.lerp(b, cb, a);
            }
        }
        if (p.stars > 0.01f && y > -0.02f) {
            float s = (float) Math.sqrt(dx * dx + dz * dz) + 1e-6f;
            int ix = (int) Math.floor(Math.atan2(dz, dx) * 220.0), iy = (int) Math.floor(y * 260.0);
            float h = U.hash01(ix, iy, 991);
            if (h > 0.9965f) {
                float br = (h - 0.9965f) / 0.0035f;
                float vis = p.stars * br * U.smooth(0.0f, 0.25f, y);
                r += vis * 0.9f; g += vis * 0.9f; b += vis;
            }
        }
        if (withSun && p.sunSize > 0.01f && cosA > 0f) {
            double rad = Math.toRadians(p.sunSize * 0.5);
            float c1 = (float) Math.cos(rad * 1.12), c0 = (float) Math.cos(rad * 0.82);
            float disc = U.smooth(c1, c0, cosA);
            if (disc > 0f) {
                float vis = p.sunEl > -1f ? 1f : 0.4f;
                r = U.lerp(r, p.sunColor[0] * 12f, disc * vis); g = U.lerp(g, p.sunColor[1] * 12f, disc * vis); b = U.lerp(b, p.sunColor[2] * 12f, disc * vis);
            }
        }
        out[0] = r; out[1] = g; out[2] = b;
    }

    private static byte enc(float lin) { return (byte) Math.round(U.l2s(lin) * 255f); }

    /** Cubemap RGBA8 (sRGB) de size*size*6. */
    public static ByteBuffer cube(Params p, int size) {
        ByteBuffer bb = ByteBuffer.allocateDirect(size * size * 4 * 6).order(ByteOrder.nativeOrder());
        float[] sun = p.sunDir(); float[] d = new float[3]; float[] c = new float[3];
        for (int f = 0; f < 6; f++) {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    faceDir(f, ((x + 0.5f) / size) * 2f - 1f, ((y + 0.5f) / size) * 2f - 1f, d);
                    radiance(p, sun, d[0], d[1], d[2], true, true, c);
                    bb.put(enc(c[0])); bb.put(enc(c[1])); bb.put(enc(c[2])); bb.put((byte) 255);
                }
            }
        }
        bb.rewind();
        return bb;
    }

    /** Irradiancia (convolucion coseno) en cubemap pequeno, sin sol ni nubes finas. */
    public static ByteBuffer irradiance(Params p, int outSize) {
        final int S = 12; // resolucion de la fuente por cara
        float[] sun = p.sunDir();
        float[] dirs = new float[6 * S * S * 3]; float[] cols = new float[6 * S * S * 3]; float[] w = new float[6 * S * S];
        float[] d = new float[3]; float[] c = new float[3]; int n = 0;
        for (int f = 0; f < 6; f++) for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            float u = ((x + 0.5f) / S) * 2f - 1f, v = ((y + 0.5f) / S) * 2f - 1f;
            faceDir(f, u, v, d);
            radiance(p, sun, d[0], d[1], d[2], false, true, c);
            dirs[n * 3] = d[0]; dirs[n * 3 + 1] = d[1]; dirs[n * 3 + 2] = d[2];
            cols[n * 3] = c[0]; cols[n * 3 + 1] = c[1]; cols[n * 3 + 2] = c[2];
            w[n] = (float) (1.0 / Math.pow(1.0 + u * u + v * v, 1.5)); // angulo solido del texel
            n++;
        }
        ByteBuffer bb = ByteBuffer.allocateDirect(outSize * outSize * 4 * 6).order(ByteOrder.nativeOrder());
        float[] nrm = new float[3];
        for (int f = 0; f < 6; f++) for (int y = 0; y < outSize; y++) for (int x = 0; x < outSize; x++) {
            faceDir(f, ((x + 0.5f) / outSize) * 2f - 1f, ((y + 0.5f) / outSize) * 2f - 1f, nrm);
            float sr = 0, sg = 0, sb = 0, sw = 0;
            for (int i = 0; i < n; i++) {
                float cs = nrm[0] * dirs[i * 3] + nrm[1] * dirs[i * 3 + 1] + nrm[2] * dirs[i * 3 + 2];
                if (cs <= 0f) continue;
                float k = cs * w[i];
                sr += cols[i * 3] * k; sg += cols[i * 3 + 1] * k; sb += cols[i * 3 + 2] * k; sw += k;
            }
            if (sw > 0f) { sr /= sw; sg /= sw; sb /= sw; }
            bb.put(enc(sr)); bb.put(enc(sg)); bb.put(enc(sb)); bb.put((byte) 255);
        }
        bb.rewind();
        return bb;
    }
}
