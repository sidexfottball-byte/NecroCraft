package studio.osx2.necrocraft;

public final class EchoVaultSequence {
    public static final int SUN=0, STAR=1, MOON=2, ENTRY=3, EXIT=4, COMPLETE=3;
    private static final int[] ORDER={SUN,MOON,STAR};
    private EchoVaultSequence() {}
    static boolean selected(long seed,long position) {
        long mixed=seed ^ position;
        mixed=(mixed ^ (mixed >>> 30))*0xbf58476d1ce4e5b9L;
        mixed=(mixed ^ (mixed >>> 27))*0x94d049bb133111ebL;
        return Math.floorMod(mixed ^ (mixed >>> 31),3)==0;
    }
    static int press(int stage,int seal) {
        if (stage<0 || stage>=COMPLETE || seal<SUN || seal>MOON) return stage;
        return ORDER[stage]==seal ? stage+1 : 0;
    }
    public static boolean lit(int stage,int seal) {
        for(int i=0;i<Math.min(COMPLETE,stage);i++) if (ORDER[i]==seal) return true;
        return false;
    }
    public static double ease(double t) { t=Math.max(0,Math.min(1,t)); return t*t*(3-2*t); }
}
