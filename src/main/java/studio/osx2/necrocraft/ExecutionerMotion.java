package studio.osx2.necrocraft;

/** One clock drives server hit frames and client joint animation. All keyframes use
 * smoothstep; the first and last pose of every attack is the identical neutral pose. */
public final class ExecutionerMotion {
    public static final int IDLE=0, EXECUTION=1, FEINT=2, CLAMP=3, SWEEP=4, LUNGE=5;
    public static final int[] DURATION={1,20,24,21,23,22};
    public static final int[] HIT={0,9,13,11,13,12};
    // left lift, right lift, left spread, right spread, body dip
    private static final double[] REST={0,0,0,0,0};
    private static final double[][][] KEYS={
            {{0,0,0,0,0,0}},
            {{0,0,0,0,0,0},{3,.30,.30,.12,.12,-.08},{6,.95,.95,.25,.25,-.30},
                    {9,-.52,-.52,.02,.02,.72},{12,-.42,-.42,.10,.10,.46},{20,0,0,0,0,0}},
            {{0,0,0,0,0,0},{5,1,.06,.28,.08,-.16},{8,.10,.65,.08,.18,-.03},
                    {10,.04,1,.06,.15,-.24},{13,.10,-.58,.08,.0,.60},{16,.12,-.42,.10,.15,.32},{24,0,0,0,0,0}},
            {{0,0,0,0,0,0},{4,.11,.11,.45,.45,-.04},{7,.28,.28,1,1,-.16},
                    {11,-.12,-.12,-.96,-.96,.42},{14,-.08,-.08,-.76,-.76,.24},{21,0,0,0,0,0}},
            {{0,0,0,0,0,0},{4,.18,.08,.68,.65,-.10},{8,.30,.15,.98,.90,-.04},
                    {13,-.18,-.24,.90,.90,.35},{17,-.04,-.04,.50,.50,.12},{23,0,0,0,0,0}},
            {{0,0,0,0,0,0},{4,.46,.46,.42,.42,-.19},{8,.22,.22,.70,.70,-.1},
                    {12,-.38,-.38,-.16,-.16,.75},{16,-.20,-.20,.0,.0,.32},{22,0,0,0,0,0}}
    };
    private ExecutionerMotion(){}
    public static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    public static double[] pose(int clip,double tick){
        if(clip<=IDLE||clip>=KEYS.length)return REST.clone();
        double[][] keys=KEYS[clip];
        for(int i=1;i<keys.length;i++)if(tick<=keys[i][0]){
            double[] a=keys[i-1],b=keys[i];double t=smooth((tick-a[0])/(b[0]-a[0]));
            double[] p=new double[5];for(int k=0;k<5;k++)p[k]=a[k+1]+(b[k+1]-a[k+1])*t;
            return p;
        }
        return REST.clone();
    }
    public static double walkingWeight(int clip,double age){
        if(clip<=IDLE||clip>=DURATION.length)return 1;
        return 1-Math.min(smooth(age/3),smooth((DURATION[clip]-age)/4));
    }
    public static double spin(int clip,double age){return clip==SWEEP?360*smooth((age-4)/10):0;}
    public static double exposure(int clip,double age){
        if(clip<=0||clip>=HIT.length)return 0;
        return Math.min(smooth((age-HIT[clip])/3),smooth((DURATION[clip]-age)/4));
    }
    public static boolean exposed(int clip,int age){return exposure(clip,age)>.22;}
    public static double lungeProgress(double age){return smooth((age-4)/8);}
    public static boolean hits(int clip,double forward,double side,double dy){
        if(Math.abs(dy)>2.1)return false;
        double dist=Math.hypot(forward,side);
        if(clip==SWEEP)return dist<=4.45;
        if(clip==LUNGE)return forward>.05&&forward<=3.6&&Math.abs(side)<=1.75;
        if(clip==CLAMP)return forward>.2&&dist>=2.05&&dist<=4.80&&Math.abs(side)<=forward*1.9+.1;
        if(clip==FEINT)return forward>.15&&forward<=4.5&&side>=-1.1&&side<=2.8;
        return clip==EXECUTION&&forward>0&&forward<=4.55&&Math.abs(side)<=1.85+.15*forward;
    }
}
