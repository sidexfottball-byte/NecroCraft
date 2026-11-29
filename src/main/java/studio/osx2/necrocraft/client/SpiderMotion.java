package studio.osx2.necrocraft.client;

/** Shared eased, periodic foot path. Duty cycle leaves each foot planted most of the stride. */
final class SpiderMotion {
    private SpiderMotion() {}
    static double ease(double t) {
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }
    static double cycle(double radians) {
        double turn=radians/(2*Math.PI);
        return turn-Math.floor(turn);
    }
    static double sweep(double cycle,double stance) {
        return cycle<stance ? 1-2*ease(cycle/stance) : 2*ease((cycle-stance)/(1-stance))-1;
    }
    static double lift(double cycle,double stance) {
        if(cycle<=stance) return 0;
        double arc=Math.sin(Math.PI*(cycle-stance)/(1-stance));
        return arc*arc;
    }
    static float follow(float value,float target,float dt,float speed) {
        return target+(value-target)*(float)Math.exp(-Math.max(0,dt)*speed);
    }
}
