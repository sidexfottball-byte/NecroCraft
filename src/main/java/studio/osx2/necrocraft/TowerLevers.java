package studio.osx2.necrocraft;

/**
 * The hourglass chamber of the Necromancer's tower: four levers that each hold for a while after they are pulled. All
 * four must be on at the same moment. Pulling a lever while the lever opposite to it is on cuts that one short, so the
 * order of the pulls and the running between the levers decide whether the hourglass can be filled.
 */
final class TowerLevers {
    static final int COUNT = 4;
    /** Ticks a pulled lever holds. */
    static final int HOLD = 150;
    /** Hold time in the wide tower, where the levers are further apart. */
    static final int BIG_HOLD = 215;
    /** Ticks taken off the opposite lever when a lever is pulled while it is on. */
    static final int PENALTY = 55;
    /** Local positions (x, z) of the levers on the walls of the chamber. */
    static final int[][] POSITIONS = {{6, 0}, {3, 5}, {-3, 5}, {-6, 0}};
    /** Positions in the wide tower. */
    static final int[][] BIG_POSITIONS = {{10, 0}, {5, 9}, {-5, 9}, {-10, 0}};

    private final long[] until = new long[COUNT];
    final int hold;

    TowerLevers() { this(HOLD); }

    TowerLevers(int hold) { this.hold = hold; }

    boolean active(int lever, long now) { return until[lever] > now; }

    boolean all(long now) {
        for (int i = 0; i < COUNT; i++) if (!active(i, now)) return false;
        return true;
    }

    int remaining(int lever, long now) { return (int) Math.max(0, until[lever] - now); }

    /** Pulls a lever; returns true when all four are on. */
    boolean pull(int lever, long now) {
        until[lever] = now + hold;
        int opposite = (lever + 2) % COUNT;
        if (active(opposite, now)) until[opposite] = Math.max(now + 1, until[opposite] - PENALTY);
        return all(now);
    }

    void reset() { java.util.Arrays.fill(until, 0); }

    long[] state() { return until.clone(); }

    void restore(long[] saved) {
        for (int i = 0; i < COUNT; i++) until[i] = i < saved.length ? saved[i] : 0;
    }

    /** Ticks needed to walk and pull from one lever to the next. */
    static int travel(int from, int to) { return travel(POSITIONS, from, to); }

    static int travel(int[][] spots, int from, int to) {
        double dx = spots[from][0] - spots[to][0], dz = spots[from][1] - spots[to][1];
        return (int) Math.ceil(Math.sqrt(dx * dx + dz * dz) / .24) + 6;
    }

    /** Whether pulling the levers in this order, running as fast as a player can, fills the hourglass. */
    static boolean feasible(int[] order) { return feasible(POSITIONS, HOLD, order); }

    static boolean feasible(int[][] spots, int hold, int[] order) {
        TowerLevers levers = new TowerLevers(hold);
        long now = 0;
        boolean done = levers.pull(order[0], now);
        for (int i = 1; i < order.length; i++) {
            now += travel(spots, order[i - 1], order[i]);
            done = levers.pull(order[i], now);
        }
        return done;
    }

    /** Number of the 24 possible orders that work. */
    static int solutions() { return solutions(POSITIONS, HOLD); }

    static int solutions(int[][] spots, int hold) {
        int count = 0;
        for (int a = 0; a < COUNT; a++) for (int b = 0; b < COUNT; b++) for (int c = 0; c < COUNT; c++) for (int d = 0; d < COUNT; d++) {
            if (a == b || a == c || a == d || b == c || b == d || c == d) continue;
            if (feasible(spots, hold, new int[]{a, b, c, d})) count++;
        }
        return count;
    }
}
