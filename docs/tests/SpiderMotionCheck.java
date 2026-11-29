package studio.osx2.necrocraft.client;

public final class SpiderMotionCheck {
    public static void main(String[] args) {
        double epsilon=1e-5;
        for(double stance:new double[]{.59,.62}) {
            for(int i=-10000;i<=10000;i++) {
                double phase=i*.01,c=SpiderMotion.cycle(phase);
                if(c<0 || c>=1 || Math.abs(SpiderMotion.sweep(c,stance))>1 || SpiderMotion.lift(c,stance)<0 || SpiderMotion.lift(c,stance)>1) throw new AssertionError("bounds");
                if(c<stance && SpiderMotion.lift(c,stance)!=0) throw new AssertionError("stance contact");
            }
            if(Math.abs(SpiderMotion.sweep(epsilon,stance)-SpiderMotion.sweep(1-epsilon,stance))>1e-7
                    || Math.abs(SpiderMotion.sweep(stance-epsilon,stance)-SpiderMotion.sweep(stance+epsilon,stance))>1e-7
                    || SpiderMotion.lift(stance+epsilon,stance)>1e-7 || SpiderMotion.lift(1-epsilon,stance)>1e-7) throw new AssertionError("endpoints");
        }
        float one=SpiderMotion.follow(0,1,2,.39F),many=0;
        for(int i=0;i<40;i++) many=SpiderMotion.follow(many,1,.05F,.39F);
        if(Math.abs(one-many)>1e-6) throw new AssertionError("frame partition");
        System.out.println("Spider motion: stance contact, smooth loop boundaries, limits and frame invariance verified.");
    }
}
