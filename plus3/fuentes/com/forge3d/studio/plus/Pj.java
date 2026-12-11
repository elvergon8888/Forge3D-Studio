package com.forge3d.studio.plus;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** Personaje humano procedural: parametros, esqueleto con pose y cuerpo por campo de distancia (SDF). */
public final class Pj {
    private Pj() {}

    public static final class Spec {
        public float H = 1.70f, u = 1f;
        // morfologia (multiplicadores; 1 = media). Sin limites duros salvo cordura numerica.
        public float busto = 1f, bustoProy = 1f, bustoSep = 1f, bustoAlt = 0f, bustoCaida = 0f, cintura = 1f, caderas = 1f, gluteos = 1f, muslos = 1f, pantorrillas = 1f, vientre = 1f,
            hombros = 1f, brazos = 1f, cuello = 1f, torso = 1f, piernas = 1f, cabeza = 1f, espalda = 1f;
        public float heel = 0.11f;                 // altura de tacon (m); 0 = plano
        public float[] arm = {90f, 0f, 8f, 25f, 90f, 0f, 8f, 25f}; // [izq elev,adelante,codo,muneca, der ...]
        public float[] leg = {0f, 3f, 0f, 0f, 3f, 0f};            // [izq adelante,lateral,rodilla, der ...]
        public float headYaw = 0f, headPitch = 0f; public int hand = 0; // 0 caida,1 abierta,2 puno
        public static Spec from(JSONObject a) {
            Spec s = new Spec(); if (a == null) return s;
            s.H = U.clamp(U.num(a, 1.70f, "altura"), 0.5f, 4.0f); s.u = s.H / 1.70f;
            JSONObject c = U.obj(a, "cuerpo"); if (c != null) {
                s.busto = U.clamp(U.num(c, 1f, "busto"), 0.15f, 14f); s.bustoProy = U.clamp(U.num(c, 1f, "busto_proyeccion"), 0.2f, 4f); s.bustoSep = U.clamp(U.num(c, 1f, "busto_separacion"), 0f, 5f);
                s.bustoAlt = U.clamp(U.num(c, 0f, "busto_altura"), -0.4f, 0.4f); s.bustoCaida = U.clamp(U.num(c, 0f, "busto_caida"), -1f, 2f);
                s.cintura = U.clamp(U.num(c, 1f, "cintura"), 0.4f, 3f); s.caderas = U.clamp(U.num(c, 1f, "caderas"), 0.4f, 7f); s.gluteos = U.clamp(U.num(c, 1f, "gluteos"), 0.3f, 8f);
                s.muslos = U.clamp(U.num(c, 1f, "muslos"), 0.4f, 4f); s.pantorrillas = U.clamp(U.num(c, 1f, "pantorrillas"), 0.4f, 3f); s.vientre = U.clamp(U.num(c, 1f, "vientre"), 0.4f, 3f);
                s.hombros = U.clamp(U.num(c, 1f, "hombros"), 0.5f, 2f); s.brazos = U.clamp(U.num(c, 1f, "brazos"), 0.4f, 3f); s.cuello = U.clamp(U.num(c, 1f, "cuello"), 0.5f, 2f);
                s.torso = U.clamp(U.num(c, 1f, "torso"), 0.6f, 1.6f); s.piernas = U.clamp(U.num(c, 1f, "piernas"), 0.6f, 1.6f); s.cabeza = U.clamp(U.num(c, 1f, "cabeza"), 0.6f, 1.6f); s.espalda = U.clamp(U.num(c, 1f, "espalda"), 0.5f, 3f);
            }
            s.heel = U.clamp(U.num(a, 0.11f, "tacon_alto"), 0f, 0.3f);
            JSONObject cz = U.obj(a, "calzado"); if (cz != null && U.has(cz, "altura_tacon")) s.heel = U.clamp(U.num(cz, 0.11f, "altura_tacon"), 0f, 0.3f);
            if (cz != null && U.strOr(cz, "", "tipo").equals("descalzo")) s.heel = 0f;
            JSONObject p = U.obj(a, "pose"); if (p != null) {
                String pr = U.strOr(p, "t", "preset");
                if (pr.equals("a")) { s.arm = new float[]{40f, 0f, 5f, 10f, 40f, 0f, 5f, 10f}; }
                else if (pr.equals("reposo")) { s.arm = new float[]{82f, 0f, 14f, 10f, 82f, 0f, 14f, 10f}; }
                else if (pr.equals("manos_cadera")) { s.arm = new float[]{55f, -25f, 95f, 0f, 55f, -25f, 95f, 0f}; }
                else if (pr.equals("caminar")) { s.arm = new float[]{80f, 25f, 20f, 8f, 80f, -25f, 20f, 8f}; s.leg = new float[]{22f, 3f, 5f, -18f, 3f, 28f}; }
                else if (pr.equals("sentada")) { s.leg = new float[]{88f, 3f, 88f, 88f, 3f, 88f}; s.arm = new float[]{70f, 10f, 40f, 5f, 70f, 10f, 40f, 5f}; }
                JSONObject l = U.obj(p, "brazo_izq", "brazo_izquierdo"), r = U.obj(p, "brazo_der", "brazo_derecho");
                if (l != null) { s.arm[0] = U.num(l, s.arm[0], "elevacion"); s.arm[1] = U.num(l, s.arm[1], "adelante"); s.arm[2] = U.num(l, s.arm[2], "codo"); s.arm[3] = U.num(l, s.arm[3], "muneca"); }
                if (r != null) { s.arm[4] = U.num(r, s.arm[4], "elevacion"); s.arm[5] = U.num(r, s.arm[5], "adelante"); s.arm[6] = U.num(r, s.arm[6], "codo"); s.arm[7] = U.num(r, s.arm[7], "muneca"); }
                JSONObject pl = U.obj(p, "pierna_izq", "pierna_izquierda"), pr2 = U.obj(p, "pierna_der", "pierna_derecha");
                if (pl != null) { s.leg[0] = U.num(pl, s.leg[0], "adelante"); s.leg[1] = U.num(pl, s.leg[1], "lateral"); s.leg[2] = U.num(pl, s.leg[2], "rodilla"); }
                if (pr2 != null) { s.leg[3] = U.num(pr2, s.leg[3], "adelante"); s.leg[4] = U.num(pr2, s.leg[4], "lateral"); s.leg[5] = U.num(pr2, s.leg[5], "rodilla"); }
                JSONObject h = U.obj(p, "cabeza"); if (h != null) { s.headYaw = U.num(h, 0f, "giro"); s.headPitch = U.num(h, 0f, "inclinacion"); }
                String m = U.strOr(p, "caida", "mano"); s.hand = m.equals("abierta") ? 1 : (m.equals("puno") ? 2 : 0);
            }
            return s;
        }
    }

