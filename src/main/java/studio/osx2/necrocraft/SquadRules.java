package studio.osx2.necrocraft;

/** Shared wire bounds and order policy, independent of the game runtime. */
public final class SquadRules {
    /** LIMIT is the largest squad there can be, the Monarch's; everyone else keeps BASE. */
    public static final int BASE=5, LIMIT=7, RANGE=6, FAR=32;
    public static final int LOADED=1, IN_RANGE=2, CAN_GUARD=4, OTHER_WORLD=8;
    public static final int UNKNOWN_DISTANCE=65535;
    private SquadRules() {}

    public static int limit(boolean monarch) {return monarch?LIMIT:BASE;}

    public static boolean within(double squaredDistance) {return squaredDistance>=0 && squaredDistance<=RANGE*RANGE;}
    public static boolean reachable(int flags) {
        return (flags&(LOADED|IN_RANGE|OTHER_WORLD))==(LOADED|IN_RANGE);
    }
    public static boolean permitted(int action,int flags) {
        return action>=0 && action<=4 && reachable(flags)
                && (action!=2 || (flags&CAN_GUARD)!=0);
    }
    public static int adjacent(int current,int size,int direction) {
        if(size<1 || size>LIMIT || (direction!=1 && direction!=-1)) return -1;
        if(current<0 || current>=size) return direction==1?0:size-1;
        return Math.floorMod(current+direction,size);
    }
}
