package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure plan; actual chunk access and score policy belong to the caller.
 * Every cell has one temple zone (a square of chunks) and a ranked list of spots inside it: the builder takes the first
 * spot whose ground really suits the temple, so one bad lake or cliff no longer cancels the whole cell.
 */
final class RuneTemplePlacement {
    static final int SIZE = 128, LOW = 40, HIGH = 79, MAX_PROBES = 400;
    private static final int WIDTH = HIGH - LOW + 1;
    /** Only runes that have a temple: blood, thunder, frost, flame, thorns, shadow. */
    private static final int[] RUNES = {4, 6, 7, 8, 9, 15};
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
        // A chessboard of two disjoint sets of three: cells that share an edge never get the same rune.
        int group = (cellX + cellZ) & 1;
        return permutation[group * 3 + index(hash(seed ^ META, cellX, cellZ), 3)];
    }
    /** The best spot of the cell, or null when nothing in it is usable. */
    static Candidate pick(long seed, int cellX, int cellZ, Biomes biomes) {
        List<Candidate> all = pickAll(seed, cellX, cellZ, biomes);
        return all.isEmpty() ? null : all.get(0);
    }
    /** Every usable probe of the cell, best first. */
    static List<Candidate> pickAll(long seed, int cellX, int cellZ, Biomes biomes) {
        long west = (long) cellX * SIZE + LOW, north = (long) cellZ * SIZE + LOW;
        int[] slots = new int[WIDTH * WIDTH];
        for (int i = 0; i < slots.length; i++) slots[i] = i;
        long state = hash(seed ^ POS, cellX, cellZ);
        int rune = meta(seed, cellX, cellZ);
        List<Candidate> found = new ArrayList<>();
        List<long[]> rank = new ArrayList<>(); // {score, tie, index}
        // Pick distinct locations without replacement; unsigned hash makes ties order-independent.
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
            rank.add(new long[] {score, hash(seed ^ POS ^ META, cx, cz), found.size()});
            found.add(new Candidate(cx, cz, rune));
        }
        rank.sort((a, b) -> {
            if (a[0] != b[0]) return a[0] > b[0] ? -1 : 1;
            int byTie = Long.compareUnsigned(a[1], b[1]);
            if (byTie != 0) return byTie;
            Candidate p = found.get((int) a[2]), q = found.get((int) b[2]);
            return p.cx != q.cx ? Integer.compare(p.cx, q.cx) : Integer.compare(p.cz, q.cz);
        });
        List<Candidate> ordered = new ArrayList<>(found.size());
        for (long[] r : rank) ordered.add(found.get((int) r[2]));
        return ordered;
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