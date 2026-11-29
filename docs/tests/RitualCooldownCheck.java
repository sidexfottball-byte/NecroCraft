package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.PersonalSkill;

public final class RitualCooldownCheck {
    public static void main(String[] args) {
        for (PersonalSkill skill : PersonalSkill.values()) {
            RitualCooldowns timers = new RitualCooldowns();
            int[] snapshot = new int[PersonalSkill.values().length];
            int slot = skill.ordinal();
            int full = 20 * skill.seconds;
            snapshot[slot] = full;
            timers.sync(snapshot);
            check(timers.seconds(skill) == skill.seconds && timers.filled(skill,0) == 0);
            check(timers.filled(skill,.5F) > 0 && timers.glow(skill,0) == 0);
            for (PersonalSkill other : PersonalSkill.values()) if (skill != other) check(timers.seconds(other) == 0);
            for (int i = 1; i < full; i++) timers.tick();
            check(timers.seconds(skill) == 1 && timers.filled(skill,.5F) < 1);
            timers.tick();
            check(timers.seconds(skill) == 0 && timers.filled(skill,0) == 1 && timers.glow(skill,0) == 1);
            snapshot[slot] = 0;
            timers.tick();
            timers.sync(snapshot);
            check(timers.glow(skill,0) < 1 && timers.glow(skill,0) > 0);
            snapshot[slot] = 42;
            timers.sync(snapshot);
            check(timers.seconds(skill) == 3 && timers.glow(skill,0) == 0);
            timers.reset();
            check(timers.filled(skill,0) == 1 && timers.glow(skill,0) == 0);
        }
        System.out.println("All " + PersonalSkill.values().length + " cooldowns: sync, rounding, independence, interpolation, ready pulse and reset verified.");
    }

    private static void check(boolean result) {
        if (!result) throw new AssertionError("Unexpected ritual cooldown state");
    }
}
