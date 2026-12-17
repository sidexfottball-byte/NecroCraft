package studio.osx2.necrocraft;

/** Pure plan; actual chunk access and score policy belong to the caller. */
final class RuneTemplePlacement {
    static final int SIZE = 160, LOW = 70, HIGH = 89, MAX_PROBES = 80;
    private static final int WIDTH = HIGH - LOW + 1;
    private static final int[] RUNES = {4, 5, 6, 7, 8, 9, 12, 15};
    private static final long META = 0x6e18a933d5ca11e3L, POS = 0x1e415d1cfb3c6f91L;
    interface Biomes { int score(int meta, int cx, int cz); }
    static final class Candidate {
        final int cx, cz, meta;
        Candidate(int cx, int cz, int meta) { this.cx = cx; this.cz = cz; this.meta = meta; }
    }
    private RuneTemplePlacement() {}
    static int cellForChunk(int chunk) { return Math.floorDiv(chunk, SIZE); }
    static boolean nearBand(int chunk) {
        int local = Math.floorMod(chunk, SIZE);
        return local >= LOW && local <= HIGH + 1;
    }
    static int meta(long seed, int cellX, int cellZ) {
        int[] permutation = RUNES.clone();
        long state = seed ^ META;
        for (int i = permutation.length - 1; i > 0; i--) {
            state = next(state);
            int j = index(state, i + 1);
            int old = permutation[i];
            permutation[i] = permutation[j];
            permutation[j] = old;
        }
        // Every touched cell (including diagonals) uses a different, disjoint pair.
        int group = (cellX & 1) | ((cellZ & 1) << 1);
        return permutation[group * 2 + (int) (hash(seed ^ META, cellX, cellZ) & 1L)];
    }
    static Candidate pick(long seed, int cellX, int cellZ, Biomes biomes) {
        long west = (long) cellX * SIZE + LOW, north = (long) cellZ * SIZE + LOW;
        int[] slots = new int[WIDTH * WIDTH];
        for (int i = 0; i < slots.length; i++) slots[i] = i;
        long state = hash(seed ^ POS, cellX, cellZ);
        int rune = meta(seed, cellX, cellZ), bestScore = -1;
        Candidate best = null;
        long bestTie = 0;
        // Pick 80 distinct locations without replacement; unsigned hash makes ties order-independent.
        for (int i = 0; i < MAX_PROBES; i++) {
            state = next(state);
            int j = i + index(state, slots.length - i), slot = slots[j];
            slots[j] = slots[i];
            slots[i] = slot;
            long x = west + slot % WIDTH, z = north + slot / WIDTH;
            if (x < Integer.MIN_VALUE || x >= Integer.MAX_VALUE
                    || z < Integer.MIN_VALUE || z >= Integer.MAX_VALUE) continue;
            int cx = (int) x, cz = (int) z;
            int score = biomes.score(rune, cx, cz);
            if (score < 0) continue;
            long tie = hash(seed ^ POS ^ META, cx, cz);
            if (best == null || score > bestScore || score == bestScore
                    && (Long.compareUnsigned(tie, bestTie) < 0
                    || tie == bestTie && (cx < best.cx || cx == best.cx && cz < best.cz))) {
                best = new Candidate(cx, cz, rune);
                bestScore = score;
                bestTie = tie;
            }
        }
        return best;
    }
    private static long hash(long seed, int x, int z) {
        return mix(seed ^ (((long) x << 32) | Integer.toUnsignedLong(z)));
    }
    private static long next(long state) { return mix(state + 0x9e3779b97f4a7c15L); }
    private static int index(long state, int limit) { return (int) Long.remainderUnsigned(state, limit); }
    private static long mix(long x) {
        x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
        x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
        return x ^ (x >>> 31);
    }
}
