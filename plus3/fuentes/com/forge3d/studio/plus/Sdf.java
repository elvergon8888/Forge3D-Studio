package com.forge3d.studio.plus;

/** Campos de distancia con signo (SDF) y mezcla suave para modelado organico. Sin lambdas (compatibilidad dex). */
public final class Sdf {
    private Sdf() {}
    public abstract static class Fn { public abstract float d(float x, float y, float z); }

    public static float smin(float a, float b, float k) { if (k <= 1e-6f) return Math.min(a, b); float h = Math.max(k - Math.abs(a - b), 0f) / k; return Math.min(a, b) - h * h * k * 0.25f; }
    public static float smax(float a, float b, float k) { return -smin(-a, -b, k); }

    public static float ellipsoid(float x, float y, float z, float cx, float cy, float cz, float rx, float ry, float rz) {
        float px = (x - cx), py = (y - cy), pz = (z - cz);
        float k0 = (float) Math.sqrt((px / rx) * (px / rx) + (py / ry) * (py / ry) + (pz / rz) * (pz / rz));
        float k1 = (float) Math.sqrt((px / (rx * rx)) * (px / (rx * rx)) + (py / (ry * ry)) * (py / (ry * ry)) + (pz / (rz * rz)) * (pz / (rz * rz)));
        if (k1 < 1e-9f) return -Math.min(rx, Math.min(ry, rz));
        return k0 * (k0 - 1f) / k1;
    }
    public static float sphere(float x, float y, float z, float cx, float cy, float cz, float r) {
        float dx = x - cx, dy = y - cy, dz = z - cz; return (float) Math.sqrt(dx * dx + dy * dy + dz * dz) - r;
    }
    /** Cono redondeado (capsula de radio variable) de a a b con radios r1 y r2. */
    public static float roundCone(float px, float py, float pz, float ax, float ay, float az, float bx, float by, float bz, float r1, float r2) {
        float bax = bx - ax, bay = by - ay, baz = bz - az; float l2 = bax * bax + bay * bay + baz * baz;
        if (l2 < 1e-10f) return sphere(px, py, pz, ax, ay, az, Math.max(r1, r2));
        float rr = r1 - r2, a2 = l2 - rr * rr, il2 = 1f / l2;
        float pax = px - ax, pay = py - ay, paz = pz - az; float y = pax * bax + pay * bay + paz * baz, z = y - l2;
        float qx = pax * l2 - bax * y, qy = pay * l2 - bay * y, qz = paz * l2 - baz * y; float x2 = qx * qx + qy * qy + qz * qz; float y2 = y * y * l2, z2 = z * z * l2;
        float k = Math.signum(rr) * rr * rr * x2;
        if (Math.signum(z) * a2 * z2 > k) return (float) Math.sqrt(x2 + z2) * il2 - r2;
        if (Math.signum(y) * a2 * y2 < k) return (float) Math.sqrt(x2 + y2) * il2 - r1;
        return ((float) Math.sqrt(x2 * a2 * il2) + y * rr) * il2 - r1;
    }
    public static float box(float x, float y, float z, float cx, float cy, float cz, float hx, float hy, float hz) {
        float qx = Math.abs(x - cx) - hx, qy = Math.abs(y - cy) - hy, qz = Math.abs(z - cz) - hz;
        float ox = Math.max(qx, 0f), oy = Math.max(qy, 0f), oz = Math.max(qz, 0f); return (float) Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0f);
    }
}
