package studio.osx2.necrocraft.client;

final class WheelMotion {
    private static final double OPEN=.23, CLOSE=.13;
    private final long opened;
    private long closing=-1;
    private double from;
    private int slot=-1;
    private double target, needle, angularVelocity;
    WheelMotion(long time) { opened=time; }
    boolean closing() { return closing!=-1; }
    void close(long time) { if (!closing()) { from=amount(time); closing=time; } }
    boolean done(long time) { return closing() && seconds(time-closing)>=CLOSE; }
    double amount(long time) {
        if (closing()) return from*(1-ease(seconds(time-closing)/CLOSE));
        return ease(seconds(time-opened)/OPEN);
    }
    void select(int next,int count) {
        if(next<0 || next==slot) return;
        double a=next*2*Math.PI/count;
        if(slot<0) needle=target=a;
        else target=needle+Math.IEEEremainder(a-needle,2*Math.PI);
        slot=next;
    }
    double angle(double dt) {
        double offset=needle-target, rate=23, slope=angularVelocity+rate*offset;
        double decay=Math.exp(-rate*dt);
        needle=target+(offset+slope*dt)*decay;
        angularVelocity=(angularVelocity-rate*slope*dt)*decay;
        return needle;
    }
    static double stagger(long now,long start,int index) { return ease((seconds(now-start)-index*.018)/.24); }
    static double pulse(long now,long start) { return 1-ease(seconds(now-start)/.48); }
    static double seconds(long nanos) { return Math.max(0,nanos)*1e-9; }
    static double ease(double p) { p=Math.max(0,Math.min(1,p)); return p*p*(3-2*p); }
}
