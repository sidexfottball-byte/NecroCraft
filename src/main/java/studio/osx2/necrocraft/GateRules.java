package studio.osx2.necrocraft;

/** The numbers and the floor plan of the gates; no world code, so both sides and the checks can use it. */
public final class GateRules {
    public static final int COUNT = 6;
    public static final String[] LETTERS = {"E", "D", "C", "B", "A", "S"};
    public static final int[] COLORS = {0x8fd6ff, 0x6fe39a, 0xffe066, 0xff9f43, 0xff5c6c, 0xb56bff};
    /** Player level needed to step inside. */
    public static final int[] LEVELS = {1, 5, 10, 15, 20, 25};
    /** Minutes until the break. */
    public static final int[] MINUTES = {40, 40, 35, 35, 30, 30};
    public static final int[] EXPERIENCE = {40, 70, 120, 180, 260, 400};
    private static final int[] HALLS = {1, 1, 2, 2, 3, 3};

    /** The floor block and the room height inside every gate. */
    public static final int FLOOR = 64, CEILING = 84, SPACING = 512;

    /** The gates of this rank belong to the goblins and their king. */
    public static final int GOBLIN = 2;

    private GateRules() {}

    public static int clamp(int rank) { return Math.max(0, Math.min(COUNT - 1, rank)); }

    /** The strongest rank a player of this level may enter. */
    public static int highest(int level) {
        int rank = 0;
        while (rank < COUNT - 1 && level >= LEVELS[rank + 1]) rank++;
        return rank;
    }

    /** The rank of a gate that opens by itself: exactly the strongest the player can take, never a lower or a higher one. */
    public static int roll(int level, int percent) {
        return highest(level);
    }

    /**
     * Rooms along +Z as {first z, last z, half width} of the inside: the lobby, the fighting halls and the boss room.
     * Neighbours share one wall at "last z + 1", which holds the door.
     */
    public static int[][] rooms(int rank) {
        int halls = HALLS[clamp(rank)];
        int[][] rooms = new int[halls + 2][];
        rooms[0] = new int[]{0, 18, 12};
        for (int i = 1; i < rooms.length; i++) {
            boolean boss = i == rooms.length - 1;
            int from = rooms[i - 1][1] + 2;
            rooms[i] = new int[]{from, from + (boss ? 60 : 50), boss ? 30 : 24};
        }
        return rooms;
    }

    /** Exact interior of a hall, including the area reached through the doorway. */
    public static boolean insideRoom(int instance, int[] room, double x, double y, double z) {
        return x >= (double) instance * SPACING - room[2] && x < (double) instance * SPACING + room[2] + 1
                && y >= FLOOR + 1 && y < CEILING
                && z >= room[0] + 1 && z < room[1] + 1;
    }

    /** Which gate a block of the gate dimension belongs to. */
    public static int instanceAt(double x) { return Math.floorDiv((int) Math.floor(x) + SPACING / 2, SPACING); }
}
