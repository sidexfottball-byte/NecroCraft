package studio.osx2.necrocraft.terrain;

import static studio.osx2.necrocraft.terrain.TerrainNoise.*;

/**
 * Turns the biome map into a height for every column of a chunk. Biome heights from
 * {@link RealPlaces} are blended over about 12 blocks so borders look natural, and rivers
 * are cut as valleys (canyons where the land around them is high).
 * Pure Java, used by the game and by the preview tool.
 */
public final class TerrainShaper {
    /** Biome code for a biome that is not vanilla: its columns keep the vanilla generator's shape. */
    public static final int MODDED = -1;
    /** Blend radius in quarter cells (4 blocks each). */
    public static final int RADIUS = 3;
    /** Extra quarter cells read around the chunk, enough for blending and for river banks. */
    public static final int MARGIN = 6;
    /** Side of the quarter-cell grid the caller passes in. */
    public static final int GRID = 6 + 2 * MARGIN;
    /** Side of the height output: columns -1..16 of the chunk. */
    public static final int SIDE = 18;

    private static final int LATTICE = 6;           // lattice points at blocks -2, 2, 6, 10, 14, 18
    private static final int MAX_ENTRIES = 16;

    private final TerrainNoise noise;
    private final RealPlaces places;
    private final double[] kernel = new double[(2 * RADIUS + 1) * (2 * RADIUS + 1)];

    // scratch, reused between chunks (chunks are generated one at a time per world)
    private final int[][] latIds = new int[LATTICE * LATTICE][MAX_ENTRIES];
    private final double[][] latW = new double[LATTICE * LATTICE][MAX_ENTRIES];
    private final int[] latCount = new int[LATTICE * LATTICE];
    private final int[] latRiver = new int[LATTICE * LATTICE];
    private final int[] colIds = new int[MAX_ENTRIES * 4];
    private final double[] colW = new double[MAX_ENTRIES * 4];
    private final double[] riverX = new double[GRID * GRID], riverZ = new double[GRID * GRID];

    public TerrainShaper(long seed) {
        noise = new TerrainNoise(seed);
        places = new RealPlaces(noise);
        double sigma = 1.45;
        for (int i = -RADIUS; i <= RADIUS; i++) for (int j = -RADIUS; j <= RADIUS; j++) {
            double d2 = i * i + j * j;
            kernel[(i + RADIUS) + (j + RADIUS) * (2 * RADIUS + 1)] =
                    d2 > (RADIUS + 0.5) * (RADIUS + 0.5) ? 0 : Math.exp(-d2 / (2 * sigma * sigma));
        }
    }

    /** Quarter-cell coordinate of the grid's first cell for a chunk coordinate. */
    public static int gridOrigin(int chunkCoord) { return chunkCoord * 4 - 1 - MARGIN; }

    /** True when a non-vanilla biome is near enough to matter, so the caller must supply vanilla heights. */
    public static boolean needsVanilla(int[] cells) {
        int lo = MARGIN - RADIUS, hi = MARGIN + 5 + RADIUS;
        for (int j = lo; j <= hi; j++) for (int i = lo; i <= hi; i++) if (cells[i + j * GRID] == MODDED) return true;
        return false;
    }