    // ---------------------------------------------------------------- esqueleto
    public static final class Rig {
        public float[] hipL, hipR, kneeL, kneeR, ankleL, ankleR, ballL, ballR, toeL, toeR, heelL, heelR;
        public float[] shL, shR, elL, elR, wrL, wrR, hdL, hdR;
        public float hipY, neckBase, neckTop, headC, shoulderY, bustY, ribY, waistY, pelvisY;
        public float[][][] fingers = new float[2][5][]; // [lado][dedo] punta
        public float[][][] fingerBase = new float[2][5][];
    }
    static float[] nrm(float x, float y, float z) { return MB.nrm(new float[]{x, y, z}); }
    static float[] add(float[] a, float[] b, float k) { return new float[]{a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k}; }

    static float[] armDir(float side, float elev, float fwd) {
        float e = (float) Math.toRadians(elev), f = (float) Math.toRadians(fwd);
        return nrm(side * (float) (Math.cos(e) * Math.cos(f)), -(float) Math.sin(e), (float) (Math.cos(e) * Math.sin(f)));
    }
    static float[] bend(float[] d, float deg, float[] pref) {
        float[] ax = pref; float dd = MB.dot(ax, d); float[] perp = {ax[0] - d[0] * dd, ax[1] - d[1] * dd, ax[2] - d[2] * dd}; float l = (float) Math.sqrt(MB.dot(perp, perp));
        if (l < 1e-4f) perp = new float[]{0, 1, 0}; else perp = new float[]{perp[0] / l, perp[1] / l, perp[2] / l};
        float c = (float) Math.cos(Math.toRadians(deg)), s = (float) Math.sin(Math.toRadians(deg)); return nrm(d[0] * c + perp[0] * s, d[1] * c + perp[1] * s, d[2] * c + perp[2] * s);
    }

