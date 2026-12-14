package studio.osx2.necrocraft;

/** Model-space choreography shared by the renderer and real blade collision.
 * Each arm has its own shoulder, elbow, wrist, and articulated blade joints. */
public final class ExecutionerMotion {
    public static final int IDLE=0, EXECUTION=1, FEINT=2, CLAMP=3, SWEEP=4, LUNGE=5, HOOK=6, JAMMED=7;
    public static final int[] DURATION={1,20,24,23,18,25,23,44};
    public static final int[] HIT={0,5,14,12,4,13,11,0};
    public static final int OPEN_FROM=2, OPEN_UNTIL=37;
    // Joint pairs: shoulder yaw/tilt, elbow yaw/tilt, blade yaw/tilt, each blade link yaw/tilt.
    private static final double[] REST={.76,-.43,.49,.49,.31,.08,.23,.11};
    // A wide, retracted shoulder winds up before the collision-active frames.
    private static final double[] WIND_BACK={-.19,-.68,.22,.52,.34,.06,.24,.10};
    private static final double[] RAISE={.48,-1.05,.52,-.45,.15,.05,.18,.05};
    private static final double[] PIN={.92,-.34,.42,.32,.16,.14,.17,.10};
    private static final double[] WIDE={.15,-.40,.15,.27,.10,.04,.20,.08};
    private static final double[] ARC_ENTRY={.50,-.46,.25,.30,.15,.06,.17,.08};
    private static final double[] CROSS={1.36,-.68,.73,.12,.20,.02,.16,.06};
    private static final double[] FOLD={.90,-.50,1.08,.55,.37,.16,.27,.09};
    private static final double[] OPEN={.05,-.27,.12,.18,.10,.02,.20,.07};
    private static final double[] CLOSE={1.15,-.55,.56,.24,.12,.03,.12,.08};
    private static final double[] HOOKED={1.27,-.67,.85,.10,.30,.02,.27,.07};
    private static final double[] HOOK_PULL={.42,-.63,1.30,.33,1.34,-.14,.39,.04};
    // In the stuck state, the blade remains almost at the same ground contact.
    // At release the elbow folds back and the tip rises off the floor.
    private static final double[] TUG={.92,-.355,.42,.345,.16,.13,.17,.10};
    private static final double[] YANK={.45,-1.02,.88,-.25,.55,-.18,.32,.04};
    private static final double[] BRACE={.62,-.40,.60,.53,.30,.08,.18,.10};
    private static final double[] COIL={.36,-.80,.65,.45,.21,.09,.18,.07};
    private static final class Key {
        final int at; final double[] left,right;
        Key(int at,double[] left,double[] right){this.at=at;this.left=left;this.right=right;}
    }
    private static Key k(int tick,double[] l,double[] r){return new Key(tick,l,r);}
    private static Key rest(int tick){return k(tick,REST,REST);}
    private static final Key[][] KEYS={
        {rest(0)},
        {rest(0),k(1,WIND_BACK,BRACE),k(3,RAISE,BRACE),k(5,PIN,BRACE),k(9,TUG,BRACE),k(13,YANK,REST),rest(20)},
        {rest(0),k(5,FOLD,COIL),k(9,BRACE,WIDE),k(14,BRACE,CROSS),k(18,REST,YANK),rest(24)},
        {rest(0),k(5,WIDE,WIDE),k(8,OPEN,OPEN),k(12,CLOSE,CLOSE),k(16,FOLD,FOLD),rest(23)},
        {rest(0),k(2,ARC_ENTRY,BRACE),k(7,WIDE,BRACE),k(10,YANK,BRACE),rest(18)},
        {rest(0),k(4,FOLD,BRACE),k(7,WIND_BACK,BRACE),k(11,RAISE,BRACE),k(13,PIN,BRACE),k(17,TUG,BRACE),k(20,YANK,REST),rest(25)},
        {rest(0),k(4,WIDE,BRACE),k(7,OPEN,BRACE),k(11,HOOKED,BRACE),k(15,HOOK_PULL,BRACE),rest(23)},
        {k(0,PIN,BRACE),k(5,PIN,BRACE),k(13,TUG,COIL),k(19,PIN,BRACE),k(25,TUG,COIL),
                k(30,PIN,BRACE),k(34,YANK,BRACE),k(38,COIL,REST),rest(44)}
    };
    private ExecutionerMotion(){}
    public static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    public static double[] arm(int clip,double age,int side,boolean mirror){
        if(clip<=0||clip>=KEYS.length)return REST.clone();
        int which=mirror?1-side:side;
        Key[] keys=KEYS[clip];
        for(int i=1;i<keys.length;i++)if(age<=keys[i].at){
            Key a=keys[i-1],b=keys[i];
            double[] x=which==0?a.left:a.right,y=which==0?b.left:b.right;
            double t=smooth((age-a.at)/(b.at-a.at));
            if(t==0)return x.clone();if(t==1)return y.clone();
            double[] out=new double[8];for(int j=0;j<8;j++)out[j]=x[j]+(y[j]-x[j])*t;
            return out;
        }
        return REST.clone();
    }
    public static double brace(int clip,double age){
        if(clip==IDLE)return 0;
        if(clip==JAMMED)return 1-smooth((age-34)/10);
        return Math.min(smooth(age/4),smooth((DURATION[clip]-age)/5));
    }
    public static double walkingWeight(int clip,double age){return 1-brace(clip,age);}
    public static double spin(int clip,double age){return clip==SWEEP?125*smooth((age-2)/5):0;}
    public static double exposure(int clip,double age){return clip==JAMMED?Math.min(smooth(age/4),smooth((DURATION[JAMMED]-age)/9)):0;}
    public static boolean exposed(int clip,int age){return clip==JAMMED&&age>=OPEN_FROM&&age<=OPEN_UNTIL;}
    // Health points, before vanilla armor, shields and status effects.
    public static int damage(int clip){
        return heavy(clip)?6:5;
    }
    public static boolean heavy(int clip){return clip==EXECUTION||clip==LUNGE;}
    public static double lungeProgress(double age){return smooth((age-4)/9);}
    public static boolean rearWeakPoint(double front,double side,double dy){
        return Math.abs(dy)<2.2&&front<-.12&&Math.hypot(front,side)<=4.85;
    }
    /** No damage from the body or inactive/windup arm. */
    public static boolean active(int clip,double age,int side,boolean mirror){
        int arm=mirror?1-side:side;
        switch(clip){
            case EXECUTION:return arm==0&&age>=3.25&&age<=5.4;
            case FEINT:return arm==1&&age>=9&&age<=15;
            case CLAMP:return age>=8&&age<=13;
            case SWEEP:return arm==0&&age>=2&&age<=7;
            case LUNGE:return arm==0&&age>=11&&age<=14;
            case HOOK:return arm==0&&age>=7&&age<=15;
            default:return false;
        }
    }
    public static boolean safeClamp(double forward,double side){return forward>0&&Math.hypot(forward,side)<2.05;}
    /** The exact renderer transforms, evaluated as a polyline from wrist blade
     * root through all four cutting segments. Coordinates in world blocks
     * relative to entity: right, up, forward. */
    public static double[][] blade(int clip,double age,int side,boolean mirror){
        return bladePose(arm(clip,age,side,mirror),side);
    }
    static double[][] bladePose(double[] a,int side){
        int[] count={3,3,4,5,6},length={0,9,8,6,4};
        double[][] out=new double[5][3];
        for(int i=0;i<5;i++)out[i]=bladePoint(a,side,count[i],length[i],0,0);
        return out;
    }
    static double[] bladePoint(double[] a,int side,int segments,double outward,double height,double depth){
        int sign=side==0?-1:1;
        double[][] pivot={{sign*9,-13,-15},{sign*14,0,0},{sign*14,0,0},{sign*9,0,0},{sign*8,0,0},{sign*6,0,0}};
        double[] y={a[0],a[2],a[4],a[6],a[6],a[6]},z={a[1],a[3],a[5],a[7],a[7],a[7]};
        double x=sign*outward,h=height,d=depth;
        for(int j=segments-1;j>=0;j--){
            double yaw=y[j]*sign,tilt=z[j]*sign;
            double u=x*Math.cos(yaw)+d*Math.sin(yaw),v=-x*Math.sin(yaw)+d*Math.cos(yaw);
            x=u*Math.cos(tilt)-h*Math.sin(tilt)+pivot[j][0];
            h=u*Math.sin(tilt)+h*Math.cos(tilt)+pivot[j][1];
            d=v+pivot[j][2];
        }
        double scale=1.15/16;
        return new double[]{x*scale,-h*scale,-d*scale};
    }
}
