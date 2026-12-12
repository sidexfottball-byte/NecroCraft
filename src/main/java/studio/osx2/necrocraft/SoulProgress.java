package studio.osx2.necrocraft;

public final class SoulProgress {
    public static final int MAX_LEVEL = 30;
    public static final int SKILL_COUNT = 5;
    public static final int MAX_RANK = 6;
    public static final int VITALITY=5, POWER=6, WARD=7, AGILITY=8, BREATH=9, NODE_COUNT=10;
    private static final int[] SKILL_LEVELS = {1, 5, 10, 15, 20};
    private static final int[] LEVEL_EXPERIENCE = new int[MAX_LEVEL + 1];

    static {
        for (int level = 1; level < MAX_LEVEL; level++) {
            LEVEL_EXPERIENCE[level + 1] = LEVEL_EXPERIENCE[level] + experienceForNextLevel(level);
        }
    }

    /**
     * The skills and the characteristics of servants are being made anew (13 December 2026). Until then no node counts and
     * none can be raised; the ranks already bought stay in the saves untouched. The parrot's scout is the one exception,
     * free at its first rank: see {@link ServantSkill#unlockedRank}.
     */
    public static final boolean REDOING = true;

    public static final SoulProgress EMPTY = new SoulProgress(0, new int[NODE_COUNT]);

    private final int experience;
    private final int[] ranks;

    private SoulProgress(int experience, int[] ranks) {
        this.experience = experience;
        this.ranks = ranks;
    }

    public static int experienceForNextLevel(int level) {
        return level >= MAX_LEVEL ? 0 : 10 + 5 * level;
    }

    public static int levelAt(int experience) {
        int level = 1;
        while (level < MAX_LEVEL && experience >= LEVEL_EXPERIENCE[level + 1]) {
            level++;
        }
        return level;
    }

    public static int experienceInLevel(int experience) {
        return experience - LEVEL_EXPERIENCE[levelAt(experience)];
    }

    static int cappedExperience(long experience) {
        return (int) Math.max(0, Math.min(LEVEL_EXPERIENCE[MAX_LEVEL], experience));
    }

    public static int requiredLevel(int skill) {
        return skill < SKILL_COUNT ? SKILL_LEVELS[skill] : skill == BREATH ? 5 : 1;
    }

    public static int maxRank(int node) { return node < SKILL_COUNT ? MAX_RANK : node == BREATH ? 3 : 4; }
    public static int cost(int node) { return node == BREATH ? 2 : 1; }

    public int experience() {
        return experience;
    }

    public int level() {
        return levelAt(experience);
    }

    public int rank(int skill) {
        return REDOING ? 0 : ranks[skill];
    }

    /** The thief keeps its three tricks (smoke, chests, things) while the rest is redone: free at the first rank. */
    public int thiefRank(int skill) {
        return REDOING ? (skill < 3 ? 1 : 0) : ranks[skill];
    }

    public int freePoints() {
        int points = level();
        for (int i=0;i<ranks.length;i++) {
            points -= ranks[i]*cost(i);
        }
        return points;
    }

    public boolean canRaise(int skill) {
        return !REDOING && skill >= 0 && skill < NODE_COUNT && level() >= requiredLevel(skill)
                && ranks[skill] < maxRank(skill) && freePoints() >= cost(skill);
    }

    SoulProgress raise(int skill) {
        if (!canRaise(skill)) {
            return this;
        }
        int[] next = ranks.clone();
        next[skill]++;
        return new SoulProgress(experience, next);
    }

    SoulProgress gain(int amount) {
        int next = cappedExperience((long) experience + Math.max(0, amount));
        return next == experience ? this : new SoulProgress(next, ranks);
    }

    int[] savedRanks() {
        return ranks.clone();
    }

    static SoulProgress restore(int experience, int[] savedRanks) {
        int xp = cappedExperience(experience);
        int level = levelAt(xp);
        int remaining = level;
        int[] ranks = new int[NODE_COUNT];
        for (int skill = 0; skill < Math.min(savedRanks.length, NODE_COUNT); skill++) {
            if (level >= requiredLevel(skill)) {
                ranks[skill] = Math.max(0, Math.min(remaining/cost(skill), Math.min(maxRank(skill), savedRanks[skill])));
                remaining -= ranks[skill]*cost(skill);
            }
        }
        return new SoulProgress(xp, ranks);
    }
}
