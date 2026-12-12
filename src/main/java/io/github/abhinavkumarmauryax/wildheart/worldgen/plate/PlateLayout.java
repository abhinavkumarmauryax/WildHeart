package io.github.abhinavkumarmauryax.wildheart.worldgen.plate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic tectonic plate layout generated from the world seed
 * (docs/design/GEOLOGY_AND_MATERIALS §1.0–1.1). Same seed + settings +
 * sim version => identical planet on every machine: dedicated RNG streams,
 * ID-ordered processing, integer-hash value noise (no platform-varying
 * transcendentals in assignment paths).
 */
public final class PlateLayout {

    public record Plate(
            int id,
            double seedX, double seedZ,
            double continentalFraction,
            double thicknessKm,
            double density,
            double ageMa,
            double elevationBase,
            double velocityAngleRad,
            double speedCmYr,
            double erosionResistance,
            double volcanicPotential,
            int continentGroup,
            double areaFraction) {

        public double velocityX() {
            return this.speedCmYr * Math.cos(this.velocityAngleRad);
        }

        public double velocityZ() {
            return this.speedCmYr * Math.sin(this.velocityAngleRad);
        }
    }

    private final long seed;
    private final int worldSize;
    private final List<Plate> plates;
    private final double spacing;
    private final String hash;

    private PlateLayout(long seed, int worldSize, List<Plate> plates, double spacing) {
        this.seed = seed;
        this.worldSize = worldSize;
        this.plates = plates;
        this.spacing = spacing;
        this.hash = computeHash(seed, plates);
    }

    public long seed() { return this.seed; }
    public int worldSize() { return this.worldSize; }
    public List<Plate> plates() { return this.plates; }
    public double spacing() { return this.spacing; }
    public String hash() { return this.hash; }

    public static int plateCountFor(int worldSize) {
        long byArea = Math.round(13.0 * Math.pow(worldSize / 4000.0, 2.0));
        return (int) Math.max(13, Math.min(byArea, 512));
    }