    public static Rig rig(Spec s) {
        Rig r = new Rig(); float u = s.u; float L1 = 0.425f * u * s.piernas, L2 = 0.405f * u * s.piernas; float ankleH = s.heel + 0.047f * u; float hipW = 0.082f * u * (0.85f + 0.15f * s.caderas);
        float[][] hips = new float[2][], knees = new float[2][], ankles = new float[2][], balls = new float[2][], toes = new float[2][], heels = new float[2][];
        float[] straight = null; float minY = 1e9f;
        for (int sd = 0; sd < 2; sd++) {
            float side = sd == 0 ? 1f : -1f; float f = s.leg[sd * 3], lat = s.leg[sd * 3 + 1], kn = s.leg[sd * 3 + 2];
            float[] thigh = nrm(side * (float) Math.sin(Math.toRadians(lat)) * 1f, -(float) Math.cos(Math.toRadians(f)), (float) Math.sin(Math.toRadians(f)));
            float[] shin = bend(thigh, kn, new float[]{0, 0, -1}); float[] hip = {side * hipW, 0f, 0f}; float[] knee = add(hip, thigh, L1), ank = add(knee, shin, L2);
            float footLen = 0.165f * u; float pitch = (float) Math.asin(U.clamp((s.heel * 0.92f) / footLen, 0f, 0.95f)); float[] fd = nrm(0f, -(float) Math.sin(pitch), (float) Math.cos(pitch));
            // pie sigue a la tibia en poses dobladas
            if (Math.abs(kn) > 1f || Math.abs(f) > 1f) { float[] sh = shin; float tilt = (float) Math.asin(U.clamp(-sh[2], -1f, 1f)); fd = nrm(0f, -(float) Math.sin(pitch), (float) Math.cos(pitch)); fd = bend(fd, (float) Math.toDegrees(-Math.asin(U.clamp(sh[2], -1f, 1f))) * 0f, new float[]{0, 1, 0}); }
            float[] ball = add(ank, fd, footLen), toe = add(ank, fd, footLen * 1.38f); toe[0] += side * 0.004f * u; ball[0] += side * 0.003f * u; float[] heel = {ank[0], ank[1] - 0.045f * u, ank[2] - 0.04f * u};
            hips[sd] = hip; knees[sd] = knee; ankles[sd] = ank; balls[sd] = ball; toes[sd] = toe; heels[sd] = heel;
            minY = Math.min(minY, Math.min(toe[1] - 0.012f * u, Math.min(heel[1] - 0.012f * u, ball[1] - 0.015f * u)));
        }
        float dy = -minY; // apoyar sobre y=0
        for (int sd = 0; sd < 2; sd++) { for (float[][] arr : new float[][][]{hips, knees, ankles, balls, toes, heels}) arr[sd][1] += dy; }
        r.hipL = hips[0]; r.hipR = hips[1]; r.kneeL = knees[0]; r.kneeR = knees[1]; r.ankleL = ankles[0]; r.ankleR = ankles[1]; r.ballL = balls[0]; r.ballR = balls[1]; r.toeL = toes[0]; r.toeR = toes[1]; r.heelL = heels[0]; r.heelR = heels[1];
        r.hipY = (hips[0][1] + hips[1][1]) / 2f; float hy = r.hipY; float T = s.torso;
        r.pelvisY = hy + 0.03f * u; r.waistY = hy + 0.17f * u * T; r.ribY = hy + 0.35f * u * T; r.bustY = hy + 0.33f * u * T; r.shoulderY = hy + 0.52f * u * T; r.neckBase = hy + 0.55f * u * T; r.neckTop = hy + 0.625f * u * T; r.headC = hy + 0.715f * u * T + 0.012f * u;
        float shW = 0.185f * u * s.hombros;
        for (int sd = 0; sd < 2; sd++) {
            float side = sd == 0 ? 1f : -1f; float elev = s.arm[sd * 4], fwd = s.arm[sd * 4 + 1], codo = s.arm[sd * 4 + 2], mun = s.arm[sd * 4 + 3];
            float[] sh = {side * shW, r.shoulderY, -0.004f * u}; float[] ud = armDir(side, elev, fwd); float[] el = add(sh, ud, 0.295f * u * (0.5f + 0.5f * T));
            float[] fdir = bend(ud, codo, new float[]{0, 0, 1}); float[] wr = add(el, fdir, 0.265f * u); float[] hd = bend(fdir, mun, new float[]{0, -1, 0});
            float[] hend = add(wr, hd, 0.095f * u);
            if (sd == 0) { r.shL = sh; r.elL = el; r.wrL = wr; r.hdL = hend; } else { r.shR = sh; r.elR = el; r.wrR = wr; r.hdR = hend; }
            // dedos: pulgar + 4
            float[] side3 = nrm(0f, 0f, 1f); float[] across = MB.cross(hd, new float[]{0, 0, 1}); if (MB.dot(across, across) < 1e-4f) across = new float[]{1, 0, 0}; across = MB.nrm(across); float[] pal = MB.nrm(MB.cross(across, hd));
            for (int fi = 0; fi < 5; fi++) {
                float off = (fi - 2f) * 0.0105f * u; float len = (fi == 0 ? 0.045f : (fi == 3 ? 0.062f : (fi == 4 ? 0.048f : 0.068f))) * u * (fi == 0 ? 1f : 1f); float curl = s.hand == 0 ? 25f : (s.hand == 1 ? 6f : 80f);
                float[] fb = add(add(wr, hd, 0.088f * u), across, off); float[] fdr = fi == 0 ? MB.nrm(new float[]{hd[0] * 0.6f + across[0] * 0.6f * (fi - 2) * 0f - across[0] * 0.5f, hd[1] * 0.6f + 0.1f, hd[2] * 0.6f - across[2] * 0.5f}) : bend(hd, curl, new float[]{0, -1, 0});
                if (fi == 0) { fb = add(add(wr, hd, 0.05f * u), across, -0.022f * u); fdr = bend(hd, curl * 0.4f, new float[]{0, -1, 0}); }
                float[] tip = add(fb, fdr, len); r.fingerBase[sd][fi] = fb; r.fingers[sd][fi] = tip;
            }
        }
        // desplazar torso a la altura de cadera: todas las articulaciones del brazo se calcularon con shoulderY absoluto
        return r;
    }

