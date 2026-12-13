package studio.osx2.necrocraft;

/** One clock drives server hit frames and client joint animation. All keyframes use
 * smoothstep; the first and last pose of every attack is the identical neutral pose. */
public final class ExecutionerMotion {
    public static final int IDLE=0, EXECUTION=1, FEINT=2, CLAMP=3, SWEEP=4;
    public static final int[] DURATION={1,42,48,44,44};
    public static final int[] HIT={0,21,27,23,27};
    // left lift, right lift, left spread, right spread, body dip
    private static final double[] REST={0,0,0,0,0};
    private static final double[][][] KEYS={
            {{0,0,0,0,0,0}},
            {{0,0,0,0,0,0},{7,.28,.28,.10,.10,-.1},{15,1,1,.15,.15,-.32},
                    {21,-.46,-.46,.0,.0,.70},{25,-.48,-.48,.05,.05,.58},{32,-.25,-.25,.20,.20,.24},{42,0,0,0,0,0}},
            {{0,0,0,0,0,0},{12,1,.1,.28,.10,-.18},{17,.04,.65,.15,.25,-.03},
                    {21,.04,1,.06,.15,-.24},{27,.12,-.55,.1,.0,.54},{32,.14,-.44,.10,.15,.35},{48,0,0,0,0,0}},
            {{0,0,0,0,0,0},{7,.12,.12,.42,.42,-.04},{16,.34,.34,1,1,-.18},
                    {23,-.12,-.12,-.92,-.92,.35},{28,-.08,-.08,-.82,-.82,.25},{35,.02,.02,.23,.23,.10},{44,0,0,0,0,0}},
            {{0,0,0,0,0,0},{9,.20,.12,.75,.72,-.14},{16,.34,.15,.96,.82,-.05},
                    {27,-.10,-.24,.90,.90,.30},{34,.0,.0,.65,.65,.12},{44,0,0,0,0,0}}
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
        return 1-Math.min(smooth(age/6),smooth((DURATION[clip]-age)/8));
    }
    public static double spin(int clip,double age){return clip==SWEEP?360*smooth((age-9)/18):0;}
    public static double exposure(int clip,double age){
        if(clip<=0||clip>=HIT.length)return 0;
        return Math.min(smooth((age-HIT[clip])/6),smooth((DURATION[clip]-age)/6));
    }
    public static boolean exposed(int clip,int age){return exposure(clip,age)>.22;}
    public static boolean hits(int clip,double forward,double side,double dy){
        if(Math.abs(dy)>2.1)return false;
        double dist=Math.hypot(forward,side);
        if(clip==SWEEP)return dist<=4.05;
        if(clip==CLAMP)return forward>.2&&dist>=2.05&&dist<=4.80&&Math.abs(side)<=forward*1.9+.1;
        if(clip==FEINT)return forward>.15&&forward<=4.5&&side>=-1.1&&side<=2.8;
        return clip==EXECUTION&&forward>0&&forward<=4.55&&Math.abs(side)<=1.85+.15*forward;
    }
}
