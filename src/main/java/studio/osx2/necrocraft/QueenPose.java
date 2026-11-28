package studio.osx2.necrocraft;

public enum QueenPose {
    IDLE(0), BITE(14), SWEEP(20), AIM_LEAP(16), LEAP(22), EXPOSED(80),
    HARPOON(20), SCREAM(35), WEB(18), BROOD(20), RECOVER(12),
    WEB_SHOT(15), VENOM(15), COCOON(0), DODGE(15),
    BITE_STRIKE(8), SWEEP_STRIKE(10), LAND(10), SPIT_RECOIL(8), SHIELD_RECOIL(11), SHIELD_STEP(9),
    ACID_CHARGE(21), ACID_RELEASE(11), TOSS(24), TOSS_STRIKE(10),
    GRAB_WINDUP(30), GRAB_HOLD(88), GRAB_THROW(17), BLINK_WINDUP(16), BLINK_ARRIVAL(15), GRAB_CRUSH(14);

    public final int warningTicks;
    public static final int LEAP_LOCK_TICK = 5;
    public static final int SCREAM_ONSET_TICK = 4;
    public static final int GRAB_LIFT_TICKS = 16;
    public static final int GRAB_RELEASE_TICK = 4;
    public static final int GRAB_CRUSH_TICK = 6;

    QueenPose(int warningTicks) { this.warningTicks = warningTicks; }

    public int bossTicks() {
        if (this == SCREAM) return warningTicks;
        if (warningTicks == 0 || this == EXPOSED || this == AIM_LEAP || this == LEAP
                || this == SHIELD_RECOIL || this == SHIELD_STEP || this == GRAB_WINDUP || this == GRAB_THROW
                || this == BLINK_WINDUP || this == BLINK_ARRIVAL || this == GRAB_CRUSH) return warningTicks;
        if (this == GRAB_HOLD) return NecroCraftConfig.SPIDER_QUEEN.grabHoldTicks + 24;
        return Math.max(4, (int) (warningTicks / combatPace()));
    }

    static double combatPace() { return NecroCraftConfig.SPIDER_QUEEN.attackTempo * 1.18; }
}
