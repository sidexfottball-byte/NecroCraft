package studio.osx2.necrocraft;

/** Shared wire bounds and order policy, independent of the game runtime. */
public final class SquadRules {
    public static final int LIMIT=5, RANGE=6, FAR=32;
    public static final int LOADED=1, IN_RANGE=2, CAN_GUARD=4, OTHER_WORLD=8;
    public static final int UNKNOWN_DISTANCE=65535;
    private SquadRules() {}

    public static boolean within(double squaredDistance) {return squaredDistance>=0 && squaredDistance<=RANGE*RANGE;}
    public static boolean permitted(int action,int flags) {
        return action>=0 && action<=4 && (flags&(LOADED|IN_RANGE|OTHER_WORLD))==(LOADED|IN_RANGE)
                && (action!=2 || (flags&CAN_GUARD)!=0);
    }
}
