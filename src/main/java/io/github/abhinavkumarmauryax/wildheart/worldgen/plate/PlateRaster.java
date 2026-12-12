package io.github.abhinavkumarmauryax.wildheart.worldgen.plate;

import io.github.abhinavkumarmauryax.wildheart.WildHeart;
import io.github.abhinavkumarmauryax.wildheart.world.WorldProfileData;
import io.github.abhinavkumarmauryax.wildheart.worldgen.plate.PlateLayout.Plate;

/**
 * Regional raster of plate-derived fields (elevation offset, boundary
 * distance, plate id), built once per world from the deterministic layout
 * and sampled O(1) by density functions. Thread-safe single-entry cache
 * keyed by layout hash (AUDIT F6 handling).
 */
public final class PlateRaster {
    private final PlateLayout layout;
    private final int cellSize;
    private final int gridW;
    private final int gridH;
    private final float[] elevation;
    private final float[] boundaryDist;
    private final int[] plateIds;

    private PlateRaster(PlateLayout layout, int cellSize, int gridW, int gridH,
                        float[] elevation, float[] boundaryDist, int[] plateIds) {
        this.layout = layout;
        this.cellSize = cellSize;
        this.gridW = gridW;
        this.gridH = gridH;
        this.elevation = elevation;
        this.boundaryDist = boundaryDist;
        this.plateIds = plateIds;
    }

    public PlateLayout layout() { return this.layout; }
    public int cellSize() { return this.cellSize; }

    public static PlateRaster build(PlateLayout layout) {
        long t0 = System.nanoTime();
        int size = layout.worldSize();
        int cell = Math.max(4, (int) Math.ceil(size / 1024.0));
        int gw = (int) Math.ceil(size / (double) cell);
        int gh = gw;
        float[] elev = new float[gw * gh];
        float[] bdist = new float[gw * gh];
        int[] ids = new int[gw * gh];
        double half = size / 2.0;
        var plates = layout.plates();

        // Warp accessors reuse layout's deterministic warp via nearest search on warped coords:
        // we replicate using nearest-plate index search over raw seeds with warped query point.
        for (int gz = 0; gz < gh; gz++) {
            for (int gx = 0; gx < gw; gx++) {
                double x = -half + (gx + 0.5) * cell;
                double z = -half + (gz + 0.5) * cell;
                double wx = warpX(layout, x, z);
                double wz = warpZ(layout, x, z);
                int best = -1, second = -1;
                double d1 = Double.MAX_VALUE, d2 = Double.MAX_VALUE;
                for (Plate p : plates) {
                    double dx = wx - p.seedX(), dz = wz - p.seedZ();
                    double d = dx * dx + dz * dz;
                    if (d < d1) { d2 = d1; second = best; d1 = d; best = p.id(); }
                    else if (d < d2) { d2 = d; second = p.id(); }
                }
                int idx = gz * gw + gx;
                ids[idx] = best;
                double edgeDist = (Math.sqrt(d2) - Math.sqrt(d1)) / 2.0;
                bdist[idx] = (float) edgeDist;
                Plate p1 = plates.get(best);
                Plate p2 = plates.get(second);
                double e = p1.elevationBase();
                if (second >= 0) {
                    // boundary normal approx: seed1 -> seed2 direction
                    double nx = p2.seedX() - p1.seedX(), nz = p2.seedZ() - p1.seedZ();
                    double nl = Math.sqrt(nx * nx + nz * nz);
                    if (nl > 1e-6) {
                        nx /= nl; nz /= nl;
                        double rvx = p2.velocityX() - p1.velocityX();
                        double rvz = p2.velocityZ() - p1.velocityZ();
                        double approach = -(rvx * nx + rvz * nz); // >0 = converging
                        double range = 650.0;
                        double fall = Math.exp(-edgeDist / range);
                        if (approach > 0.3) {
                            e += Math.min(approach / 4.0, 2.0) * 0.5 * fall;   // mountain belt
                        } else if (approach < -0.3) {
                            e -= Math.min(-approach / 4.0, 2.0) * 0.22 * fall; // rift depression
                        } else {
                            e -= 0.05 * fall; // transform fault valley graze
                        }
                    }
                }
                elev[idx] = (float) e;
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        WildHeart.LOGGER.info("WildHeart plates built: {} plates, raster {}x{} (cell {}w), hash {}, {} ms",
                plates.size(), gw, gh, cell, layout.hash(), ms);
        return new PlateRaster(layout, cell, gw, gh, elev, bdist, ids);
    }

    /** Bilinear elevation sample; deep-ocean default outside the finite extent. */
    public float sampleElevation(double x, double z) {
        double half = this.layout.worldSize() / 2.0;
        if (x < -half || x > half || z < -half || z > half) {
            return -0.55F;
        }
        double fx = (x + half) / this.cellSize - 0.5;
        double fz = (z + half) / this.cellSize - 0.5;
        int x0 = (int) Math.floor(fx), z0 = (int) Math.floor(fz);
        double tx = fx - x0, tz = fz - z0;
        float v00 = cellAt(this.elevation, clampIndex(x0, this.gridW), clampIndex(z0, this.gridH));
        float v10 = cellAt(this.elevation, clampIndex(x0 + 1, this.gridW), clampIndex(z0, this.gridH));
        float v01 = cellAt(this.elevation, clampIndex(x0, this.gridW), clampIndex(z0 + 1, this.gridH));
        float v11 = cellAt(this.elevation, clampIndex(x0 + 1, this.gridW), clampIndex(z0 + 1, this.gridH));
        double top = v00 + (v10 - v00) * tx;
        double bot = v01 + (v11 - v01) * tx;
        return (float) (top + (bot - top) * tz);
    }

    public int samplePlateId(double x, double z) {
        double half = this.layout.worldSize() / 2.0;
        int gx = clampIndex((int) Math.floor((x + half) / this.cellSize), this.gridW);
        int gz = clampIndex((int) Math.floor((z + half) / this.cellSize), this.gridH);
        return this.plateIds[gz * this.gridW + gx];
    }

    private float cellAt(float[] arr, int gx, int gz) {
        return arr[gz * this.gridW + gx];
    }

    private static int clampIndex(int v, int max) {
        return Math.max(0, Math.min(max - 1, v));
    }

    private static double warpX(PlateLayout layout, double x, double z) {
        return PlateLayout.warpX(layout.seed(), x, z, layout.spacing());
    }

    private static double warpZ(PlateLayout layout, double x, double z) {
        return PlateLayout.warpZ(layout.seed(), x, z, layout.spacing());
    }

    // --- single-entry thread-safe cache, installed from the world's SavedData profile ---

    private static volatile PlateRaster cached;
    private static volatile String cachedKey;

    public static synchronized PlateRaster current() {
        WorldProfileData profile = WorldProfileData.installed();
        if (profile == null || profile.getSeed() == 0L) {
            return null;
        }
        int size = profile.getWorldBorderSize();
        String key = profile.getSeed() + ":" + size;
        if (cached != null && key.equals(cachedKey)) {
            return cached;
        }
        PlateLayout layout = PlateLayout.generate(profile.getSeed(), size);
        PlateRaster raster = build(layout);
        cached = raster;
        cachedKey = key;
        return raster;
    }

    public static synchronized void invalidate() {
        cached = null;
        cachedKey = null;
    }
}
