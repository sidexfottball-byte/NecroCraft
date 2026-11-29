package studio.osx2.necrocraft;

/** The server clock is authoritative. Holding a mouse button never generates extra points. */
final class GripResistance {
    private static final int MIN_GAP=2, BEAT=3, GRACE=4;
    private static final double LOOSE_GAIN=.20, IDLE_DRAIN=.9;
    final long deadline;
    private final double gain,decay;
    private long updated,lastPress;
    private int previousGap;
    private boolean pressed,onBeat;
    private double progress;

    GripResistance(long started,int duration,double gain,double decayPerSecond) {
        deadline=started+duration;
        updated=lastPress=started;
        this.gain=gain*.78;
        decay=decayPerSecond/20;
    }
    boolean click(long now) {
        long gap=now-lastPress;
        if(now<updated || now>=deadline || complete() || pressed && gap<MIN_GAP) return false;
        advance(now);
        // Tolerate an uneven 2+4 interval without rewarding a steady stream of 4s.
        onBeat=pressed && (gap<=BEAT || gap==GRACE && previousGap>=MIN_GAP && previousGap+gap<=2*BEAT);
        previousGap=pressed?(int)gap:0;
        pressed=true;
        lastPress=now;
        progress=Math.min(100,progress+gain*(onBeat?1:LOOSE_GAIN));
        return true;
    }
    void advance(long now) {
        long tick=Math.min(now,deadline);
        if(tick<=updated) return;
        if(!complete()) {
            long extra=pressed?Math.max(0,tick-Math.max(updated,lastPress+GRACE)):0;
            progress=Math.max(0,progress-(tick-updated)*decay-extra*IDLE_DRAIN);
        }
        updated=tick;
    }
    boolean steady(long now) {return onBeat && now-lastPress<=GRACE && now<deadline;}
    boolean complete() {return progress>=100;}
    int displayed() {return (int)progress;}
}