    // ---------------------------------------------------------------- cuerpo (SDF)
    static final class Prim { int type; float[] p = new float[8]; float k; float cx, cy, cz, br; }
    public static final class Body extends Sdf.Fn {
        final List<Prim> prims = new ArrayList<Prim>(); public float[] bmin = {1e9f, 1e9f, 1e9f}, bmax = {-1e9f, -1e9f, -1e9f};
        final Spec s; final Rig r;
        void ell(float cx, float cy, float cz, float rx, float ry, float rz, float k) { Prim q = new Prim(); q.type = 0; q.p = new float[]{cx, cy, cz, rx, ry, rz}; q.k = k; q.cx = cx; q.cy = cy; q.cz = cz; q.br = Math.max(rx, Math.max(ry, rz)); add(q); }
        void cone(float[] a, float[] b, float ra, float rb, float k) { Prim q = new Prim(); q.type = 1; q.p = new float[]{a[0], a[1], a[2], b[0], b[1], b[2], ra, rb}; q.k = k; q.cx = (a[0] + b[0]) / 2; q.cy = (a[1] + b[1]) / 2; q.cz = (a[2] + b[2]) / 2;
            float dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2]; q.br = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / 2f + Math.max(ra, rb); add(q); }
        void add(Prim q) { prims.add(q); for (int i = 0; i < 3; i++) { float c = i == 0 ? q.cx : (i == 1 ? q.cy : q.cz); bmin[i] = Math.min(bmin[i], c - q.br - 0.05f); bmax[i] = Math.max(bmax[i], c + q.br + 0.05f); } }

