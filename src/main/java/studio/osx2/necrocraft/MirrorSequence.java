package studio.osx2.necrocraft;

/** Shared server timing and client animation curves, independent of Minecraft. */
public final class MirrorSequence {
    public static final int IDLE=0, READY=1, WARN=2, IMPACT=3, FINISH=4;
    public static final int INTRO=28, WINDUP=34, AFTER=19, OUTRO=36, FACETS=3;
    private static final int[] PADS = {-1, 1, -1};
    private MirrorSequence() {}
    public static int pad(int facets) { return PADS[Math.max(0,Math.min(FACETS-1,facets))]; }
    public static boolean onPad(double dx,double dz) { return dx*dx+dz*dz <= .77*.77; }
    public static int resolve(int facets, boolean onGold) { return Math.min(FACETS, facets+(onGold?1:0)); }
    public static double ease(double t) { t=Math.max(0,Math.min(1,t)); return t*t*(3-2*t); }
    public static double signal(int stage,double age) {
        if (stage==WARN) return ease(age/6);
        if (stage==IMPACT) return 1-ease(age/AFTER);
        return 0;
    }
    public static double fragmentAge(int stage,double age,boolean finalFacet) {
        if (stage==FINISH) return ease((AFTER+age)/(AFTER+(double)OUTRO));
        return ease(age/(finalFacet ? AFTER+(double)OUTRO : AFTER));
    }
    public static double sweep(double age) {
        return age<0 ? .85*ease((age+WINDUP)/WINDUP) : .85-1.85*ease(age/5)+ease((age-5)/12);
    }
}
