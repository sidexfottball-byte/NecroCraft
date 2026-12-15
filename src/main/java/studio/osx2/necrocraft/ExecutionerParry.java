package studio.osx2.necrocraft;

/** Timings and contact sample for the Executioner's four-beat sword lock. */
public final class ExecutionerParry {
    private static final long INPUT = 1L << 58;
    public static final int HOLD = 8, RECOIL = 9, BREAK = 10;
    public static final int BEATS=4, INTERVAL=18, FIRST=15, LAST=22, MAX_GRACE=6;
    public static final int TIMEOUT=LAST+(BEATS-1)*INTERVAL+MAX_GRACE+1;
    public static final int OPEN = 5, CLOSED = 25, END = 29;
    public static final int SWORD_RETURN = 9;
    private static final double[] BACK = {-.17,-.66,.94,-.22,.34,.08,.23,.09};
    private static final double[] FOLLOW = {.25,-.40,1.04,.23,.39,.13,.26,.12};
    private static final double[] DOWN = {.42,-.22,.25,.35,.17,.10,.19,.09};

    private ExecutionerParry() {}
    public static long input(long serial) { return INPUT | (serial & (INPUT-1)); }
    public static boolean isInput(long id) { return id > 0 && (id >>> 58) == 1; }
    public static int first(int beat) {return FIRST+beat*INTERVAL;}
    public static int last(int beat) {return LAST+beat*INTERVAL;}
    public static int grace(int pingMillis){return 2+Math.min(MAX_GRACE-2,(Math.max(0,Math.min(200,pingMillis))+49)/50);}
    public static boolean inWindow(double age,int beat){
        return beat>=0&&beat<BEATS&&age>=first(beat)&&age<last(beat)+1;
    }
    /** Returns the next beat or -1 for a click outside the current window. */
    public static int advance(int tick,int beat,int pingMillis,int shown){
        // The last rendered frame determines green vs miss. Bound it by the server
        // clock: one client tick ahead; up to RTT plus input/frame scheduling behind.
        if(!inWindow(shown,beat)||shown>tick+1||tick-shown>grace(pingMillis))return -1;
        return beat+1;
    }
    public static boolean past(int tick,int beat,int pingMillis){
        return beat<0||beat>=BEATS||tick>last(beat)+grace(pingMillis);
    }
    public static boolean opening(int phase,int age) { return phase==RECOIL && age>=OPEN && age<=CLOSED; }
    public static boolean showsSword(int phase,int age) {
        return phase==HOLD || (phase==RECOIL || phase==BREAK) && age<SWORD_RETURN;
    }
    /** Pressure pulses follow all four green zones; visual only. */
    public static double pressure(double age){
        double force=.38*ExecutionerMotion.smooth((age-.5)/5)+.22*ExecutionerMotion.smooth((age-10)/26);
        for(int i=0;i<BEATS;i++){
            int t=first(i);
            force+=.24*pulse(age,t-3,t+4,t+10);
        }
        return force;
    }
    /** A single kick, then a soft settle in under a quarter second. */
    public static double cameraKick(int phase,double age){
        if(phase!=RECOIL||age<0||age>=4.6)return 0;
        return flow(age/.8)*(1-flow((age-.8)/3.8));
    }
    /** The blade and the sword share the same loaded, slightly vibrating point. */
    public static double tremor(double age){
        double t=Math.max(0,age);
        return Math.sin(t*1.52)*flow((t-1.6)/2.6)*(.35+.65*pressure(t));
    }
    /** Small counter impulses: only the last beat throws the whole mob back. */
    public static double beatRebound(double age){
        return flow(age/1.48)*(1-flow((age-1.48)/4.6));
    }
    /** The failed guard gets knocked back and down into the holder's chest. */
    public static double swordRebound(double age){
        return flow(age/1.7)*(1-flow((age-1.7)/5.5));
    }
    public static double[] pressedTarget(double[] target,double age){
        return pressedTarget(target,age,0);
    }
    public static double[] pressedTarget(double[] target,double age,double beat){
        double force=pressure(age), dist=Math.max(.4,Math.hypot(target[0],target[2]));
        double jitter=tremor(age)*(1-.55*beat);
        double offset=.23*force-.48*beat;
        return new double[]{target[0]+target[0]/dist*offset-target[2]/dist*.044*jitter,
                target[1]-.19*force+.016*jitter+.11*beat,
                target[2]+target[2]/dist*offset+target[0]/dist*.044*jitter};
    }
    public static double recoilDistance(double age){
        return .47*ExecutionerMotion.smooth((age-.5)/4.5)+.22*ExecutionerMotion.smooth((age-5.0)/4.0);
    }
    public static double catchStep(int row,boolean bladeSide,double age){
        double start=(bladeSide?2:0)+(2-row)*1.3;
        return pulse(age,start,start+2.6,start+6.6);
    }
    public static double recoilWeight(double age){
        return .72*pulse(age,0,3.8,11)+.53*pulse(age,4.2,8.0,17)+.18*pulse(age,12,16,24);
    }
    /** Quintic easing keeps acceleration finite at the ends of a held pose. */
    public static double flow(double t){
        t=Math.max(0,Math.min(1,t));
        return t*t*t*(t*(t*6-15)+10);
    }
    public static double gripBlend(int phase,double age){
        if(phase==HOLD)return flow(age/2.5);
        return 1-flow((age-.45)/(SWORD_RETURN-.45));
    }
    public static double counterThrust(double age){
        return flow(age/2.25)*(1-flow((age-2.25)/5.5));
    }
    /** The new support foot stays down after its swing. */
    public static double footSet(int row,boolean bladeSide,double age){
        double start=(bladeSide?2:0)+(2-row)*1.3;
        return flow((age-start)/5.0)*(1-flow((age-14)/15));
    }
    public static double releaseCarry(double age,double onset){
        return flow((age-onset)/3.2)*(1-flow((age-onset-3.2)/16));
    }
    private static double pulse(double age,double start,double peak,double end){
        if(age<=start||age>=end)return 0;
        return age<=peak?ExecutionerMotion.smooth((age-start)/(peak-start))
                :1-ExecutionerMotion.smooth((age-peak)/(end-peak));
    }
    public static double armRelease(int phase,double age) {
        return phase==HOLD?0:ExecutionerMotion.smooth(age/(phase==RECOIL?5:3.0));
    }
    public static double poseBlend(int phase,double age){
        return phase==HOLD?flow(age/2.5):1;
    }
    public static double[] arm(int phase,double age,int side,boolean mirror,double caughtAt) {
        return arm(phase,age,side,mirror,caughtAt,4,null);
    }
    public static double[] arm(int phase,double age,int side,boolean mirror,double caughtAt,float edge,double[] target) {
        return arm(phase,age,side,mirror,caughtAt,edge,target,false);
    }
    public static double[] arm(int phase,double age,int side,boolean mirror,double caughtAt,float edge,double[] target,boolean shortSweep) {
        double[] frozen=ExecutionerMotion.arm(ExecutionerMotion.SWEEP,caughtAt,side,mirror);
        if(shortSweep&&side==ExecutionerPlate.side(mirror))ExecutionerPlate.fold(frozen,caughtAt);
        double[] rest=ExecutionerMotion.arm(ExecutionerMotion.IDLE,0,side,mirror);
        if(target!=null&&side==(mirror?1:0))
            frozen=ExecutionerSeam.pinSegment(frozen,side,edge,target,poseBlend(phase,age));
        if(phase==HOLD) return frozen;
        boolean caught=side==(mirror?1:0);
        if(phase==RECOIL){
            if(!caught)return mix(frozen,rest,flow((age-1.6)/8.5));
            // Lead with the edge, then let its elbow and shoulder finish the
            // turn. There is no stationary interval between these poses.
            double fire=flow(age/4.0), carry=flow((age-2.3)/8.0), recover=flow((age-8.5)/20.5);
            return mix(mix(mix(frozen,BACK,fire),FOLLOW,carry),rest,recover);
        }
        // On failure the claw keeps falling through the player's guard.
        return mix(mix(frozen,caught?DOWN:rest,flow(age/3.5)),rest,flow((age-3.4)/8.6));
    }
    private static double[] mix(double[] a,double[] b,double t) {
        double[] r=new double[a.length];
        for(int i=0;i<r.length;i++)r[i]=a[i]+(b[i]-a[i])*t;
        return r;
    }
    public static double[] contact(double caughtAt,boolean mirror,float segment) {
        return sample(ExecutionerMotion.blade(ExecutionerMotion.SWEEP,caughtAt,mirror?1:0,mirror),segment);
    }
    public static double[] bracedContact(int phase,double age,double caughtAt,boolean mirror,float segment,double[] target){
        return bracedContact(phase,age,caughtAt,mirror,segment,target,false);
    }
    public static double[] bracedContact(int phase,double age,double caughtAt,boolean mirror,float segment,double[] target,boolean shortSweep){
        int side=mirror?1:0;
        // The sword stays on this edge until the release impulse separates it.
        double[] pose=arm(HOLD,phase==HOLD?age:2.5,side,mirror,caughtAt,segment,target,shortSweep);
        return sample(ExecutionerMotion.bladePose(pose,side),segment);
    }
    static double[] sample(double[][] blade,float segment){
        double s=Math.min(4,Math.max(0,segment));
        int i=Math.min(3,(int)s);
        double f=s-i;
        double[] a=blade[i],b=blade[i+1];
        return new double[]{a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f,a[2]+(b[2]-a[2])*f};
    }
}
