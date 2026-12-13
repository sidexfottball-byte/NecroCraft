package studio.osx2.necrocraft;

/** Shared attack clock and joint choreography. Time is in server ticks.
 * Each attack has its own silhouette, with actual blade contact frames. */
public final class ExecutionerMotion {
    public static final int IDLE=0, EXECUTION=1, FEINT=2, CLAMP=3, SWEEP=4, LUNGE=5, HOOK=6, JAMMED=7;
    public static final int[] DURATION={1,21,25,23,23,24,22,43};
    public static final int[] HIT={0,10,14,12,12,13,11,0};
    public static final int OPEN_FROM=5, OPEN_UNTIL=31;
    // left/right shoulder lift, spread, body dip, elbow articulation,
    // blade curl, body/neck pitch, leg brace. Angles are independent joints.
    public static final int LIFT_L=0,LIFT_R=1,SPREAD_L=2,SPREAD_R=3,DIP=4,
            ELBOW_L=5,ELBOW_R=6,CURL_L=7,CURL_R=8,BODY_PITCH=9,HEAD_PITCH=10,BRACE=11;
    private static final double[] REST=new double[12];
    private static final double[] PIN={-.70,.18,.12,.35,.54,-.52,.18,.25,.14,.35,-.12,.85};
    private static final double[] STRAIN={-.70,.18,.12,.35,.55,-.52,.18,.25,.14,.35,-.12,.85};
    private static double[] key(double time,double... values){
        double[] out=new double[13];out[0]=time;System.arraycopy(values,0,out,1,12);return out;
    }
    private static double[] neutral(double time){return key(time,REST);}
    private static final double[][][] KEYS={
            {neutral(0)},
            // One blade is driven point-first into the floor; the other braces.
            {neutral(0),key(4,.64,-.08,.30,.48,-.18,.45,-.12,-.24,.18,-.15,.06,.55),
                    key(7,1.15,.12,.14,.42,-.32,.82,.05,-.34,.20,-.28,.10,.76),
                    key(10,PIN),key(14,-.42,.12,.10,.26,.32,-.22,.12,.2,.10,.16,-.08,.55),neutral(21)},
            // Decoy: bow and tuck the right blade, then whip it out sideways.
            {neutral(0),key(5,.37,-.2,-.22,-.36,.57,.52,.78,.55,.90,.32,.66,.32),
                    key(9,.72,-.06,.25,-.15,.24,.35,.67,.32,.4,.02,.35,.58),
                    key(11,.44,.22,.40,.95,.08,.12,-.18,.30,-.40,-.15,-.22,.66),
                    key(14,.04,-.45,.12,-.45,.23,-.03,-.65,.16,.58,.10,-.28,.72),
                    key(18,.12,-.15,.30,.18,.13,.03,-.20,.05,.27,.06,.08,.38),neutral(25)},
            // Open horns as wide as possible, then scissor inward.
            {neutral(0),key(5,.36,.36,.66,.66,-.10,.18,.18,-.36,-.36,-.15,-.11,.52),
                    key(8,.49,.49,1.37,1.37,-.22,-.10,-.10,-.72,-.72,-.20,-.14,.78),
                    key(12,-.15,-.15,-1.18,-1.18,.42,.48,.48,.82,.82,.20,.12,.85),
                    key(15,-.12,-.12,-.95,-.95,.30,.36,.36,.66,.66,.12,.06,.65),neutral(23)},
            // Rear intercept: pivot around planted walking legs; one blade sweeps a wide arc.
            {neutral(0),key(4,.38,.08,1.0,-.25,-.16,.30,.62,-.42,.55,-.12,.02,.8),
                    key(8,.22,.15,1.28,.26,.08,-.06,.36,-.58,.17,.08,-.14,.72),
                    key(12,-.37,.09,.38,.86,.30,-.46,.08,.50,-.25,.18,.08,.64),
                    key(17,-.04,.15,.1,.38,.08,-.16,.11,.15,-.10,.05,.02,.30),neutral(23)},
            // Crouch, dash with folded bladed limbs, unfold into a floor-piercing stab.
            {neutral(0),key(4,-.08,-.10,-.32,-.32,.69,.65,.65,.52,.52,.40,.16,.74),
                    key(8,.06,.04,.12,.14,.26,.55,.45,.22,.28,.15,-.12,.35),
                    key(11,.84,.15,.12,.31,-.14,.56,.1,-.3,.18,-.21,.03,.62),
                    key(13,PIN),key(17,-.42,.12,.1,.26,.32,-.22,.12,.2,.1,.16,-.08,.55),neutral(24)},
            // Hook: thread a blade around the prey's guard and wrench it sideways.
            {neutral(0),key(4,.22,.12,.92,-.18,.08,.32,.30,-.65,.36,.08,.10,.54),
                    key(7,-.12,.30,.72,-.48,.25,-.48,.48,-.85,.52,.24,.16,.76),
                    key(11,.35,.10,-.66,-.25,-.10,.75,.27,1.05,.36,-.18,-.12,.82),
                    key(15,.48,.07,-.34,.06,-.16,.48,.16,.63,.1,-.10,-.06,.54),neutral(22)},
            // Exact same pose as heavy contact, then a prolonged pinned release.
            {key(0,PIN),key(5,STRAIN),key(14,STRAIN),key(23,-.70,.31,.12,.42,.55,-.52,.27,.25,.24,.35,-.12,.85),
                    key(31,STRAIN),key(36,-.32,.28,.2,.32,.21,-.18,.19,.16,.14,.12,-.06,.45),neutral(43)}
    };
    private ExecutionerMotion(){}
    public static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    public static double[] pose(int clip,double age){
        if(clip<=0||clip>=KEYS.length)return REST.clone();
        double[][] keys=KEYS[clip];
        for(int i=1;i<keys.length;i++)if(age<=keys[i][0]){
            double[] a=keys[i-1],b=keys[i];
            if(age==a[0])return java.util.Arrays.copyOfRange(a,1,13);
            if(age==b[0])return java.util.Arrays.copyOfRange(b,1,13);
            double t=smooth((age-a[0])/(b[0]-a[0]));
            double[] p=new double[12];for(int k=0;k<12;k++)p[k]=a[k+1]+(b[k+1]-a[k+1])*t;
            return p;
        }
        return REST.clone();
    }
    public static void mirror(double[] pose){
        for(int i:new int[]{LIFT_L,SPREAD_L,ELBOW_L,CURL_L}){
            double t=pose[i];pose[i]=pose[i+1];pose[i+1]=t;
        }
    }
    public static double walkingWeight(int clip,double age){
        if(clip<=0||clip>=DURATION.length)return 1;
        if(clip==JAMMED)return smooth((age-37)/6);
        return 1-Math.min(smooth(age/4),smooth((DURATION[clip]-age)/5));
    }
    public static double spin(int clip,double age){return clip==SWEEP?155*smooth((age-3)/9):0;}
    public static double exposure(int clip,double age){
        return clip==JAMMED?Math.min(smooth(age/5),smooth((DURATION[JAMMED]-age)/9)):0;
    }
    public static boolean exposed(int clip,int age){return clip==JAMMED&&age>=OPEN_FROM&&age<=OPEN_UNTIL;}
    public static boolean heavy(int clip){return clip==EXECUTION||clip==LUNGE;}
    public static double lungeProgress(double age){return smooth((age-4)/9);}
    public static boolean rearWeakPoint(double front,double side,double dy){
        double distance=Math.hypot(front,side);
        return Math.abs(dy)<2.2&&front<-.75&&Math.abs(side)<-front*1.12&&distance<=4.1;
    }
    public static boolean hits(int clip,double forward,double side,double dy){
        if(Math.abs(dy)>2.1)return false;
        double dist=Math.hypot(forward,side);
        switch(clip){
            case SWEEP:return forward>-.55&&dist<=4.5;
            case LUNGE:return forward>.08&&forward<=4.1&&Math.abs(side)<=1.5;
            case CLAMP:return forward>.2&&dist>=2.05&&dist<=4.8&&Math.abs(side)<=forward*1.9+.1;
            case FEINT:return forward>.1&&forward<=4.6&&side>=-.8&&side<=3.1;
            case HOOK:return forward>.05&&forward<=4.8&&Math.abs(side)<=2.15;
            case EXECUTION:return forward>.15&&forward<=4.6&&Math.abs(side)<=1.20+.11*forward;
            default:return false;
        }
    }
}
