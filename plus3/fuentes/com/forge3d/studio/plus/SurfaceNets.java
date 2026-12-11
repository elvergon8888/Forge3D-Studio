package com.forge3d.studio.plus;

/** Extraccion de superficie (Surface Nets) de un SDF con salto de bloques lejanos. Normales por gradiente. */
public final class SurfaceNets {
    private SurfaceNets() {}

    /** Genera la malla de f=0 en la caja [min,max] con tamano de voxel 'vox' y la vuelca en 'out'. Devuelve numero de triangulos. */
    public static int build(Sdf.Fn f, float[] min, float[] max, float vox, MB out) { return build(f, null, 0f, min, max, vox, out); }

    /** 'base' (opcional): superficie visible; los vertices a mas de 'tol' de ella son de corte (tapas) y sus triangulos se descartan -> superficie abierta. */
    public static int build(Sdf.Fn f, Sdf.Fn base, float tol, float[] min, float[] max, float vox, MB out) {
        int nx = Math.max(2, (int) Math.ceil((max[0] - min[0]) / vox) + 1), ny = Math.max(2, (int) Math.ceil((max[1] - min[1]) / vox) + 1), nz = Math.max(2, (int) Math.ceil((max[2] - min[2]) / vox) + 1);
        long total = (long) nx * ny * nz; if (total > 14000000L) throw new IllegalArgumentException("malla demasiado densa (" + total + " voxels); sube el tamano de voxel");
        float[] v = new float[nx * ny * nz]; final int B = 8; float half = vox * B * 0.8660254f * 0.5f * 1.5f;
        for (int bz = 0; bz < nz; bz += B) for (int by = 0; by < ny; by += B) for (int bx = 0; bx < nx; bx += B) {
            int ex = Math.min(nx, bx + B), ey = Math.min(ny, by + B), ez = Math.min(nz, bz + B);
            float cx = min[0] + (bx + ex) * 0.5f * vox, cy = min[1] + (by + ey) * 0.5f * vox, cz = min[2] + (bz + ez) * 0.5f * vox; float dc = f.d(cx, cy, cz);
            if (Math.abs(dc) > half * 1.6f) { for (int k = bz; k < ez; k++) for (int j = by; j < ey; j++) { int o = (k * ny + j) * nx; for (int i = bx; i < ex; i++) v[o + i] = dc; } continue; }
            for (int k = bz; k < ez; k++) for (int j = by; j < ey; j++) { int o = (k * ny + j) * nx; float z = min[2] + k * vox, y = min[1] + j * vox; for (int i = bx; i < ex; i++) v[o + i] = f.d(min[0] + i * vox, y, z); }
        }
        int cx = nx - 1, cy = ny - 1, cz = nz - 1; int[] vid = new int[cx * cy * cz]; java.util.Arrays.fill(vid, -1);
        float[] px = new float[4096], py = new float[4096], pz = new float[4096], gx = new float[4096], gy = new float[4096], gz = new float[4096]; int nv = 0; boolean[] cap = new boolean[4096];
        int[][] ed = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        float[] c = new float[8];
        for (int k = 0; k < cz; k++) for (int j = 0; j < cy; j++) for (int i = 0; i < cx; i++) {
            int mask = 0;
            for (int q = 0; q < 8; q++) { int ii = i + (q & 1), jj = j + ((q >> 1) & 1), kk = k + ((q >> 2) & 1); c[q] = v[(kk * ny + jj) * nx + ii]; if (c[q] < 0f) mask |= (1 << q); }
            if (mask == 0 || mask == 255) continue;
            float sx = 0, sy = 0, sz = 0; int cnt = 0;
            for (int[] e : ed) {
                float a = c[e[0]], b = c[e[1]]; if ((a < 0f) == (b < 0f)) continue; float t = a / (a - b);
                int qa = e[0], qb = e[1]; float xa = i + (qa & 1), ya = j + ((qa >> 1) & 1), za = k + ((qa >> 2) & 1), xb = i + (qb & 1), yb = j + ((qb >> 1) & 1), zb = k + ((qb >> 2) & 1);
                sx += xa + (xb - xa) * t; sy += ya + (yb - ya) * t; sz += za + (zb - za) * t; cnt++;
            }
            if (cnt == 0) continue; sx /= cnt; sy /= cnt; sz /= cnt;
            if (nv == px.length) { int n2 = nv * 2; px = java.util.Arrays.copyOf(px, n2); cap = java.util.Arrays.copyOf(cap, n2); py = java.util.Arrays.copyOf(py, n2); pz = java.util.Arrays.copyOf(pz, n2); gx = java.util.Arrays.copyOf(gx, n2); gy = java.util.Arrays.copyOf(gy, n2); gz = java.util.Arrays.copyOf(gz, n2); }
            // gradiente por diferencias centrales sobre la rejilla (en la esquina mas cercana)
            int gi = Math.max(1, Math.min(nx - 2, Math.round(sx))), gj = Math.max(1, Math.min(ny - 2, Math.round(sy))), gk = Math.max(1, Math.min(nz - 2, Math.round(sz)));
            float ddx = v[(gk * ny + gj) * nx + gi + 1] - v[(gk * ny + gj) * nx + gi - 1], ddy = v[(gk * ny + gj + 1) * nx + gi] - v[(gk * ny + gj - 1) * nx + gi], ddz = v[((gk + 1) * ny + gj) * nx + gi] - v[((gk - 1) * ny + gj) * nx + gi];
            float gl = (float) Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz); if (gl < 1e-9f) { ddx = 0; ddy = 1; ddz = 0; gl = 1f; }
            px[nv] = min[0] + sx * vox; py[nv] = min[1] + sy * vox; pz[nv] = min[2] + sz * vox;
            float eps = vox * 0.6f; float ex = f.d(px[nv] + eps, py[nv], pz[nv]) - f.d(px[nv] - eps, py[nv], pz[nv]), ey = f.d(px[nv], py[nv] + eps, pz[nv]) - f.d(px[nv], py[nv] - eps, pz[nv]), ez = f.d(px[nv], py[nv], pz[nv] + eps) - f.d(px[nv], py[nv], pz[nv] - eps);
            float el = (float) Math.sqrt(ex * ex + ey * ey + ez * ez); if (el > 1e-9f) { ddx = ex; ddy = ey; ddz = ez; gl = el; }
            if (base != null && Math.abs(base.d(px[nv], py[nv], pz[nv])) > tol) { cap = ensureCap(cap, nv); cap[nv] = true; }
            gx[nv] = ddx / gl; gy[nv] = ddy / gl; gz[nv] = ddz / gl; vid[(k * cy + j) * cx + i] = nv++;
        }
        int before = out.tris();
        for (int k = 0; k < nz; k++) for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) {
            float a = v[(k * ny + j) * nx + i];
            // arista en X
            if (i + 1 < nx && j > 0 && k > 0 && j < ny - 1 && k < nz - 1) { float b = v[(k * ny + j) * nx + i + 1]; if ((a < 0f) != (b < 0f) && i < cx) quad(out, vid, cx, cy, new int[]{((k - 1) * cy + (j - 1)) * cx + i, ((k - 1) * cy + j) * cx + i, (k * cy + j) * cx + i, (k * cy + (j - 1)) * cx + i}, px, py, pz, gx, gy, gz, cap); }
            // arista en Y
            if (j + 1 < ny && i > 0 && k > 0 && i < nx - 1 && k < nz - 1) { float b = v[(k * ny + j + 1) * nx + i]; if ((a < 0f) != (b < 0f) && j < cy) quad(out, vid, cx, cy, new int[]{((k - 1) * cy + j) * cx + (i - 1), ((k - 1) * cy + j) * cx + i, (k * cy + j) * cx + i, (k * cy + j) * cx + (i - 1)}, px, py, pz, gx, gy, gz, cap); }
            // arista en Z
            if (k + 1 < nz && i > 0 && j > 0 && i < nx - 1 && j < ny - 1) { float b = v[((k + 1) * ny + j) * nx + i]; if ((a < 0f) != (b < 0f) && k < cz) quad(out, vid, cx, cy, new int[]{(k * cy + (j - 1)) * cx + (i - 1), (k * cy + (j - 1)) * cx + i, (k * cy + j) * cx + i, (k * cy + j) * cx + (i - 1)}, px, py, pz, gx, gy, gz, cap); }
        }
        return out.tris() - before;
    }
    private static boolean[] ensureCap(boolean[] c, int n) { return c.length > n ? c : java.util.Arrays.copyOf(c, Math.max(n + 1, c.length * 2)); }
    private static void quad(MB out, int[] vid, int cx, int cy, int[] cells, float[] px, float[] py, float[] pz, float[] gx, float[] gy, float[] gz, boolean[] cap) {
        int[] vs = new int[4]; for (int q = 0; q < 4; q++) { vs[q] = vid[cells[q]]; if (vs[q] < 0) return; }
        for (int q = 0; q < 4; q++) if (cap[vs[q]]) return;
        for (int t = 0; t < 2; t++) { int a = vs[0], b = vs[t == 0 ? 1 : 2], c = vs[t == 0 ? 2 : 3];
            out.triS(new float[]{px[a], py[a], pz[a]}, new float[]{px[b], py[b], pz[b]}, new float[]{px[c], py[c], pz[c]}, new float[]{gx[a], gy[a], gz[a]}, new float[]{gx[b], gy[b], gz[b]}, new float[]{gx[c], gy[c], gz[c]}); }
    }
}
