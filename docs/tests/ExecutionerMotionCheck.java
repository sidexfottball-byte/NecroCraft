package studio.osx2.necrocraft;
public final class ExecutionerMotionCheck {
    public static void main(String[] args) {
        for(int clip=1;clip<=ExecutionerMotion.JAMMED;clip++){
            int duration=ExecutionerMotion.DURATION[clip];
            double[] prev=ExecutionerMotion.pose(clip,0);
            for(int k=1;k<=duration*20;k++){
                double[] next=ExecutionerMotion.pose(clip,k/20.0);
                for(int j=0;j<next.length;j++)
                    if(!Double.isFinite(next[j])||Math.abs(next[j]-prev[j])>.08)throw new AssertionError("pose step "+clip+" joint "+j);
                prev=next;
            }
            for(double v:prev)if(Math.abs(v)>1e-8)throw new AssertionError("end pose");
        }
        for(int clip:new int[]{ExecutionerMotion.EXECUTION,ExecutionerMotion.LUNGE}){
            double[] hit=ExecutionerMotion.pose(clip,ExecutionerMotion.HIT[clip]);
            double[] jam=ExecutionerMotion.pose(ExecutionerMotion.JAMMED,0);
            if(!java.util.Arrays.equals(hit,jam))throw new AssertionError("pinned transition");
        }
        if(ExecutionerMotion.hits(3,1.7,0,0)||!ExecutionerMotion.hits(3,3,0,0))throw new AssertionError("clamp safe zone");
        if(!ExecutionerMotion.rearWeakPoint(-2,0,0)||ExecutionerMotion.rearWeakPoint(2,0,0)||ExecutionerMotion.rearWeakPoint(-1,3,0))throw new AssertionError("rear core");
        for(int clip=0;clip<ExecutionerMotion.JAMMED;clip++)
            if(ExecutionerMotion.exposed(clip,ExecutionerMotion.HIT[clip]+2))throw new AssertionError("ordinary attack exposing core");
        if(!ExecutionerMotion.exposed(ExecutionerMotion.JAMMED,12)||ExecutionerMotion.exposed(ExecutionerMotion.JAMMED,39))throw new AssertionError("opening");
        System.out.println("Distinct continuous clips, pinned transition, rear counter and clamp zone OK");
    }
}
