package studio.osx2.necrocraft;

/**
 * Local coordinates for the experimental upper crown. Integer pairs are the
 * centres of successive 3×3 landings, one block of rise at each step.
 * The layout is mirrored with the tower, not with the entrance portal.
 */
final class NecromancerCrownPlan {
    static final int ROOF = 16, DECK = 18, TOP = 23;
    static final double INNER = 18.6, OUTER = 20;
    static final int HATCH_MIN_X = -12, HATCH_MAX_X = -4, HATCH_Z = 4;
    static final int DECK_MIN_X = 3, DECK_MAX_X = 17, DECK_Z = 6;
    static final int SHAFT_X = -8, HOME_X = 10;

    static final int[][] LANDINGS = {
        {4, -8},
        {8, -8},
        {12, -8},
        {12, -4},
        {12, 0},
        {12, 4},
        {12, 8},
        {8, 8},
        {4, 8},
        {0, 8},
        {-4, 8},
        {-8, 8},
        {-11, 7},
        {-11, 3},
        {-11, 0},
        {-7, 0},
        {-3, 0},
        {1, 0},
    };

    static boolean hatch(int x, int z) {
        return x >= HATCH_MIN_X && x <= HATCH_MAX_X && Math.abs(z) <= HATCH_Z;
    }

    static boolean deck(int x, int z) {
        return x >= DECK_MIN_X && x <= DECK_MAX_X && Math.abs(z) <= DECK_Z;
    }

    static boolean handoff(int x, int z) {
        return x == DECK_MIN_X && Math.abs(z) <= 1;
    }

    private NecromancerCrownPlan() {}
}
