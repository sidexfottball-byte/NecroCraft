package studio.osx2.necrocraft;

import javax.annotation.Nullable;

public enum LairPortalKind {
    STANDARD(null, 0x54B0FC, 0, "standard"),
    CRIMSON(QueenVariant.CRIMSON, 0xF24747, 0, "crimson"),
    PLAGUE(QueenVariant.PLAGUE, 0xACE62E, 3, "plague"),
    VOID(QueenVariant.VOID, 0xAB63F5, 4, "void"),
    ABYSS(QueenVariant.ABYSS, 0xD8E1F3, 4, "abyss"),
    NECROMANCER(null, 0x7A5CC8, 3, "necromancer");

    private static final LairPortalKind[] KINDS = values();
    /**
     * The portals that open by themselves, in turn. The old Crimson lair (STANDARD) is the only Crimson one: the buried Crimson
     * lair is no longer offered.
     */
    static final LairPortalKind[] NATURAL = {STANDARD, PLAGUE, NECROMANCER, ABYSS, VOID};

    @Nullable final QueenVariant variant;
    final String id;
    public final int color;
    private final int rank;

    LairPortalKind(@Nullable QueenVariant variant, int color, int rank, String id) {
        this.variant = variant;
        this.id = id;
        this.color = color;
        this.rank = rank;
    }

    /** The gate rank of what waits behind it: Crimson E, Plague and the Necromancer B, the Grey and the Void Queens A. */
    public int rank() { return rank; }

    public static int rankOf(QueenVariant variant) {
        switch (variant) {
            case PLAGUE: return 3;
            case ABYSS:
            case VOID: return 4;
            default: return 0;
        }
    }

    /** Where this kind's lair stands in the world of the lairs, along the row. */
    int slot() { return ordinal() * LairWorld.SPACING; }

    public String nameKey() {
        if (this == NECROMANCER) return "necrocraft.lair_portal.necromancer";
        return variant == null ? "necrocraft.lair_portal.standard" : variant.nameKey();
    }

    static String[] commandIds() {
        String[] ids = new String[KINDS.length];
        for (int i = 0; i < KINDS.length; i++) ids[i] = KINDS[i].id;
        return ids;
    }

    LairPortalKind next() { return KINDS[(ordinal() + 1) % KINDS.length]; }

    public static LairPortalKind fromOrdinal(int index) {
        return index >= 0 && index < KINDS.length ? KINDS[index] : STANDARD;
    }

    public static LairPortalKind byId(String id) {
        for (LairPortalKind kind : KINDS) if (kind.id.equals(id)) return kind;
        return STANDARD;
    }
}