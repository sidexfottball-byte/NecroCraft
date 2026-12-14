package studio.osx2.necrocraft;

/** Health values are Minecraft HP, not hearts; timer uses monotonic overworld ticks. */
final class RuneRules {
    static final long SHADOW_CD = 20 * 60 * 5;
    private RuneRules() {}
    static boolean danger(float hp,float damage) {
        return hp > 0 && damage > 0 && hp - damage <= 1F;
    }
    static boolean recover(float hp,float maximum) {
        return hp > 0 && hp * 10F < maximum * 3F;
    }
    static boolean ready(long now,long deadline) {
        return now >= deadline;
    }
}
