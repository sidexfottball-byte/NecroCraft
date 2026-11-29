package studio.osx2.necrocraft;

public enum PlayerUpgrade {
    LUCK, RESERVE, FLOW, UNBROKEN;

    public static final int MAX_RANK = 5;
    public static final int XP_COST = 5;
    public int maxRank() { return this == UNBROKEN ? 1 : MAX_RANK; }

    public int manaBonus(int rank) { return rank * 5; }
    public int regenerationTicks(int rank) { return 20 - rank * 2; }
}
