package studio.osx2.necrocraft;

public enum QueenPose {
    IDLE(0), BITE(14), SWEEP(20), AIM_LEAP(16), LEAP(22), EXPOSED(80),
    HARPOON(20), SCREAM(35), WEB(18), BROOD(20), RECOVER(12),
    WEB_SHOT(15), VENOM(15), COCOON(0), DODGE(15),
    BITE_STRIKE(8), SWEEP_STRIKE(10), LAND(10), SPIT_RECOIL(8), SHIELD_RECOIL(11), SHIELD_STEP(9),
    ACID_CHARGE(21), ACID_RELEASE(11), TOSS(24), TOSS_STRIKE(10),
    GRAB_WINDUP(30), GRAB_HOLD(80), GRAB_THROW(17), BLINK_WINDUP(16), BLINK_ARRIVAL(15), GRAB_CRUSH(14),
    CLAW_WINDUP(9), CLAW_STRIKE(8), RUIN_WINDUP(27), RUIN_STRIKE(13),
    WALL_PREP(14), WALL_LEAP(36), WALL_PERCH(0), WALL_SCUTTLE(30), WALL_SPIT(22), WALL_RETURN(36), WALL_BRACE(14),
    STONE_DORMANT(0), STONE_WAKE(30), STONE_CURL(11), STONE_ROLL(25),
    STONE_CAGE_PREP(10), STONE_CAGE(42), STONE_SWEEP_PREP(9), STONE_SWEEP(12),
    STONE_SLING(38), STONE_RELEASE(10), STONE_DIG(8), STONE_HIDDEN(10), STONE_EMERGE(12), STONE_STAGGER(23),
    STONE_GLOOM(11), STONE_VEIL(25), TAME_DIZZY(100), TAME_BUCK(200), STONE_QUAKE(27);

    public static final int STONE_WAKE_THROW = 23;
    public static final int STONE_EMERGE_HIT = 2;
    public static final int STONE_QUAKE_HIT = 10;

    public static float stoneRise(float elapsed, int duration) {
        float progress = Math.max(0, Math.min(1, elapsed / Math.max(1, duration)));
        return progress * progress * (3 - 2 * progress);
    }

    public final int warningTicks;
    public static final int LEAP_LOCK_TICK = 5;
    public static final int SCREAM_ONSET_TICK = 4;
    public static final int GRAB_LIFT_TICKS = 16;
    public static final int GRAB_RELEASE_TICK = 4;
    public static final int GRAB_CRUSH_TICK = 6;
    public static final int CLAW_IMPACT_TICK = 2;
    public static final int RUIN_IMPACT_TICK = 3;

    QueenPose(int warningTicks) { this.warningTicks = warningTicks; }

    public int bossTicks() {
        if (this == SCREAM) return warningTicks;
        if (warningTicks == 0 || this == EXPOSED || this == AIM_LEAP || this == LEAP
                || this == SHIELD_RECOIL || this == SHIELD_STEP || this == GRAB_WINDUP || this == GRAB_THROW
                || this == BLINK_WINDUP || this == BLINK_ARRIVAL || this == GRAB_CRUSH
                || this == CLAW_WINDUP || this == CLAW_STRIKE || this == RUIN_WINDUP || this == RUIN_STRIKE) {
            return warningTicks;
        }
        if (this == GRAB_HOLD) return QueenGrapple.durationTicks();
        return Math.max(4, (int) (warningTicks / combatPace()));
    }

    static double combatPace() { return NecroCraftConfig.SPIDER_QUEEN.attackTempo * 1.18; }
}
