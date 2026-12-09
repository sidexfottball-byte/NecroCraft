package studio.osx2.necrocraft;

/** Passive boons. They are no longer bought: points of the characteristics give them; ranks bought earlier stay. */
public enum PlayerUpgrade {
    LUCK, RESERVE, FLOW, UNBROKEN;

    public static final int MAX_RANK = 5;
    private static final int POINTS_PER_RANK = 8;

    /** The rank that the points of a characteristic give. */
    public static int rankFrom(int points) { return Math.min(MAX_RANK, points / POINTS_PER_RANK); }
    public int maxRank() { return this == UNBROKEN ? 1 : MAX_RANK; }

    public int manaBonus(int rank) { return rank * 5; }
    public int regenerationTicks(int rank) { return 20 - rank * 2; }
}