    /**
     * @param cells      biome codes on the quarter-cell grid ({@link #GRID} squared, index i + j * GRID):
     *                   a vanilla biome id or {@link #MODDED}
     * @param vanillaTop top solid block of the vanilla generator for columns 0..15 (x + z * 16),
     *                   or null when {@link #needsVanilla} is false
     * @param out        heights for columns -1..16, index (x + 1) + (z + 1) * SIDE
     * @param moddedOut  share of non-vanilla biomes for columns 0..15 (x + z * 16), may be null
     */
    public void shape(int chunkX, int chunkZ, int[] cells, int[] vanillaTop, int[] out, float[] moddedOut) {
        // 1. Blend weights at the lattice points.
        int side = 2 * RADIUS + 1;
        for (int lj = 0; lj < LATTICE; lj++) for (int li = 0; li < LATTICE; li++) {
            int l = li + lj * LATTICE, count = 0, river = -1;
            double riverW = 0;
            int ci = li + MARGIN, cj = lj + MARGIN;   // lattice point li sits on cell li - 1 of the chunk
            for (int dj = -RADIUS; dj <= RADIUS; dj++) for (int di = -RADIUS; di <= RADIUS; di++) {
                double k = kernel[(di + RADIUS) + (dj + RADIUS) * side];
                if (k == 0) continue;
                int id = cells[(ci + di) + (cj + dj) * GRID];
                if (RealPlaces.isRiver(id)) { riverW += k; if (river < 0 || (di == 0 && dj == 0)) river = id; continue; }
                int e = 0;
                while (e < count && latIds[l][e] != id) e++;
                if (e == count) { if (count == MAX_ENTRIES) continue; latIds[l][e] = id; latW[l][e] = 0; count++; }
                latW[l][e] += k;
            }
            if (count == 0) { latIds[l][0] = river < 0 ? 7 : river; latW[l][0] = 1; count = 1; }
            latCount[l] = count;
            latRiver[l] = river;
        }

        // 2. River cell centres, in blocks relative to the chunk's corner.
        int rivers = 0;
        for (int j = 0; j < GRID; j++) for (int i = 0; i < GRID; i++) {
            if (!RealPlaces.isRiver(cells[i + j * GRID])) continue;
            riverX[rivers] = (i - 1 - MARGIN) * 4 + 2;
            riverZ[rivers] = (j - 1 - MARGIN) * 4 + 2;
            rivers++;
        }

        int baseX = chunkX * 16, baseZ = chunkZ * 16;
        for (int lz = -1; lz <= 16; lz++) for (int lx = -1; lx <= 16; lx++) {
            double wx = baseX + lx, wz = baseZ + lz;
            // 3. Bilinear mix of the four lattice points around the column.
            double fu = (lx - 2) / 4.0 + 1, fv = (lz - 2) / 4.0 + 1;
            int i0 = Math.min(LATTICE - 2, Math.max(0, fastFloor(fu)));
            int j0 = Math.min(LATTICE - 2, Math.max(0, fastFloor(fv)));
            double tu = fu - i0, tv = fv - j0;
            int n = 0;
            for (int c = 0; c < 4; c++) {
                int l = (i0 + (c & 1)) + (j0 + (c >> 1)) * LATTICE;
                double bw = ((c & 1) == 0 ? 1 - tu : tu) * ((c >> 1) == 0 ? 1 - tv : tv);
                if (bw <= 0) continue;
                double total = 0;
                for (int e = 0; e < latCount[l]; e++) total += latW[l][e];
                for (int e = 0; e < latCount[l]; e++) {
                    int id = latIds[l][e];
                    double w = bw * latW[l][e] / total;
                    int k = 0;
                    while (k < n && colIds[k] != id) k++;
                    if (k == n) { colIds[k] = id; colW[k] = 0; n++; }
                    colW[k] += w;
                }
            }
            double h = 0, modded = 0;
            boolean inside = lx >= 0 && lx < 16 && lz >= 0 && lz < 16;
            for (int k = 0; k < n; k++) {
                double w = colW[k];
                if (w < 1e-4) continue;
                if (colIds[k] == MODDED) {
                    modded += w;
                    int vx = Math.min(15, Math.max(0, lx)), vz = Math.min(15, Math.max(0, lz));
                    h += w * (vanillaTop == null ? SEA_FALLBACK : vanillaTop[vx + vz * 16]);
                } else {
                    h += w * places.height(colIds[k], wx, wz);
                }
            }
            // 4. Rivers: a channel under water, with banks as steep as the land around is high.
            if (rivers > 0 && modded < 0.999) h = carveRiver(h, wx, wz, lx, lz, rivers);

            int top = (int) Math.floor(clamp(h, 2, 250));
            out[(lx + 1) + (lz + 1) * SIDE] = top;
            if (inside && moddedOut != null) moddedOut[lx + lz * 16] = (float) modded;
        }
    }

    private static final int SEA_FALLBACK = 64;


    private double carveRiver(double h, double wx, double wz, int lx, int lz, int rivers) {
        double px = lx + 2.2 * noise.fbm(TerrainNoise.RIVER, wx, wz, 38, 2);
        double pz = lz + 2.2 * noise.fbm(TerrainNoise.RIVER, wz + 500, wx, 38, 2);
        double best = Double.MAX_VALUE;
        for (int r = 0; r < rivers; r++) {
            double dx = px - riverX[r], dz = pz - riverZ[r];
            double d2 = dx * dx + dz * dz;
            if (d2 < best) best = d2;
        }
        double d = Math.sqrt(best);
        double halfWidth = 2.3 + 1.5 * noise.unit(TerrainNoise.RIVER, wx, wz, 300, 2);
        double bank = clamp(3 + (h - 64) * 0.2, 3, 12);
        if (d >= halfWidth + bank) return h;
        double bed = 57.2 + 2 * noise.unit(TerrainNoise.DETAIL, wx, wz, 80, 2);
        double carved = bed + (h - bed) * smooth(halfWidth, halfWidth + bank, d);
        return Math.min(h, carved);
    }
}
