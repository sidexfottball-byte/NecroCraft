import studio.osx2.necrocraft.PersonalSkill;

/** Compile with PersonalSkill.java and run directly; no Minecraft or test framework required. */
public class PersonalSkillLayoutCheck {
    private static void check(boolean value) {
        if (!value) throw new AssertionError("Invalid personal skill layout transition");
    }
    public static void main(String[] args) {
        int initial = PersonalSkill.DEFAULT_LAYOUT;
        check(PersonalSkill.validLayout(initial));
        check(PersonalSkill.at(initial,0) == PersonalSkill.CIRCLE);
        check(PersonalSkill.byId(-1) == null && PersonalSkill.byId(255) == null);
        check(!PersonalSkill.validLayout(1 | 1 << 4));
        check(PersonalSkill.at(10,0)==PersonalSkill.VOID_SENSE);
        check(!PersonalSkill.validLayout(11));
        int migrated = 0;
        for (int old = 0; old < 1 << 15; old++) {
            int asNew = PersonalSkill.migrateLayout(old);
            if (!PersonalSkill.validLayout(asNew)) continue;
            migrated++;
            for (int i = 0; i < PersonalSkill.SLOTS; i++) check(PersonalSkill.at(asNew,i) == PersonalSkill.byId((old >>> (3*i) & 7)-1));
        }
        check(migrated == 9276);
        int states = 0, transitions = 0;
        for (int layout = 0; layout < 1 << (4 * PersonalSkill.SLOTS); layout++) {
            if (!PersonalSkill.validLayout(layout)) continue;
            states++;
            for (int slot = 0; slot < PersonalSkill.SLOTS; slot++) {
                check(PersonalSkill.at(PersonalSkill.assign(layout, slot, null), slot) == null);
                for (PersonalSkill skill : PersonalSkill.values()) {
                    int after = PersonalSkill.assign(layout,slot,skill);
                    check(PersonalSkill.validLayout(after) && PersonalSkill.at(after,slot) == skill);
                    check(PersonalSkill.assign(after,slot,skill) == after);
                    for (int i=0;i<PersonalSkill.SLOTS;i++) if (i != slot) {
                        PersonalSkill before = PersonalSkill.at(layout,i);
                        check(PersonalSkill.at(after,i) == (before == skill ? PersonalSkill.at(layout,slot) : before));
                    }
                    transitions++;
                }
            }
        }
        System.out.println("Validated " + states + " layouts and " + transitions + " assignments/swaps, plus slot clearing and " + migrated + " legacy migrations.");
    }
}
