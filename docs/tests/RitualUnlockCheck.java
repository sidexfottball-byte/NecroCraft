package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.PersonalSkill;

public final class RitualUnlockCheck {
    public static void main(String[] args) {
        RitualUnlocks unlocks = new RitualUnlocks();
        int circle = PersonalSkill.CIRCLE.bit(), blood = PersonalSkill.BLOOD.bit(), slash = PersonalSkill.SLASH.bit();
        check(unlocks.update(circle),0);
        check(unlocks.update(circle|blood|slash),blood|slash);
        check(unlocks.update(circle|blood|slash),0);
        check(unlocks.update(circle),0);
        check(unlocks.update(circle|blood|slash),0);
        unlocks.reset();
        check(unlocks.update(0),0);
        check(unlocks.update(circle),circle);
        System.out.println("Ritual notices: initial sync silent, new unlocks once, duplicates suppressed, reconnect resets baseline.");
    }

    private static void check(int actual,int expected) {
        if (actual != expected) throw new AssertionError(actual+" != "+expected);
    }
}
