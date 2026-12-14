package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.ExecutionerParry;

/** Visual look only. The server's collision and the held blade keep their original yaw. */
final class ExecutionerGaze {
    static final double PIXEL=1.15/16;
    static final double HEAD_X=0, HEAD_UP=12*PIXEL, HEAD_FORWARD=18*PIXEL;
    private ExecutionerGaze(){}

    static double weight(int phase,double age){
        if(phase==ExecutionerParry.HOLD)return ExecutionerParry.flow(age/2.65);
        if(phase==ExecutionerParry.RECOIL||phase==ExecutionerParry.BREAK)
            return 1-ExecutionerParry.flow((age-1.6)/(ExecutionerParry.SWORD_RETURN-1.6));
        return 0;
    }

    /** Returns head yaw, pitch and neck offset in model-local block units. */
    static double[] aim(double bodyYaw,double dx,double dy,double dz,double weight){
        double heading=Math.toRadians(bodyYaw), c=Math.cos(heading), s=Math.sin(heading);
        double lateral=dx*c+dz*s, forward=dz*c-dx*s;
        double sideAngle=Math.atan2(-lateral,forward-HEAD_FORWARD);
        double reach=.22*weight*Math.sin(-sideAngle);
        double stretch=.18*weight*ExecutionerParry.flow((Math.abs(sideAngle)-.55)/1.20);
        double localX=lateral-reach, localZ=forward-HEAD_FORWARD-stretch;
        double height=dy-HEAD_UP-.07;
        return new double[]{Math.atan2(-localX,localZ),-Math.atan2(height,Math.max(.06,Math.hypot(localX,localZ))),reach,stretch};
    }
}
