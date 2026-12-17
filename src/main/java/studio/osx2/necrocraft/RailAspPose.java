package studio.osx2.necrocraft;

import net.minecraft.util.math.Vec3d;

/** The visible skull and the world-space sword/hand sockets share this pose on both sides. */
public final class RailAspPose {
    public static final int RUN_AT=13, RUN_END=28, TAIL_AT=15, TAIL_LIMIT=60, EYE_LIMIT=100,
            JOIN_LIMIT=18, STUN_LIMIT=99, RECOIL_LIMIT=15, TAIL_TAPS=7,
            EYE_RUSH_AT=34, EYE_RUSH_CHECK=24, EYE_HEAD_TAPS=5, EYE_RUN_TAPS=8, EYE_TAPS=13,
            SLAM_HIT=21, SLAM_END=38;
    public static final double GRIP_HEIGHT=1.81, GRIP_DEPTH=-.099;
    static final int RECOIL_DAZED=-128; // Distinct from the saved age of an eye performance.
    public static final double HEAD_Z=1.50, SCALE_YZ=3.68, SCALE_X=4;
    public static final Vec3d PIVOT=new Vec3d(0,1.42,.34);
    public final double x,y,z,pitch,yaw,roll,height,lateral,grounded;
    private final double xx,xy,xz,yx,yy,yz,zx,zy,zz;

