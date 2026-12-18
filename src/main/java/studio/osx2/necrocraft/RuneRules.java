package studio.osx2.necrocraft;

/** Health values are Minecraft HP, not hearts; timer uses monotonic overworld ticks. */
final class RuneRules {
    static final long SHADOW_CD = 20 * 60 * 5, SHADOW_CD_INSERT = 20 * 60 * 3;
    private RuneRules() {}
    static boolean danger(float hp,float damage) {
        return hp > 0 && damage > 0 && hp - damage <= 1F;
    }
    static boolean recover(float hp,float maximum) {
        return hp > 0 && hp * 10F < maximum * 3F;
    }
    /** With the Recovery insert the circle opens below 40% health instead of 30%. */
    static boolean recover(float hp,float maximum,boolean insert) {
        return insert ? hp > 0 && hp * 10F < maximum * 4F : recover(hp,maximum);
    }
    static boolean ready(long now,long deadline) {
        return now >= deadline;
    }
}
