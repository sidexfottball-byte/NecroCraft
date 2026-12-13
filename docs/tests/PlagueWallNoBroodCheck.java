package studio.osx2.necrocraft;

/** Focused check for a wall intermission that no longer depends on summoned enemies. */
public final class PlagueWallNoBroodCheck {
    public static void main(String[] args) {
        for (int tick = 0; tick < PlagueWallFight.RETURN_BY; tick++) {
            if (PlagueWallFight.shouldReturn(tick, false, false)
                    || PlagueWallFight.shouldReturn(tick, false, true)
                    || PlagueWallFight.shouldReturn(tick, true, false)) {
                throw new AssertionError("Early return before a volley or the timeout: " + tick);
            }
        }
        if (!PlagueWallFight.shouldReturn(PlagueWallFight.FIRST_SHOT + 10, true, true)
                || !PlagueWallFight.shouldReturn(PlagueWallFight.RETURN_BY, false, false)
                || !PlagueWallFight.shouldReturn(PlagueWallFight.RETURN_BY, true, false)) {
            throw new AssertionError("Wall phase cannot finish without the brood");
        }
        if (PlagueWallFight.arrows(1) != 3 || PlagueWallFight.arrows(4) != 6) {
            throw new AssertionError("Existing arrow thresholds changed");
        }
        System.out.println("Wall phase returns after the volley and arrows, or after its timeout without a bow.");
    }
}
