package studio.osx2.necrocraft;

import javax.annotation.Nullable;

public enum LairPortalKind {
    STANDARD(null, 0x54B0FC),
    CRIMSON(QueenVariant.CRIMSON, 0xF24747),
    PLAGUE(QueenVariant.PLAGUE, 0xACE62E),
    VOID(QueenVariant.VOID, 0xAB63F5),
    ABYSS(QueenVariant.ABYSS, 0xD8E1F3);

    private static final LairPortalKind[] KINDS = values();

    @Nullable final QueenVariant variant;
    final String id;
    public final int color;

    LairPortalKind(@Nullable QueenVariant variant, int color) {
        this.variant = variant;
        this.id = variant == null ? "standard" : variant.id;
        this.color = color;
    }

    public String nameKey() {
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
