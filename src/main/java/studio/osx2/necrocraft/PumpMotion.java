package studio.osx2.necrocraft;

public final class PumpMotion {
    public static final int TURN = 22, DURATION = 30;
    private PumpMotion() {}

    public static float angle(float age, boolean opening) {
        float degrees = age < TURN ? 138 * ease(age / TURN) : 138 - 6 * ease((age - TURN) / (DURATION - TURN));
        return opening ? degrees : 132 - degrees;
    }

    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * t * (10 + t * (-15 + 6 * t));
    }
}
