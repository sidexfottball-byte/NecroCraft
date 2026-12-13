package studio.osx2.necrocraft;

public final class StitchContinuousCheck {
    private static double delta(double start, double end) {
        return Math.atan2(Math.sin(end-start), Math.cos(end-start));
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        for (int role=0; role<3; role++) {
            double axis=.7;
            int first=StitchSweep.WIND+StitchSweep.TURN;
            StitchSweep previous=new StitchSweep(role,axis,first);
            int pass=StitchSweep.pass(first);
            for (int tick=first+1; tick<=24000; tick++) {
                StitchSweep sweep=new StitchSweep(role,axis,tick);
                double speed=delta(previous.angle,sweep.angle)*(role==1?-1:1);
                require(speed>.065 && speed<.078, "pause, reversal or angle jump: "+role+" at "+tick);
                require(sweep.reach(0)>.999 && sweep.reach(1)>.999, "unexpected silk retract");
                int next=StitchSweep.pass(tick);
                require(next>=pass && next<=pass+1,"invalid per-pass hit reset");
                previous=sweep;
                pass=next;
            }
        }
        // Both horizontal roles receive the same age and track opposite directions even
        // through a full revolution; the raised variant uses the same running clock.
        for(int age=StitchSweep.WIND+1;age<5000;age++) {
            StitchSweep a=new StitchSweep(0,0,age), b=new StitchSweep(1,0,age);
            require(Math.abs(delta(Math.PI,a.angle+b.angle))<1e-10,"reverse lost synchronisation");
        }
        System.out.println("OK: 3 roles, 20 minutes each; steady direction, uninterrupted threads, matched reverse.");
    }
}
