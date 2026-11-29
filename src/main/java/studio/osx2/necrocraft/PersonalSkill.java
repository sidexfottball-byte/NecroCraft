package studio.osx2.necrocraft;

public enum PersonalSkill {
    CIRCLE("circle", 12, 30, 0xffc58bce), CLEANSE("cleanse", 15, 35, 0xffe9bf73),
    EXCHANGE("exchange", 18, 25, 0xffa484eb), BLOOD("blood", 18, 28, 0xffe36f72),
    DOMAIN("domain", 25, 45, 0xffedac58), SLASH("slash", 28, 60, 0xffaccbed),
    DECOY("decoy", 26, 48, 0xff9291d6), KNIFE("knife", 14, 10, 0xffca8aff), STEP("step", 11, 9, 0xff8bb6fc),
    VOID_SENSE("void_sense", 10, 14, 0xffdb96ff);

    public static final int SLOTS = 5, DEFAULT_LAYOUT = migrateLayout(1 | 2 << 3 | 3 << 6 | 4 << 9 | 5 << 12);
    private static final PersonalSkill[] VALUES = values();
    public final String id;
    public final int cost, seconds, color;

    PersonalSkill(String id, int cost, int seconds, int color) {
        this.id = id;
        this.cost = cost;
        this.seconds = seconds;
        this.color = color;
    }

    public int bit() { return 1 << ordinal(); }
    public static int mask() { return (1 << VALUES.length) - 1; }
    public String nameKey() { return "necrocraft.ritual." + id; }
    public String goalKey() { return nameKey() + ".goal"; }

    public static PersonalSkill byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : null; }
    public static PersonalSkill at(int layout, int slot) {
        return slot >= 0 && slot < SLOTS ? byId((layout >>> (4 * slot) & 15) - 1) : null;
    }
    public static int assign(int layout, int slot, PersonalSkill skill) {
        if (slot < 0 || slot >= SLOTS) return layout;
        if (skill == null) return put(layout, slot, null);
        PersonalSkill old = at(layout, slot);
        if (old == skill) return layout;
        for (int i = 0; i < SLOTS; i++) {
            if (at(layout, i) == skill) layout = put(layout, i, old);
        }
        return put(layout, slot, skill);
    }
    private static int put(int layout, int slot, PersonalSkill skill) {
        int shift = 4 * slot;
        return (layout & ~(15 << shift)) | ((skill == null ? 0 : skill.ordinal() + 1) << shift);
    }
    public static int migrateLayout(int old) {
        if (old < 0 || old >= 1 << 15) return -1;
        int layout = 0;
        for (int i = 0; i < SLOTS; i++) layout |= (old >>> (3 * i) & 7) << (4 * i);
        return layout;
    }
    public static boolean validLayout(int layout) {
        if (layout < 0 || layout >= (1 << (4 * SLOTS))) return false;
        int seen = 0;
        for (int i = 0; i < SLOTS; i++) {
            PersonalSkill skill = at(layout, i);
            if (skill == null) {
                if ((layout >>> (4 * i) & 15) != 0) return false;
                continue;
            }
            if ((seen & skill.bit()) != 0) return false;
            seen |= skill.bit();
        }
        return true;
    }
}
