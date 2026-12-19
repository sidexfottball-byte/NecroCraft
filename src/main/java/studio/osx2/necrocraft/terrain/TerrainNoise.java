package studio.osx2.necrocraft.terrain;

/**
 * Seeded 2D noise for the realistic Overworld. Plain Java with no Minecraft classes,
 * so the same code can be run and previewed outside the game.
 */
public final class TerrainNoise {
    private static final double[] GX = {1, -1, 1, -1, 1.41421356, -1.41421356, 0, 0};
    private static final double[] GZ = {1, 1, -1, -1, 0, 0, 1.41421356, -1.41421356};

    /** Independent noise channels, one per job, so shapes in different places do not echo each other. */
    public static final int BASE = 0, DETAIL = 1, RIDGE = 2, WARP_X = 3, WARP_Z = 4, MASK = 5,
            CANYON = 6, DUNE = 7, RIVER = 8, LAKE = 9, FINE = 10, CHANNELS = 11;

    private final int[][] perm = new int[CHANNELS][512];
    private final long seed;

    public TerrainNoise(long seed) {
        this.seed = seed;
        for (int c = 0; c < CHANNELS; c++) {
            long s = mix(seed + 0x9E3779B97F4A7C15L * (c + 1));
            int[] p = new int[256];
            for (int i = 0; i < 256; i++) p[i] = i;
            for (int i = 255; i > 0; i--) {
                s = mix(s + i);
                int j = (int) ((s >>> 33) % (i + 1));
                int t = p[i]; p[i] = p[j]; p[j] = t;
            }
            for (int i = 0; i < 512; i++) perm[c][i] = p[i & 255];
        }
    }

    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static double fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    /** Gradient noise in about [-1, 1]. */
    public double noise(int channel, double x, double z) {
        int[] p = perm[channel];
        int xi = fastFloor(x), zi = fastFloor(z);
        double xf = x - xi, zf = z - zi;
        int X = xi & 255, Z = zi & 255;
        double u = fade(xf), v = fade(zf);
        double n00 = grad(p[p[X] + Z], xf, zf);
        double n10 = grad(p[p[X + 1] + Z], xf - 1, zf);
        double n01 = grad(p[p[X] + Z + 1], xf, zf - 1);
        double n11 = grad(p[p[X + 1] + Z + 1], xf - 1, zf - 1);
        double a = n00 + u * (n10 - n00), b = n01 + u * (n11 - n01);
        return (a + v * (b - a)) * 0.98;
    }

    private static double grad(int h, double x, double z) { h &= 7; return GX[h] * x + GZ[h] * z; }

    static int fastFloor(double v) { int i = (int) v; return v < i ? i - 1 : i; }

    /** Fractal sum, wavelength {@code scale} blocks, in about [-1, 1]. */
    public double fbm(int ch, double x, double z, double scale, int octaves) {
        double sum = 0, amp = 1, norm = 0, f = 1 / scale;
        for (int o = 0; o < octaves; o++) {
            sum += amp * noise(ch, x * f + o * 31.7, z * f - o * 17.3);
            norm += amp; amp *= 0.5; f *= 2.03;
        }
        return sum / norm;
    }

    /** Ridged fractal in [0, 1]: 1 on sharp crests, low in the wide valleys between them. */
    public double ridged(int ch, double x, double z, double scale, int octaves) {
        double sum = 0, amp = 1, norm = 0, f = 1 / scale, weight = 1;
        for (int o = 0; o < octaves; o++) {
            double r = 1 - Math.abs(noise(ch, x * f + o * 47.1, z * f + o * 11.9));
            r *= r;
            r *= weight;
            weight = clamp(r * 1.6, 0, 1);
            sum += amp * r; norm += amp; amp *= 0.5; f *= 2.07;
        }
        return soft(sum / norm * 1.25);
    }

    /** Clamp to [0, 1] with a rounded top, so crests never flatten into plateaus. */
    static double soft(double v) {
        if (v <= 0) return 0;
        return v < 0.8 ? v : 0.8 + 0.2 * (1 - Math.exp(-(v - 0.8) / 0.2));
    }

    /** fbm stretched to fill [0, 1]. */
    public double unit(int ch, double x, double z, double scale, int octaves) {
        return clamp(0.5 + 0.95 * fbm(ch, x, z, scale, octaves), 0, 1);
    }

    /** A stable random number in [0, 1) for a grid cell and a purpose. */
    public double cellRandom(int cx, int cz, int salt, int k) {
        long h = mix(seed ^ (cx * 0x632BE59BD9B4E019L) ^ (cz * 0x85157AF5L) ^ ((long) salt << 40) ^ ((long) k << 52));
        return (h >>> 11) * 0x1.0p-53;
    }

    public static double clamp(double v, double lo, double hi) { return v < lo ? lo : v > hi ? hi : v; }

    public static double smooth(double edge0, double edge1, double v) {
        double t = clamp((v - edge0) / (edge1 - edge0), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Flat ledges with a short steep rise at the end of each step: canyon and mesa walls. */
    public static double terrace(double h, double step, double cliff) {
        double t = h / step, f = Math.floor(t), r = t - f;
        return (f + smooth(1 - cliff, 1, r)) * step;
    }
}