    public static PlateLayout generate(long seed, int worldSize) {
        int count = plateCountFor(worldSize);
        double half = worldSize / 2.0;
        double spacing = Math.sqrt((double) worldSize * worldSize / count);
        SplitMix rng = new SplitMix(seed ^ 0x51A7E5L);

        // --- seed points: rejection sampling with relaxing separation ---
        double[] xs = new double[count];
        double[] zs = new double[count];
        double margin = spacing * 0.45;
        double minDist = spacing * 0.62;
        for (int i = 0; i < count; i++) {
            double bestX = 0, bestZ = 0;
            double relax = minDist;
            boolean placed = false;
            for (int attempt = 0; attempt < 600 && !placed; attempt++) {
                double x = -half + margin + rng.nextDouble() * (worldSize - 2 * margin);
                double z = -half + margin + rng.nextDouble() * (worldSize - 2 * margin);
                boolean ok = true;
                for (int j = 0; j < i; j++) {
                    double dx = x - xs[j], dz = z - zs[j];
                    if (dx * dx + dz * dz < relax * relax) { ok = false; break; }
                }
                if (ok) { bestX = x; bestZ = z; placed = true; }
                if (attempt == 300) { relax *= 0.6; }
            }
            xs[i] = bestX; zs[i] = bestZ;
        }

        // --- areas by coarse warped sampling ---
        double[] area = new double[count];
        int samples = 0;
        for (int gx = 0; gx < 96; gx++) {
            for (int gz = 0; gz < 96; gz++) {
                double x = -half + (gx + 0.5) * worldSize / 96.0;
                double z = -half + (gz + 0.5) * worldSize / 96.0;
                int id = nearestPlate(xs, zs, warpX(seed, x, z, spacing), warpZ(seed, x, z, spacing));
                area[id] += 1.0;
                samples++;
            }
        }
        for (int i = 0; i < count; i++) {
            area[i] /= samples;
        }

        // --- adjacency: 6 nearest seeds ---
        int[][] neighbours = new int[count][];
        for (int i = 0; i < count; i++) {
            Integer[] idx = new Integer[count - 1];
            int k = 0;
            for (int j = 0; j < count; j++) if (j != i) idx[k++] = j;
            final int ii = i;
            Arrays.sort(idx, (a, b) -> {
                double da = dist2(xs[ii], zs[ii], xs[a], zs[a]);
                double db = dist2(xs[ii], zs[ii], xs[b], zs[b]);
                return Double.compare(da, db);
            });
            neighbours[i] = new int[6];
            for (int n = 0; n < 6; n++) neighbours[i][n] = idx[n];
        }

        // --- continental assignment: grow clusters to 35% area ---
        double[] contFrac = new double[count];
        boolean[] continental = new boolean[count];
        Integer[] shuffled = new Integer[count];
        for (int i = 0; i < count; i++) shuffled[i] = i;
        for (int i = count - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            Integer tmp = shuffled[i]; shuffled[i] = shuffled[j]; shuffled[j] = tmp;
        }
        double target = 0.35;
        double contArea = 0.0;
        // seed three continental cores
        for (int s = 0; s < Math.min(3, count) && contArea < target; s++) {
            int id = shuffled[s];
            continental[id] = true;
            contFrac[id] = 1.0;
            contArea += area[id];
        }
        while (contArea < target) {
            // candidates: non-continental neighbours of continental plates, in shuffled priority order
            Set<Integer> frontier = new LinkedHashSet<>();
            for (int id : shuffled) {
                if (!continental[id]) continue;
                for (int nb : neighbours[id]) if (!continental[nb]) frontier.add(nb);
            }
            Integer pick = null;
            for (int id : shuffled) if (frontier.contains(id)) { pick = id; break; }
            if (pick == null) {
                for (int id : shuffled) if (!continental[id]) { pick = id; break; }
            }
            if (pick == null) break;
            double need = target - contArea;
            continental[pick] = true;
            contFrac[pick] = clamp(need / Math.max(area[pick], 1e-9), 0.0, 1.0);
            contArea += area[pick] * contFrac[pick];
        }

        // --- continent groups (connected components of continental plates) ---
        int[] group = new int[count];
        Arrays.fill(group, -1);
        int nextGroup = 0;
        for (int i = 0; i < count; i++) {
            if (!continental[i] || group[i] >= 0) continue;
            // BFS
            int[] queue = new int[count];
            int head = 0, tail = 0;
            queue[tail++] = i;
            group[i] = nextGroup;
            while (head < tail) {
                int cur = queue[head++];
                for (int nb : neighbours[cur]) {
                    if (continental[nb] && group[nb] < 0) {
                        group[nb] = nextGroup;
                        queue[tail++] = nb;
                    }
                }
            }
            nextGroup++;
        }

        // --- traits ---
        SplitMix traitRng = new SplitMix(seed ^ 0x7FA17L);
        List<Plate> plates = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double f = contFrac[i];
            double r1 = traitRng.nextDouble(), r2 = traitRng.nextDouble(), r3 = traitRng.nextDouble();
            double r4 = traitRng.nextDouble(), r5 = traitRng.nextDouble(), r6 = traitRng.nextDouble();
            // continental end-members
            double cThick = 28 + r1 * 14;             // 28-42 km
            double cDensity = 2.62 + r2 * 0.16;       // felsic
            double cAge = 400 + r3 * 1600;            // old crust (abstract Ma)
            double cElev = 0.30 + r4 * 0.12;
            // oceanic end-members
            double oAge = 10 + r1 * 170;              // 10-180 Ma lithosphere
            double oThick = 6 + r2 * 4;               // 6-10 km
            double oDensity = Math.min(2.92 + (oAge / 180.0) * 0.18 + r3 * 0.06, 3.15);
            double oElev = -(0.28 + 0.26 * Math.sqrt(oAge / 180.0)); // young shallow -> old deep
            double thickness = lerp(oThick, cThick, f);
            double density = lerp(oDensity, cDensity, f);
            double age = lerp(oAge, cAge, f);
            double elev = lerp(oElev, cElev, f);
            // velocity: global average 4 cm/yr x jitter x geological factor (GEOLOGY 1.1.3)
            double crustFactor = lerp(1.25, 0.75, f);
            double ageFactor = f > 0.5 ? 0.95 + r5 * 0.1 : 0.85 + 0.35 * Math.min(oAge / 180.0, 1.0);
            double thickFactor = clamp(18.0 / thickness, 0.85, 1.15);
            double jitter = 0.7 + r6 * 0.6;
            double speed = clamp(4.0 * jitter * crustFactor * ageFactor * thickFactor, 0.0, 15.0);
            double angle = traitRng.nextDouble() * Math.PI * 2.0;
            double erosion = lerp(0.3 + r2 * 0.4, 0.5 + r4 * 0.5, f);
            double volcanic = traitRng.nextDouble();
            plates.add(new Plate(i, xs[i], zs[i], f, thickness, density, age, elev,
                    angle, speed, erosion, volcanic, continental[i] ? group[i] : -1, area[i]));
        }
        return new PlateLayout(seed, worldSize, List.copyOf(plates), spacing);
    }

    /** Nearest plate id to a (possibly warped) point. */
    public int nearestPlate(double x, double z) {
        double wx = warpX(this.seed, x, z, this.spacing);
        double wz = warpZ(this.seed, x, z, this.spacing);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (Plate p : this.plates) {
            double d = dist2(wx, wz, p.seedX(), p.seedZ());
            if (d < bestD) { bestD = d; best = p.id(); }
        }
        return best;
    }

    private static int nearestPlate(double[] xs, double[] zs, double x, double z) {
        int best = -1; double bestD = Double.MAX_VALUE;
        for (int i = 0; i < xs.length; i++) {
            double d = dist2(x, z, xs[i], zs[i]);
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    // --- domain warp (deterministic integer-hash value noise) ---

    static double warpX(long seed, double x, double z, double spacing) {
        double f = 1.0 / (spacing * 2.0);
        return x + (fbm(seed ^ 0x51, x * f + 13.7, z * f + 7.1) - 0.5) * 2.0 * spacing * 0.35;
    }

    static double warpZ(long seed, double x, double z, double spacing) {
        double f = 1.0 / (spacing * 2.0);
        return z + (fbm(seed ^ 0x52, x * f + 8.3, z * f + 2.8) - 0.5) * 2.0 * spacing * 0.35;
    }

    private static double fbm(long seed, double x, double z) {
        double sum = 0.0, amp = 0.5, freq = 1.0, norm = 0.0;
        for (int o = 0; o < 4; o++) {
            sum += amp * valueNoise(seed + o * 0x101L, x * freq, z * freq);
            norm += amp;
            amp *= 0.5;
            freq *= 2.03;
        }
        return sum / norm;
    }

    private static double valueNoise(long seed, double x, double z) {
        long ix = (long) Math.floor(x), iz = (long) Math.floor(z);
        double fx = x - ix, fz = z - iz;
        double ux = fade(fx), uz = fade(fz);
        double v00 = hash01(seed, ix, iz);
        double v10 = hash01(seed, ix + 1, iz);
        double v01 = hash01(seed, ix, iz + 1);
        double v11 = hash01(seed, ix + 1, iz + 1);
        return lerp(lerp(v00, v10, ux), lerp(v01, v11, ux), uz);
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double hash01(long seed, long ix, long iz) {
        long h = seed ^ (ix * 0x9E3779B97F4A7C15L) ^ (iz * 0xC2B2AE3D27D4EB4FL);
        h = splitMix64(h);
        return (h >>> 11) * (1.0 / (1L << 53));
    }

    private static long splitMix64(long x) {
        x += 0x9E3779B97F4A7C15L;
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        return x ^ (x >>> 31);
    }

    private static String computeHash(long seed, List<Plate> plates) {
        long h = splitMix64(seed);
        for (Plate p : plates) {
            h = splitMix64(h ^ Double.doubleToLongBits(p.seedX()));
            h = splitMix64(h ^ Double.doubleToLongBits(p.seedZ()));
            h = splitMix64(h ^ Double.doubleToLongBits(p.speedCmYr));
            h = splitMix64(h ^ (long) (p.continentalFraction() * 1e6));
        }
        return Long.toHexString(h);
    }

    private static double dist2(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2, dz = z1 - z2;
        return dx * dx + dz * dz;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** SplitMix64 stream — deterministic across platforms. */
    static final class SplitMix {
        private long state;

        SplitMix(long seed) {
            this.state = seed;
        }

        long nextLong() {
            long z = (this.state += 0x9E3779B97F4A7C15L);
            z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
            z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
            return z ^ (z >>> 31);
        }

        double nextDouble() {
            return (nextLong() >>> 11) * (1.0 / (1L << 53));
        }

        int nextInt(int bound) {
            long mask = (1L << 53) - 1;
            long v;
            do {
                v = nextLong() >>> 11;
            } while (v > (mask / bound) * bound);
            return (int) (v % bound);
        }
    }
}