        public Body(Spec s, Rig r) {
            this.s = s; this.r = r; float u = s.u; float hy = r.hipY; float kc = 0.05f * u, kb = 0.04f * u, kl = 0.03f * u;
            // pelvis / caderas / gluteos
            float hipRx = 0.105f * u * s.caderas; ell(0, r.pelvisY, -0.004f * u, hipRx, 0.115f * u, 0.095f * u * Math.max(1f, 0.7f + 0.3f * s.gluteos), kc);
            for (int sd = -1; sd <= 1; sd += 2) {
                ell(sd * 0.062f * u * s.caderas, hy - 0.025f * u, -0.075f * u * (0.7f + 0.3f * s.gluteos), 0.095f * u * (0.5f + 0.5f * s.caderas), 0.105f * u * (0.6f + 0.4f * s.gluteos), 0.095f * u * s.gluteos, kc);
                ell(sd * 0.085f * u * s.caderas, hy - 0.01f * u, 0.0f, 0.10f * u * (0.45f + 0.55f * s.caderas), 0.12f * u, 0.09f * u, kc);
            }
            // cintura, vientre, costillas, espalda
            ell(0, r.waistY, 0.004f * u, 0.098f * u * s.cintura, 0.11f * u, 0.098f * u * s.vientre, kc);
            ell(0, r.ribY, -0.004f * u, 0.135f * u * s.espalda, 0.17f * u * s.torso, 0.108f * u, kc);
            ell(0, r.shoulderY - 0.035f * u, -0.01f * u, 0.155f * u * s.hombros, 0.07f * u, 0.085f * u, kc);
            // busto
            float R = 0.056f * u * s.busto; float bx = 0.07f * u * s.bustoSep + R * 0.42f; float by = r.bustY + s.bustoAlt - s.bustoCaida * R * 0.4f - R * 0.1f; float bz = 0.07f * u + R * 0.5f * s.bustoProy;
            for (int sd = -1; sd <= 1; sd += 2) ell(sd * bx, by - s.bustoCaida * R * 0.1f, bz, R * Math.max(0.5f, 1.1f - 0.16f * s.bustoCaida), R * (0.84f + 0.34f * s.bustoCaida), R * 0.98f * s.bustoProy, kb);
            // cuello y cabeza
            float[] nb = {0, r.neckBase, -0.004f * u}, nt = {0, r.neckTop, 0.008f * u}; cone(nb, nt, 0.052f * u * s.cuello, 0.045f * u * s.cuello, kl);
            float hc = r.headC, hs = s.cabeza; ell(0, hc, 0.012f * u, 0.088f * u * hs, 0.116f * u * hs, 0.1f * u * hs, 0.02f * u); ell(0, hc - 0.062f * u * hs, 0.034f * u, 0.066f * u * hs, 0.058f * u * hs, 0.07f * u * hs, 0.03f * u);
            ell(0, hc - 0.082f * u * hs, 0.052f * u, 0.028f * u * hs, 0.022f * u * hs, 0.026f * u * hs, 0.02f * u);
            // clavicula/hombro y brazos
            for (int sd = 0; sd < 2; sd++) {
                float side = sd == 0 ? 1f : -1f; float[] sh = sd == 0 ? r.shL : r.shR, el = sd == 0 ? r.elL : r.elR, wr = sd == 0 ? r.wrL : r.wrR, hd = sd == 0 ? r.hdL : r.hdR;
                cone(new float[]{side * 0.03f * u, r.neckBase - 0.012f * u, 0.0f}, sh, 0.03f * u, 0.044f * u * s.brazos, kl);
                ell(sh[0], sh[1], sh[2], 0.052f * u * s.brazos, 0.052f * u * s.brazos, 0.052f * u * s.brazos, kl);
                cone(sh, el, 0.046f * u * s.brazos, 0.036f * u * s.brazos, kl); cone(el, wr, 0.036f * u * s.brazos, 0.024f * u * s.brazos, kl);
                cone(wr, Pj.add(wr, MB.nrm(new float[]{hd[0] - wr[0], hd[1] - wr[1], hd[2] - wr[2]}), 0.085f * u), 0.024f * u, 0.022f * u, 0.012f * u);
                for (int fi = 0; fi < 5; fi++) { float[] fb = r.fingerBase[sd][fi], ft = r.fingers[sd][fi]; cone(fb, ft, fi == 0 ? 0.0105f * u : 0.0088f * u, 0.0068f * u, 0.004f * u); }
            }
            // piernas
            for (int sd = 0; sd < 2; sd++) {
                float[] hp = sd == 0 ? r.hipL : r.hipR, kn = sd == 0 ? r.kneeL : r.kneeR, an = sd == 0 ? r.ankleL : r.ankleR, ba = sd == 0 ? r.ballL : r.ballR, to = sd == 0 ? r.toeL : r.toeR;
                cone(new float[]{hp[0], hp[1] - 0.02f * u, hp[2]}, kn, 0.092f * u * s.muslos * (0.8f + 0.2f * s.caderas), 0.054f * u * s.muslos, kb);
                cone(kn, an, 0.054f * u * s.pantorrillas, 0.030f * u * s.pantorrillas, kl);
                float[] cm = {kn[0] * 0.65f + an[0] * 0.35f, kn[1] * 0.65f + an[1] * 0.35f, kn[2] * 0.65f + an[2] * 0.35f - 0.012f * u}; ell(cm[0], cm[1], cm[2], 0.05f * u * s.pantorrillas, 0.095f * u, 0.052f * u * s.pantorrillas, kl);
                cone(an, ba, 0.033f * u, 0.026f * u, kl); cone(ba, to, 0.026f * u, 0.014f * u, kl);
                float[] hl = sd == 0 ? r.heelL : r.heelR; ell(hl[0], hl[1] + 0.01f * u, hl[2] + 0.012f * u, 0.028f * u, 0.032f * u, 0.034f * u, kl);
            }
        }
        /** Variante con mezcla ampliada en piernas/caderas: 'cierra' el hueco entre muslos (faldas y vestidos). */
        public float dSkirt(float x, float y, float z) {
            float d = 1e9f; float lim = r.hipY + 0.03f * s.u; float ks = 5f;
            for (int i = 0; i < prims.size(); i++) {
                Prim q = prims.get(i); float kk = q.cy < lim ? q.k * ks : q.k; float dx = x - q.cx, dy = y - q.cy, dz = z - q.cz; float lb = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) - q.br;
                if (lb > d + kk + 0.002f) continue;
                float v = q.type == 0 ? Sdf.ellipsoid(x, y, z, q.p[0], q.p[1], q.p[2], q.p[3], q.p[4], q.p[5]) : Sdf.roundCone(x, y, z, q.p[0], q.p[1], q.p[2], q.p[3], q.p[4], q.p[5], q.p[6], q.p[7]);
                d = i == 0 ? v : Sdf.smin(d, v, kk);
            }
            return d;
        }
        @Override public float d(float x, float y, float z) {
            float d = 1e9f;
            for (int i = 0; i < prims.size(); i++) {
                Prim q = prims.get(i); float dx = x - q.cx, dy = y - q.cy, dz = z - q.cz; float lb = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) - q.br;
                if (lb > d + q.k + 0.002f) continue;
                float v = q.type == 0 ? Sdf.ellipsoid(x, y, z, q.p[0], q.p[1], q.p[2], q.p[3], q.p[4], q.p[5]) : Sdf.roundCone(x, y, z, q.p[0], q.p[1], q.p[2], q.p[3], q.p[4], q.p[5], q.p[6], q.p[7]);
                d = i == 0 ? v : Sdf.smin(d, v, q.k);
            }
            return d;
        }
    }
}
