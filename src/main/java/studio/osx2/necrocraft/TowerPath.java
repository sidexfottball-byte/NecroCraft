package studio.osx2.necrocraft;

import java.util.Random;

/**
 * "Path of souls": a four by four floor in the Necromancer's tower. The player starts on the marked tile and has to
 * walk over every free tile exactly once; a tile that has been left rises into a pillar behind the walker. Some tiles
 * are blocked. A board is only used when it has a full route, and when that route is hard to find by feel.
 */
final class TowerPath {
    static final int SIDE = 4, CELLS = SIDE * SIDE;
    enum Step { WRONG_START, OUT, REVISIT, NEW }

    final int blocked, start;
    final int[] solution;
    private int visited;

    private TowerPath(int blocked, int start, int[] solution) {
        this.blocked = blocked;
        this.start = start;
        this.solution = solution;
    }

    /** A board that depends only on the seed. */
    static TowerPath create(long seed) {
        Random random = new Random(seed ^ 0x5041544CL);
        for (int attempt = 0; attempt < 4000; attempt++) {
            int blocked = 0;
            int count = 2 + random.nextInt(3);
            while (Integer.bitCount(blocked) < count) blocked |= 1 << random.nextInt(CELLS);
            int start = random.nextInt(SIDE);
            if ((blocked >> start & 1) != 0) continue;
            int routes = countRoutes(blocked, start, 9);
            if (routes < 1 || routes > 8) continue;
            return new TowerPath(blocked, start, solve(blocked, start));
        }
        // A plain snake always works.
        int[] snake = new int[CELLS];
        for (int i = 0; i < CELLS; i++) snake[i] = i / SIDE % 2 == 0 ? i : i / SIDE * SIDE + SIDE - 1 - i % SIDE;
        return new TowerPath(0, 0, snake);
    }

    static int x(int tile) { return tile % SIDE; }
    static int z(int tile) { return tile / SIDE; }

    static int tile(int x, int z) { return x < 0 || z < 0 || x >= SIDE || z >= SIDE ? -1 : z * SIDE + x; }

    int free() { return ((1 << CELLS) - 1) & ~blocked; }
    int visited() { return visited; }
    boolean isBlocked(int tile) { return tile >= 0 && (blocked >> tile & 1) != 0; }
    boolean isVisited(int tile) { return tile >= 0 && (visited >> tile & 1) != 0; }
    boolean complete() { return visited == free(); }
    void restore(int mask) { visited = mask & free(); }
    void reset() { visited = 0; }

    /** Records that the walker stepped on {@code tile}. */
    Step enter(int tile) {
        if (tile < 0 || isBlocked(tile)) return Step.OUT;
        if (isVisited(tile)) return Step.REVISIT;
        if (visited == 0 && tile != start) return Step.WRONG_START;
        visited |= 1 << tile;
        return Step.NEW;
    }

    private static int[] solve(int blocked, int start) {
        int total = CELLS - Integer.bitCount(blocked);
        int[] path = new int[total];
        path[0] = start;
        return extend(blocked, 1 << start, path, 1, total) ? path : null;
    }

    private static boolean extend(int blocked, int visited, int[] path, int length, int total) {
        if (length == total) return true;
        int last = path[length - 1];
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int next = tile(x(last) + d[0], z(last) + d[1]);
            if (next < 0 || (blocked >> next & 1) != 0 || (visited >> next & 1) != 0) continue;
            path[length] = next;
            if (extend(blocked, visited | 1 << next, path, length + 1, total)) return true;
        }
        return false;
    }

    /** Number of full routes from {@code start}, counting up to {@code limit}. */
    static int countRoutes(int blocked, int start, int limit) {
        int total = CELLS - Integer.bitCount(blocked);
        return count(blocked, 1 << start, start, 1, total, limit);
    }

    private static int count(int blocked, int visited, int last, int length, int total, int limit) {
        if (length == total) return 1;
        int found = 0;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int next = tile(x(last) + d[0], z(last) + d[1]);
            if (next < 0 || (blocked >> next & 1) != 0 || (visited >> next & 1) != 0) continue;
            found += count(blocked, visited | 1 << next, next, length + 1, total, limit - found);
            if (found >= limit) return found;
        }
        return found;
    }
}