    private RailAspPose(double x,double y,double z,double pitch,double yaw,double roll,
                        double height,double lateral,double grounded){
        this.x=x;this.y=y;this.z=z;this.pitch=pitch;this.yaw=yaw;this.roll=roll;
        this.height=height;this.lateral=lateral;this.grounded=grounded;
        double a=Math.toRadians(pitch),p=Math.cos(a),q=Math.sin(a);
        a=Math.toRadians(roll);double c=Math.cos(a),s=Math.sin(a);
        a=Math.toRadians(yaw);double u=Math.cos(a),v=Math.sin(a);
        xx=u*c;xy=-u*s*p+v*q;xz=u*s*q+v*p;
        yx=height*s;yy=height*c*p;yz=-height*c*q;
        zx=-v*c;zy=v*s*p+u*q;zz=-v*s*q+u*p;
    }
    private static RailAspPose simple(double x,double y,double pitch,double yaw,double roll){
        return new RailAspPose(x,y,0,pitch,yaw,roll,1,0,0);
    }
    public static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    private static double hump(double a,double b,double t){return a<=t&&t<=b?Math.sin(Math.PI*(t-a)/(b-a)):0;}
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}

    private static double fall(double t){
        if(t<=0)return 0;
        if(t>=5.8)return 1;
        double u=t/5.8;
        // Accelerate under its own weight, then decelerate sharply on contact.
        return u*u*(7-10*u+4*u*u);
    }
    private static RailAspPose fallen(double age){
        double slump=fall(age),kick=hump(0,3.8,age),bounce=hump(5.8,8,age);
        return new RailAspPose(-.16*slump,.35*(1-slump)+.052*slump+.20*kick+.11*bounce,
                -.22*slump, 3*kick-13*slump+1.6*bounce, -4*slump,22*slump-2*bounce,
                1-.34*slump,0,smooth((age-.9)/7.6));
    }
    private static RailAspPose thrash(double age){
        double rise=smooth((age-1.6)/11.5), wrench=smooth((age-7)/8.5);
        double t=(age-7)*.53;
        double side=wrench*(.84*Math.sin(t)+.16*Math.sin(t*1.72+.65));
        double buck=rise*(.72*Math.sin(t*1.41-.42)+.28*Math.sin(t*.66+.5));
        return new RailAspPose(-.16*(1-rise)+1.55*side,.052+rise*2.15+.66*buck,
                -.22*(1-rise)+.52*wrench*Math.sin(t*.86-.36),-13+rise*20+15*buck,
                -4*(1-rise)+34*side,22*(1-rise)-29*side, .66+.34*rise,side,1);
    }

    private static RailAspPose running(double age,double runAge,double bank){
        RailAspPose first=thrash(age);
        double w=smooth(runAge/8.5),t=runAge*.58, shake=.52*Math.sin(t)+.18*Math.sin(t*1.57);
        return new RailAspPose(lerp(first.x,.72*shake,w),lerp(first.y,1.30+.24*Math.sin(t*1.34),w),
                lerp(first.z,.27*Math.sin(t*.72),w),lerp(first.pitch,8+6*Math.sin(t*.83),w),
                lerp(first.yaw,14*shake+bank*10,w),lerp(first.roll,-10*shake-15*bank,w),
                lerp(first.height,1,w),lerp(first.lateral,shake+bank*.36,w),1-w);
    }

    private static RailAspPose nominal(int pose,double age){
        if(pose==EntityRailAsp.LUNGE) {
            double crouch=smooth(age/6)*smooth((RUN_AT+3-age)/6);
            double forward=smooth((age-RUN_AT+2)/4)*smooth((RUN_END-age)/5);
            return simple(0,-.31*crouch-.18*forward,12*crouch-5*forward,0,0);
        }
        if(pose==EntityRailAsp.COIL_WIND || pose==EntityRailAsp.COIL_HOLD){
            double sway=pose==EntityRailAsp.COIL_HOLD?.18*Math.sin(age*.24):.19*hump(0,TAIL_AT,age);
            return simple(sway,-.12,8+4*Math.sin(age*.29),0,4*Math.sin(age*.29));
        }
        if(pose==EntityRailAsp.TAIL_SLAM){
            double wind=smooth(age/12)*smooth((SLAM_HIT-age)/6), hit=hump(SLAM_HIT-3,SLAM_HIT+9,age);
            return simple(.38*wind-.24*hit,-.22*wind-.26*hit,10*wind-5*hit,
                    11*wind-9*hit,-8*wind+7*hit);
        }
        if(pose==EntityRailAsp.RECOIL){
            double t=1-smooth(age/RECOIL_LIMIT);
            return simple(0,-.25*t,10*t,0,0);
        }
        return simple(0,0,0,0,0);
    }

    public static RailAspPose restShape(EntityRailAsp e){return fallen(9).fit(e.getPositionVector(),e.attackYaw(),.48); }

    public static RailAspPose at(EntityRailAsp e,double age){
        return at(e,age,e.getPositionVector(),e.presentationYaw(age),e.eyeBank());
    }
    private static RailAspPose at(EntityRailAsp e,double age,Vec3d origin,float heading,double bank){
        return at(e,age,origin,heading,e.eyeVX(),e.eyeVZ(),bank);
    }
    private static RailAspPose at(EntityRailAsp e,double age,Vec3d origin,float heading,double vx,double vz,double bank){
        int pose=e.pose(), started=e.eyeRunAt();
        if(pose==EntityRailAsp.DAZED)return fallen(age).fit(origin,heading,.48);
        if(pose==EntityRailAsp.EYE_RIDE){
            RailAspPose shape=started<0?thrash(age):running(age,Math.max(0,age-started),bank);
            return shape.fit(origin,heading,started<0?.65:.93,age,vx,vz,bank);
        }
        if(pose==EntityRailAsp.RECOIL && e.attackLength()<0){
            double oldAge=-e.attackLength()-1;
            RailAspPose raw=e.attackLength()==RECOIL_DAZED?fallen(9):
                    started<0?thrash(oldAge):running(oldAge,Math.max(0,oldAge-started),bank);
            double t=1-smooth(age/RECOIL_LIMIT);
            return new RailAspPose(raw.x*t,lerp(.405,raw.y,t),raw.z*t,raw.pitch*t,raw.yaw*t,raw.roll*t,
                    lerp(1,raw.height,t),0,raw.grounded*t).fit(origin,heading,.48);
        }
        return nominal(pose,age);
    }
    public static boolean actor(int pose){return pose>=EntityRailAsp.LUNGE && pose<=EntityRailAsp.TAIL_SLAM;}

    // Convex support points of the current station rig's neck/head branch, before the move and
    // relative to PIVOT. Keep visible jaw, fangs and hood out of the platform and the carriages.
    private static final float[] SKULL={
        -2.01250f,-0.61040f,-1.65060f,
        2.01250f,-0.61040f,-1.65060f,
        -1.55750f,-0.68400f,-2.17500f,
        1.55750f,-0.68400f,-2.17500f,
        -2.46250f,4.53700f,-1.04800f,
        -2.46250f,4.53700f,2.48250f,
        2.46250f,4.53700f,-1.04800f,
        2.46250f,4.53700f,2.48250f,
        -2.86750f,1.51710f,-1.37920f,
        -2.86750f,3.12710f,-1.37920f,
        2.86750f,1.51710f,-1.37920f,
        2.86750f,3.12710f,-1.37920f,
        -1.51750f,4.95100f,-0.87320f,
        -1.51750f,4.95100f,2.02940f,
        1.51750f,4.95100f,-0.87320f,
        1.51750f,4.95100f,2.02940f,
        -1.93500f,0.67760f,-2.50850f,
        -1.93500f,2.39340f,-2.50850f,
        1.93500f,0.67760f,-2.50850f,
        1.93500f,2.39340f,-2.50850f,
        -1.48750f,2.24160f,-2.61890f,
        -1.48750f,2.51070f,-2.61890f,
        1.48750f,2.24160f,-2.61890f,
        1.48750f,2.51070f,-2.61890f,
        -2.24500f,0.41540f,-2.04390f,
        2.24500f,0.41540f,-2.04390f,
        -3.14406f,2.81178f,-1.04041f,
        -3.15822f,2.75956f,2.04342f,
        -2.74193f,4.29563f,-1.01372f,
        -2.75608f,4.24340f,2.07011f,
        -3.47267f,0.67896f,0.04910f,
        -3.47267f,0.67896f,2.60670f,
        -2.71352f,4.38213f,-0.62444f,
        -2.71085f,4.35874f,0.72315f,
        -2.73461f,2.63652f,-1.58274f,
        -1.56107f,1.33942f,-2.56654f,
        3.14406f,2.81178f,-1.04041f,
        3.15822f,2.75956f,2.04342f,
        2.74193f,4.29563f,-1.01372f,
        2.75608f,4.24340f,2.07011f,
        3.47267f,0.67896f,0.04910f,
        3.47267f,0.67896f,2.60670f,
        2.71352f,4.38213f,-0.62444f,
        2.71085f,4.35874f,0.72315f,
        2.73461f,2.63652f,-1.58274f,
        1.56107f,1.33942f,-2.56654f,
        -2.56000f,-0.82200f,2.14900f,
        -2.56000f,-0.82200f,5.18500f,
        -2.56000f,2.66710f,5.18500f,
        2.56000f,-0.82200f,2.14900f,
        2.56000f,-0.82200f,5.18500f,
        2.56000f,2.66710f,5.18500f,
        -1.65250f,-1.01750f,1.62000f,
        -1.65250f,-1.01750f,5.04700f,
        1.65250f,-1.01750f,1.62000f,
        1.65250f,-1.01750f,5.04700f,
    };

    /** Fit the same visible pose and grappling sockets on the client and the authority. 'y' is
     * lower-jaw clearance here, not a model translation; lower it onto the platform, not inside it. */
    private RailAspPose fit(Vec3d origin,float heading,double riderPadding){
        return fit(origin,heading,riderPadding,-1,0,0,0);
    }
    private RailAspPose fit(Vec3d origin,float heading,double riderPadding,double riderAge,double vx,double vz,double bank){
        double a=Math.toRadians(heading),c=Math.cos(a),s=Math.sin(a);
        double minY=Double.POSITIVE_INFINITY,minX=minY,minZ=minY,maxX=-minY,maxZ=-minY;
        for(int i=0;i<SKULL.length;i+=3){
            double q=SKULL[i],r=SKULL[i+1],p=SKULL[i+2];
            double lx=PIVOT.x+x+xx*q+xy*r+xz*p, lz=PIVOT.z+z+zx*q+zy*r+zz*p;
            double wx=-c*lx+s*lz,wz=-s*lx-c*lz;
            minX=Math.min(minX,wx);maxX=Math.max(maxX,wx);
            minZ=Math.min(minZ,wz);maxZ=Math.max(maxZ,wz);
            minY=Math.min(minY,PIVOT.y+yx*q+yy*r+yz*p);
        }
        // Reserve room for both hands and each rider throughout the faster head swing.
        for(int side=-1;side<=1;side+=2){
            Vec3d k=gripLocal(side).addVector(side*.11,0,-.32).subtract(PIVOT);
            double lx=PIVOT.x+x+xx*k.x+xy*k.y+xz*k.z,lz=PIVOT.z+z+zx*k.x+zy*k.y+zz*k.z;
            double wx=-c*lx+s*lz,wz=-s*lx-c*lz;
            minX=Math.min(minX,wx-riderPadding);maxX=Math.max(maxX,wx+riderPadding);
            minZ=Math.min(minZ,wz-riderPadding);maxZ=Math.max(maxZ,wz+riderPadding);
        }
        double rise=0;
        if(riderAge>=0){
            // The hilt alone does not bound the player's feet under lateral acceleration.
            // Fit the skull and both exact foot boxes together, not a rider independently of its sword.
            RailAspPose floor=new RailAspPose(x,y-minY,z,pitch,yaw,roll,height,lateral,grounded);
            for(int side=-1;side<=1;side+=2){
                Vec3d foot=Frame.rider(floor,origin,heading,vx,vz,bank,riderAge,side).feet.subtract(origin);
                minX=Math.min(minX,foot.x-.44);maxX=Math.max(maxX,foot.x+.44);
                minZ=Math.min(minZ,foot.z-.51);maxZ=Math.max(maxZ,foot.z+.51);
                rise=Math.max(rise,.12-foot.y);
            }
        }
        double centre=RailAspStation.centre(origin.x);
        double dx=clampOffset(centre-9.46-origin.x-minX,centre+9.46-origin.x-maxX);
        double dz=clampOffset(58.10-origin.z-minZ,108.81-origin.z-maxZ);
        return new RailAspPose(x-c*dx-s*dz,y-minY+rise,z+s*dx-c*dz,pitch,yaw,roll,height,lateral,grounded);
    }
    private static double clampOffset(double lo,double hi){return lo>0?lo:Math.min(0,hi);}

    /** A point on the visible front face, in the scaled model before the head's movement. */
    public static Vec3d eyeLocal(int side){return new Vec3d(side*8.785*SCALE_X/16,15.885*SCALE_YZ/16,
            HEAD_Z-11.04*SCALE_YZ/16);}
    public static Vec3d gripLocal(int side) {
        return eyeLocal(side).addVector(side*.16,.05,-1.03);
    }
    public Vec3d part(Vec3d v){
        double q=v.x-PIVOT.x,r=v.y-PIVOT.y,p=v.z-PIVOT.z;
        return new Vec3d(PIVOT.x+x+xx*q+xy*r+xz*p,PIVOT.y+y+yx*q+yy*r+yz*p,
                PIVOT.z+z+zx*q+zy*r+zz*p);
    }
    public static Vec3d world(Vec3d centre,float heading,Vec3d local) {
        double a=Math.toRadians(heading), c=Math.cos(a),s=Math.sin(a);
        return centre.addVector(-c*local.x+s*local.z,local.y,-s*local.x-c*local.z);
    }
    public static final class Rider {
        public final Vec3d grip,feet;
        public final float heading,pitch,roll;
        public final double lift;
        private Rider(Vec3d grip,Vec3d feet,float heading,float pitch,float roll,double lift){
            this.grip=grip;this.feet=feet;this.heading=heading;this.pitch=pitch;this.roll=roll;this.lift=lift;
        }
    }

    public static final class Frame {
        public final RailAspPose shape;
        private final Vec3d origin;
        private final float heading;
        private final double vx,vz,bank,age;
        private Frame(EntityRailAsp e,double age,Vec3d origin,float heading,double vx,double vz,double bank){
            this.shape=at(e,age,origin,heading,vx,vz,bank);this.heading=heading;this.origin=origin;
            this.vx=vx;this.vz=vz;this.bank=bank;this.age=age;
        }
        public Vec3d point(Vec3d local){return world(origin,heading,shape.part(local));}
        public Vec3d eye(int side){return point(eyeLocal(side));}
        public Vec3d hands(int side){return point(gripLocal(side));}
        public Rider rider(int side){return rider(shape,origin,heading,vx,vz,bank,age,side);}
        private static Rider rider(RailAspPose shape,Vec3d origin,float heading,double vx,double vz,double bank,double age,int side){
            Vec3d h=world(origin,heading,shape.part(gripLocal(side))),eye=world(origin,heading,shape.part(eyeLocal(side)));
            Vec3d forward=new Vec3d(eye.x-h.x,0,eye.z-h.z).normalize();
            Vec3d across=new Vec3d(-forward.z,0,forward.x);
            double wobble=.20*Math.sin(age*.53-.55)*smooth((age-5)/10)+.36*bank;
            Vec3d trailing=forward.scale(-.19).add(across.scale(wobble)).addVector(-.42*vx,0,-.42*vz);
            if(trailing.lengthSquared()>.81)trailing=trailing.normalize().scale(.9);
            float facing=EntityRailAsp.heading(forward.x,forward.z);
            double a=Math.toRadians(facing),c=Math.cos(a),q=Math.sin(a);
            double localX=c*trailing.x+q*trailing.z,localZ=-q*trailing.x+c*trailing.z;
            double lift=Math.max(1.02,Math.min(GRIP_HEIGHT,h.y-origin.y-.09));
            double spin=Math.atan2(-localX,lift);
            double pivot=Math.atan2(localZ,Math.hypot(lift,localX))-Math.atan2(GRIP_DEPTH,lift);
            // Compose the identical pivot used by the drawn player, around the hilt (not the feet).
            Vec3d shaft=new Vec3d(-Math.sin(spin)*(lift*Math.cos(pivot)-GRIP_DEPTH*Math.sin(pivot)),
                    Math.cos(spin)*(lift*Math.cos(pivot)-GRIP_DEPTH*Math.sin(pivot)),
                    lift*Math.sin(pivot)+GRIP_DEPTH*Math.cos(pivot));
            Vec3d foot=h.subtract(world(Vec3d.ZERO,facing,shaft));
            return new Rider(h,foot,facing,(float)Math.toDegrees(pivot),(float)Math.toDegrees(spin),lift);
        }
        public Vec3d feet(int side){return rider(side).feet;}
    }
    public static Frame project(EntityRailAsp e,double age,Vec3d origin,float heading,double vx,double vz,double bank){
        return new Frame(e,age,origin,heading,vx,vz,bank);
    }
    private static Frame current(EntityRailAsp e,double age){
        return project(e,age,e.getPositionVector(),e.presentationYaw(age),e.eyeVX(),e.eyeVZ(),e.eyeBank());
    }
    public static Frame renderFrame(EntityRailAsp e,float pt){
        return project(e,e.poseAge()+pt,new Vec3d(e.lastTickPosX+(e.posX-e.lastTickPosX)*pt,
                e.lastTickPosY+(e.posY-e.lastTickPosY)*pt,e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*pt),
                e.renderHeading(pt),e.eyeVX(),e.eyeVZ(),e.eyeBank());
    }
    public static Vec3d eye(EntityRailAsp e,int side,double age){return current(e,age).eye(side);}
    public static Vec3d feet(EntityRailAsp e,int side,double age){return current(e,age).feet(side);}
}
