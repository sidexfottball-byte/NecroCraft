package studio.osx2.necrocraft;

/** Animation-only contact pose. The attack hitbox still follows ExecutionerMotion.blade. */
public final class ExecutionerSeam {
    private static final int[] JOINTS={0,1,2,3,4,5,6,7};

    private ExecutionerSeam(){}

    public static final double DEPTH=.17;

    public static double influence(double age){
        return ExecutionerMotion.smooth(age/2.5)*(1-ExecutionerMotion.smooth((age-30)/5));
    }
    public static double insideFace(double coordinate,int block){
        return Math.max(.13,Math.min(.87,coordinate-block));
    }
    public static double[] point(int x,int y,int z,int code){
        double along=(code>>>1)/256.0;
        return (code&1)==0?new double[]{x,y+1,z+along}:new double[]{x+along,y+1,z};
    }

    /** Solve the curved limb to the chosen contact, keeping its shoulder and elbow joined.
     * Each small correction uses the actual pivots shared with the renderer. */
    public static double[] pin(double[] original,int side,double[] target,double weight){
        return pinSegment(original,side,4,target,weight);
    }

    static double[] pinSegment(double[] original,int side,float segment,double[] target,double weight){
        if(weight<=0)return original;
        double[] pose=original.clone();
        double[] start=ExecutionerParry.sample(ExecutionerMotion.bladePose(original,side),segment);
        double[] goal=new double[3];
        for(int i=0;i<3;i++)goal[i]=start[i]+(target[i]-start[i])*weight;
        for(int step=0;step<18;step++){
            double[] p=ExecutionerParry.sample(ExecutionerMotion.bladePose(pose,side),segment);
            double[] e={goal[0]-p[0],goal[1]-p[1],goal[2]-p[2]};
            double error=norm(e);
            if(error<.000001)break;
            double[][] j=new double[3][JOINTS.length];
            for(int k=0;k<JOINTS.length;k++){
                int a=JOINTS[k];
                pose[a]+=.001;
                double[] q=ExecutionerParry.sample(ExecutionerMotion.bladePose(pose,side),segment);
                pose[a]-=.001;
                for(int r=0;r<3;r++)j[r][k]=(q[r]-p[r])/.001;
            }
            // Damped least squares, so a nearly straight limb cannot whip
            // around as a side of the block changes or a pose approaches release.
            double[][] m=new double[3][4];
            for(int r=0;r<3;r++){
                for(int c=0;c<3;c++){
                    for(int k=0;k<JOINTS.length;k++)m[r][c]+=j[r][k]*j[c][k];
                    if(r==c)m[r][c]+=.007;
                }
                m[r][3]=e[r];
            }
            for(int i=0;i<3;i++){
                double divisor=m[i][i];
                for(int k=i;k<4;k++)m[i][k]/=divisor;
                for(int r=0;r<3;r++)if(r!=i){
                    double mul=m[r][i];
                    for(int k=i;k<4;k++)m[r][k]-=m[i][k]*mul;
                }
            }
            double[] shift=new double[JOINTS.length];
            double max=.16;
            for(int k=0;k<JOINTS.length;k++){
                for(int r=0;r<3;r++)shift[k]+=j[r][k]*m[r][3];
                max=Math.max(max,Math.abs(shift[k]));
            }
            boolean improved=false;
            for(double scale=.16/max;scale>=.005;scale*=.5){
                double[] candidate=pose.clone();
                for(int k=0;k<JOINTS.length;k++){
                    int a=JOINTS[k];
                    candidate[a]=original[a]+Math.max(-.55,Math.min(.55,pose[a]-original[a]+shift[k]*scale));
                }
                double[] q=ExecutionerParry.sample(ExecutionerMotion.bladePose(candidate,side),segment);
                if(norm(new double[]{goal[0]-q[0],goal[1]-q[1],goal[2]-q[2]})<error){
                    pose=candidate;improved=true;break;
                }
            }
            if(!improved)break;
        }
        return pose;
    }
    public static boolean canPin(int side,boolean mirrored,double[] target){
        double[] end=tip(pin(ExecutionerMotion.arm(ExecutionerMotion.JAMMED,0,side,mirrored),side,target,1),side);
        return norm(new double[]{end[0]-target[0],end[1]-target[1],end[2]-target[2]})<.025*.025;
    }
    private static double norm(double[] p){return p[0]*p[0]+p[1]*p[1]+p[2]*p[2];}
    public static double[] tip(double[] pose,int side){return ExecutionerMotion.bladePose(pose,side)[4];}
}
