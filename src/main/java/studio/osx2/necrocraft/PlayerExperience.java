package studio.osx2.necrocraft;

/** The player's System XP. Soul progression and its wire format are unaffected. */
public final class PlayerExperience {
    public static final int MAX_LEVEL = 100;
    private static final int[] LEVEL_XP = new int[MAX_LEVEL + 1];

    static {
        for (int level = 1; level < MAX_LEVEL; ++level)
            LEVEL_XP[level + 1] = LEVEL_XP[level] + experienceForNextLevel(level);
    }

    private PlayerExperience() {}

    public static int experienceForNextLevel(int level) {
        if (level >= MAX_LEVEL) return 0;
        // Exact old thresholds through level 30; the later curve flattens at 250 XP per level.
        return level < 30 ? 10 + 5 * Math.max(1, level) : Math.min(250, 160 + 2 * (level - 30));
    }

    public static int levelAt(int experience) {
        int level = 1;
        while (level < MAX_LEVEL && experience >= LEVEL_XP[level + 1]) ++level;
        return level;
    }

    public static int experienceInLevel(int experience) {
        return cappedExperience(experience) - LEVEL_XP[levelAt(experience)];
    }

    static int cappedExperience(long experience) {
        return (int) Math.max(0, Math.min(LEVEL_XP[MAX_LEVEL], experience));
    }
}
