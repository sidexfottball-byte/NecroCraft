package studio.osx2.necrocraft;

/** Pure rules and coordinates shared by the server and the world renderer. */
public final class FinalSelection {
    public static final int START=5, FIRST=6, LAST=8, READY=3, LIMIT=45*20, LOSS=2*20, HAZARDS=2, GRACE=16;
    public static final double SHADOW_RADIUS=.82;
    private FinalSelection() {}
    public static int side(int role) { return role==START?0:role==FIRST?3:role==FIRST+1?-2:3; }
    public static int depth(int role) { return role==START?-5:role==FIRST?-2:role==FIRST+1?1:5; }
    public static int advance(int step,int role) { return step>=0 && step<READY && role==FIRST+step?step+1:step; }
    public static boolean inHall(double side,double depth,double height) {
        return side>-3.5 && side<4.5 && depth>-6.5 && depth<6.5 && height>=-.25 && height<6;
    }
    public static double shadowSide(int lane,double age) { return .5+2.7*Math.sin(age*.054+lane*2.65); }
    public static double shadowDepth(int lane) { return lane==0?-1:3; }
    public static int hallSide(int role) { return 2*side(role); }
    public static int hallDepth(int role) { return 2*depth(role); }
    public static double hallShadowSide(int lane,double age) { return 2*shadowSide(lane,age); }
    public static double hallShadowDepth(int lane) { return 2*shadowDepth(lane); }
    public static boolean inHallShadow(double side,double depth,double age) {
        for(int i=0;i<HAZARDS;i++) if(Math.hypot(side-hallShadowSide(i,age),depth-hallShadowDepth(i))<SHADOW_RADIUS) return true;
        return false;
    }
    public static boolean inShadow(double side,double depth,double age) {
        for (int i=0;i<HAZARDS;i++) if (Math.hypot(side-shadowSide(i,age),depth-shadowDepth(i))<SHADOW_RADIUS) return true;
        return false;
    }
    public static int seconds(long ticks) { return ticks<=0?0:(int)((ticks+19)/20); }
}
