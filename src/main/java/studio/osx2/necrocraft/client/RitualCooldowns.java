package studio.osx2.necrocraft.client;

import java.util.Arrays;
import studio.osx2.necrocraft.PersonalSkill;

/** Display estimate only; the server still decides whether a cast succeeds. */
final class RitualCooldowns {
    private static final int PULSE_TICKS = 12;
    private final int[] left = new int[PersonalSkill.values().length];
    private final int[] pulse = new int[left.length];

    void reset() { Arrays.fill(left, 0); Arrays.fill(pulse, 0); }

    void sync(int[] snapshot) {
        for (int i = 0; i < left.length; i++) set(i, snapshot[i]);
    }

    void tick() {
        for (int i = 0; i < left.length; i++) {
            if (pulse[i] > 0) pulse[i]--;
            if (left[i] > 0) set(i, left[i] - 1);
        }
    }

    private void set(int i, int ticks) {
        if (left[i] > 0 && ticks == 0) pulse[i] = PULSE_TICKS;
        else if (ticks > 0) pulse[i] = 0;
        left[i] = ticks;
    }

    int seconds(PersonalSkill skill) { return (left[skill.ordinal()] + 19) / 20; }

    float filled(PersonalSkill skill, float partial) {
        int ticks = left[skill.ordinal()];
        return ticks == 0 ? 1 : Math.max(0, 1 - (ticks - partial) / (20F * skill.seconds));
    }

    float glow(PersonalSkill skill, float partial) {
        float f = Math.max(0, (pulse[skill.ordinal()] - partial) / PULSE_TICKS);
        return f * f;
    }
}
