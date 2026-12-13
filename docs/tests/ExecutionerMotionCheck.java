package studio.osx2.necrocraft;

public final class ExecutionerMotionCheck {
    public static void main(String[] args) {
        for(int clip=1;clip<=5;clip++){
            int duration=ExecutionerMotion.DURATION[clip];
            for(double v:ExecutionerMotion.pose(clip,0))if(v!=0)throw new AssertionError("attack start");
            for(double v:ExecutionerMotion.pose(clip,duration))if(v!=0)throw new AssertionError("attack end");
            double[] prev=ExecutionerMotion.pose(clip,0);
            for(int step=1;step<=duration*20;step++){
                double[] next=ExecutionerMotion.pose(clip,step/20.0);
                for(int i=0;i<next.length;i++)if(Math.abs(next[i]-prev[i])>.061)throw new AssertionError("pose jump");
                prev=next;
            }
            if(!ExecutionerMotion.exposed(clip,ExecutionerMotion.HIT[clip]+5))throw new AssertionError("shell exposure");
        }
        if(ExecutionerMotion.hits(3,1.7,0,0)||!ExecutionerMotion.hits(3,3,0,0))throw new AssertionError("safe head");
        if(ExecutionerMotion.hits(1,-2,0,0)||!ExecutionerMotion.hits(4,-2,0,0))throw new AssertionError("rear sweep");
        System.out.println("Five continuous attacks, exposure and safe zone OK");
    }
}
