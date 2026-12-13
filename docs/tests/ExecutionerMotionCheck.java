package studio.osx2.necrocraft;
public final class ExecutionerMotionCheck {
    public static void main(String[] args) {
        for(int clip=1;clip<=ExecutionerMotion.JAMMED;clip++){
            for(int side=0;side<2;side++){
                int duration=ExecutionerMotion.DURATION[clip];
                double[] prev=ExecutionerMotion.arm(clip,0,side,false);
                for(int step=1;step<=duration*20;step++){
                    double[] next=ExecutionerMotion.arm(clip,step/20.0,side,false);
                    for(int j=0;j<next.length;j++)if(!Double.isFinite(next[j])||Math.abs(next[j]-prev[j])>.08)throw new AssertionError("pose jump");
                    prev=next;
                }
                if(!java.util.Arrays.equals(prev,ExecutionerMotion.arm(0,0,side,false)))throw new AssertionError("end");
            }
        }
        for(int clip:new int[]{ExecutionerMotion.EXECUTION,ExecutionerMotion.LUNGE})for(boolean mirror:new boolean[]{false,true}){
            int side=mirror?1:0;
            double[][] hit=ExecutionerMotion.blade(clip,ExecutionerMotion.HIT[clip],side,mirror);
            double[][] stuck=ExecutionerMotion.blade(ExecutionerMotion.JAMMED,0,side,mirror);
            double[][] pull=ExecutionerMotion.blade(ExecutionerMotion.JAMMED,34,side,mirror);
            if(!java.util.Arrays.deepEquals(hit,stuck))throw new AssertionError("pinned blade shifted");
            if(Math.abs(hit[4][1])>.13||pull[4][1]<hit[4][1]+.6)throw new AssertionError("blade did not plant and lift");
            if(!ExecutionerMotion.active(clip,ExecutionerMotion.HIT[clip],side,mirror)
                    ||ExecutionerMotion.active(clip,ExecutionerMotion.HIT[clip],1-side,mirror))throw new AssertionError("inactive arm");
        }
        if(!ExecutionerMotion.safeClamp(1.7,0)||ExecutionerMotion.safeClamp(3,0))throw new AssertionError("clamp");
        if(!ExecutionerMotion.rearWeakPoint(-2,0,0)||ExecutionerMotion.rearWeakPoint(2,0,0))throw new AssertionError("core");
        System.out.println("Both scythes: continuous motion, exact shared planted endpoints, actual pull-out, no inactive-arm hits.");
    }
}
