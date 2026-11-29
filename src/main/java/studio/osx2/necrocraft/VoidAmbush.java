package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Server rules for the Void Queen's single-use bait window and locked counterattack. */
final class VoidAmbush {
    static final int WAIT=480, WARN=14, BAIT_COUNT=5;
    private static final double[] RADII={7.5,8.75,10,6.25};
    private static final double MIN_REAR_COS=.70, DODGE_RADIUS=2.25;
    final long expires;
    private static final int ALL=(1<<BAIT_COUNT)-1;
    private int hits;

    VoidAmbush(long now) { expires=now+WAIT; }
    boolean waiting(long now) { return !complete() && now<expires; }
    boolean hit(int index,long now) {
        if (!waiting(now) || index<0 || index>=BAIT_COUNT || struck(index)) return false;
        hits|=1<<index;
        return true;
    }
    boolean struck(int index) { return (hits & (1<<index))!=0; }
    int count() { return Integer.bitCount(hits); }
    boolean complete() { return hits==ALL; }
    interface Ground<P> { P at(double dx,double dz); }

    static <P> List<P> arrange(double angle,Ground<P> ground,ToDoubleFunction<P> x,ToDoubleFunction<P> z) {
        List<P> best=new ArrayList<>(BAIT_COUNT), pool=new ArrayList<>();
        for(double radius:RADII) for(int offset=0;offset<5;offset++) {
            List<P> ring=new ArrayList<>(BAIT_COUNT);
            for(int i=0;i<BAIT_COUNT;i++) {
                double a=angle+(i+offset/5.0)*2*Math.PI/BAIT_COUNT;
                P p=ground.at(Math.cos(a)*radius,Math.sin(a)*radius);
                if(p!=null) {pool.add(p);addSpaced(ring,p,x,z);}
            }
            if(ring.size()==BAIT_COUNT) return ring;
            if(ring.size()>best.size()) best=ring;
        }
        // Square arenas have usable corners that are outside the circular samples.
        for(int i=-1;i<=1;i++) for(int j=-1;j<=1;j++) {
            if(i==0 && j==0) continue;
            P p=ground.at(i*8.5,j*8.5);
            if(p!=null) pool.add(p);
        }
        for(int start=0;start<pool.size() && best.size()<BAIT_COUNT;start++) {
            List<P> spread=new ArrayList<>(BAIT_COUNT);
            for(int i=0;i<pool.size() && spread.size()<BAIT_COUNT;i++)
                addSpaced(spread,pool.get((start+i)%pool.size()),x,z);
            if(spread.size()>best.size()) best=spread;
        }
        return best;
    }

    private static <P> void addSpaced(List<P> set,P position,ToDoubleFunction<P> x,ToDoubleFunction<P> z) {
        for(P prior:set) if(!separated(x.applyAsDouble(position)-x.applyAsDouble(prior),
                z.applyAsDouble(position)-z.applyAsDouble(prior))) return;
        set.add(position);
    }
    // Queens are 5.5 blocks wide; separate their horizontal boxes with a little clearance.
    static boolean separated(double dx,double dz) {return Math.max(Math.abs(dx),Math.abs(dz))>=5.75;}

    static boolean behind(double dx,double dz,double rearX,double rearZ) {
        double distance=Math.hypot(dx,dz);
        return distance>=3.3 && distance<=4.85 && dx*rearX+dz*rearZ>=distance*MIN_REAR_COS;
    }
    static boolean withinMark(double dx,double dy,double dz) {
        return dx*dx+dz*dz<=DODGE_RADIUS*DODGE_RADIUS && Math.abs(dy)<=1.6;
    }
}
