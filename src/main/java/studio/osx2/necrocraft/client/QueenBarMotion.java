package studio.osx2.necrocraft.client;

/** Frame-rate independent fill and a slower damage afterimage. */
final class QueenBarMotion {
    private static final double HOLD=.18;
    private double target,fill,trail,hold,last;
    private final double born;
    private double hitAt=Double.NEGATIVE_INFINITY, phaseAt=Double.NEGATIVE_INFINITY;
    private int phase;

    QueenBarMotion(double health,double time) {
        target=fill=trail=clamp(health);
        last=time;
        born=time;
    }

    void update(double health,double time) {
        double next=clamp(health), dt=Math.max(0,time-last);
        last=time;
        if (dt>1) { target=fill=trail=next; hold=0; return; }
        if (next<target-.001) hitAt=time;
        if (next<target-1e-5 && hold<=0 && trail-fill<.002) hold=HOLD;
        if (next>target+1e-5) hold=0;
        target=next;
        fill=approach(fill,target,dt,14);
        double elapsed=Math.max(0,dt-hold);
        hold=Math.max(0,hold-dt);
        trail=Math.max(fill,approach(trail,target,elapsed,4.6));
    }

    double fill() { return fill; }
    double trail() { return trail; }
    double last() { return last; }
    void phase(int value,double time) {
        if (value>phase && phase>0) phaseAt=time;
        phase=value;
    }
    double age(double time) { return Math.max(0,time-born); }
    double entrance(double time) { return smooth(age(time)/.36); }
    double impact(double time) { return 1-smooth((time-hitAt)/.38); }
    double phaseGlow(double time) { double age=time-phaseAt; return smooth(age/.10)*(1-smooth(age/.85)); }
    static double smooth(double p) { p=clamp(p); return p*p*(3-2*p); }
    private static double clamp(double p) { return Math.max(0,Math.min(1,p)); }
    private static double approach(double v,double target,double dt,double speed) {
        double next=target+(v-target)*Math.exp(-speed*dt);
        return Math.abs(next-target)<.0001?target:next;
    }
}
