package studio.osx2.necrocraft;

/** The plate and the following shortened swing are independent for each claw. */
public final class ExecutionerPlate {
    private ExecutionerPlate(){}
    public static final double REACH=4.0, RADIUS=.50;
    public static int bit(int side){return 1<<side;}
    public static int side(boolean mirror){return mirror?1:0;}

    /** Fold the elbow rather than changing attack timing or shrinking its hitbox invisibly. */
    public static void fold(double[] arm,double age){
        double w=ExecutionerMotion.smooth(age/2)*(1-ExecutionerMotion.smooth((age-7)/9));
        arm[2]+=1.20*w;
        arm[4]+=.32*w;
    }

    /** First intersection of a unit ray with a sphere; -1 if outside the allowed reach. */
    public static double contact(double x,double y,double z,double vx,double vy,double vz){
        double along=x*vx+y*vy+z*vz;
        double inside=RADIUS*RADIUS-(x*x+y*y+z*z-along*along);
        if(inside<0)return -1;
        double root=Math.sqrt(inside);
        double t=Math.max(0,along-root);
        return along+root>=0&&t<=REACH?t:-1;
    }
}
