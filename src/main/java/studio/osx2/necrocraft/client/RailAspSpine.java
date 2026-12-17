package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityRailAsp;
import studio.osx2.necrocraft.GateRules;
import studio.osx2.necrocraft.RailAspStation;
import studio.osx2.necrocraft.RailAspPose;

/**
 * Station boss only. The bind pose spans 153 model pixels; the penalty worm's
 * full mesh spans 563, of which about 414 emerge from the sand. The station is
 * only 19 blocks wide between carriages. Project the ten linked scutes into a
 * loose coil on that floor instead of rotating a 35-block rod about its nose.
 * The head is the target as before; the plates do not create damage volumes.
 */
final class RailAspSpine {
    static final float SCALE=3.68F;
    static final double HEAD_OFFSET=1.50;
    private static final double[] JOINT={16,29,42,55,67,79,91,103,114,124,136.65};
    private static final double[] RADIUS={2.6,2.7,2.7,2.55,2.32,2.04,1.76,1.43,1.14,.79,.43};
    private static final double[] SEED={-34,-78,-119,-155,-175,-188,-195,-215,-249,-287};
    private static final int N=JOINT.length;
    private final double[] x=new double[N],z=new double[N],oldX=new double[N],oldZ=new double[N];
    private int tick=Integer.MIN_VALUE;
    private final double[] layX=new double[N], layZ=new double[N];
    private double layAtX=Double.NaN,layAtZ,layYaw;
    private static double mix(double a,double b,double t){return a+(b-a)*t;}

    private static double length(int i){return (JOINT[i+1]-JOINT[i])*SCALE/16;}

    private void update(EntityRailAsp e,float yaw,Vec3d joint,Vec3d neck){
        if(tick==e.ticksExisted)return;
        double c=Math.cos(Math.toRadians(yaw)),s=Math.sin(Math.toRadians(yaw));
        double cx=GateRules.instanceAt(e.posX)*(double)GateRules.SPACING+.5;
        double rear=neck!=null?neck.z:HEAD_OFFSET+SCALE*(joint==null?1:joint.z);
        double lateral=neck!=null?neck.x:joint==null?0:4*joint.x;
        double rootX=e.posX+s*rear-c*lateral,rootZ=e.posZ-c*rear-s*lateral;
        boolean reset=tick<0||e.ticksExisted-tick>6||Math.hypot(x[0]-rootX,z[0]-rootZ)>13;
        tick=e.ticksExisted;
        System.arraycopy(x,0,oldX,0,N);
        System.arraycopy(z,0,oldZ,0,N);
        // Keep the rear of the neck attached on sharp turns, without snapping
        // all the plates around the head at the same instant.
        x[0]=reset?rootX:x[0]+(rootX-x[0])*.72;
        z[0]=reset?rootZ:z[0]+(rootZ-z[0])*.72;
        double travel=Math.min(1,Math.hypot(e.posX-e.prevPosX,e.posZ-e.prevPosZ)*4.2);
        for(int i=1;i<N;i++) {
            double l=length(i-1);
            if(reset) {
                double a=Math.toRadians(yaw+SEED[i-1]);
                x[i]=x[i-1]+Math.sin(a)*l;
                z[i]=z[i-1]-Math.cos(a)*l;
            } else {
                double dx=x[i]-x[i-1],dz=z[i]-z[i-1];
                double wave=Math.sin(tick*(.138+travel*.018)-i*.71)*(.007+i*.00058+travel*.010);
                x[i]+=dz*wave;
                z[i]-=dx*wave;
            }
        }
        for(int pass=0;pass<(reset?26:10);pass++){
            for(int i=1;i<N;i++){
                for(int j=0;j<i-1;j++){
                    double dx=x[i]-x[j],dz=z[i]-z[j];
                    double d=Math.sqrt(dx*dx+dz*dz),r=RADIUS[i]+RADIUS[j]-.18;
                    if(d<r&&d>.001) {
                        double move=(r-d)/d*.48;
                        x[i]+=dx*move;z[i]+=dz*move;
                        if(j>0){x[j]-=dx*move;z[j]-=dz*move;}
                    }
                }
                double dx=x[i]-e.posX,dz=z[i]-e.posZ;
                double d=Math.sqrt(dx*dx+dz*dz),r=RADIUS[i]+2.65;
                if(d<r&&d>.001&&i>1) {
                    x[i]+=dx*(r-d)/d;z[i]+=dz*(r-d)/d;
                }
            }
            for(int i=N-1;i>0;i--) {
                double dx=x[i]-x[i-1],dz=z[i]-z[i-1];
                double d=Math.hypot(dx,dz);
                if(d<.001)continue;
                double f=(length(i-1)-d)/d*(i==1?1:.5);
                x[i]+=dx*f;z[i]+=dz*f;
                if(i>1){x[i-1]-=dx*f;z[i-1]-=dz*f;}
            }
            for(int i=0;i<N;i++) {
                double edge=RADIUS[i]+.40;
                x[i]=MathHelper.clamp(x[i],cx-9.5+edge,cx+9.5-edge);
                z[i]=MathHelper.clamp(z[i],58+edge,109-edge);
            }
        }
        if(reset) {
            System.arraycopy(x,0,oldX,0,N);
            System.arraycopy(z,0,oldZ,0,N);
        }
    }

    // A relaxed route in the actual track-bed, rather than a coil under the upright head.
    // Aim the shoulders back first; next steer smoothly along the railway if the wagons prevent
    // the whole 35-block body from extending straight backwards. A changing skull never reroutes the tail.
    private void layRoute(EntityRailAsp e){
        float yaw=e.attackYaw();
        if(Math.abs(layAtX-e.posX)<.04 && Math.abs(layAtZ-e.posZ)<.04 && layYaw==yaw)return;
        layAtX=e.posX;layAtZ=e.posZ;layYaw=yaw;
        double centre=RailAspStation.centre(e.posX),a=Math.toRadians(yaw);
        double backX=Math.sin(a),backZ=-Math.cos(a);
        Vec3d atlas=RailAspPose.restShape(e).part(new Vec3d(0,7.1*SCALE/16,HEAD_OFFSET+16*SCALE/16));
        Vec3d n=RailAspPose.world(e.getPositionVector(),yaw,atlas);
        layX[0]=MathHelper.clamp(n.x,centre-6.49,centre+6.49);
        layZ[0]=MathHelper.clamp(n.z,61.35,105.55);
        double loft=layZ[0]-59.5, ahead=107.65-layZ[0];
        double side=ahead-loft+backZ*17.6>=0?1:-1;
        double run=Math.max(10,side>0?ahead:loft);
        double ls=0;
        for(int i=1;i<N;i++)ls+=length(i-1);
        // Long, shallow S, and more curl if the head stopped in the middle of the hall.
        double stride=Math.min(1,run/ls), initial=layX[0]-centre;
        for(int i=1;i<N;i++){
            double l=length(i-1),settling=Math.exp(-(i-1)*.44);
            double arch=Math.sin(i*.48)*(1.12+(1-stride)*2.1);
            double trail=initial*.40+(initial*.60+backX*2)*settling+arch*side;
            double radius=Math.max(RADIUS[i],RADIUS[i-1])+.50,
                    next=centre+MathHelper.clamp(trail,-9.41+radius,9.41-radius);
            double dx=MathHelper.clamp(next-layX[i-1],-l*.88,l*.88);
            layX[i]=layX[i-1]+dx;
            // Each successive plate is lower and further down the tracks, never in front of the jaw.
            double dz=Math.sqrt(Math.max(.05,l*l-dx*dx))*stride;
            layZ[i]=MathHelper.clamp(layZ[i-1]+side*dz,59.15+radius,108.50-radius);
        }
    }

    // A non-solid loop can pass between camera and player. Only fade the
    // individual plate close to the eye, not the whole animal across the room.
    static boolean fadeClose(Vec3d eye,double x,double y,double z,double radius,double height){
        if(eye==null||eye.y<y-.4||eye.y>y+height+.5)return false;
        double gap=Math.hypot(eye.x-x,eye.z-z)-radius;
        if(gap>=1)return false;
        float t=(float)Math.max(0,gap);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDepthMask(false);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1,1,1,.075F+.925F*t*t*(3-2*t));
        return true;
    }

    void draw(BlockbenchModel rig,EntityRailAsp e,float yaw,float pt,Vec3d eye,Vec3d joint,Vec3d neck,
              RailAspPose shape){
        update(e,yaw,joint,neck);
        double px=e.lastTickPosX+(e.posX-e.lastTickPosX)*pt;
        double pz=e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*pt;
        double xx=oldX[0]+(x[0]-oldX[0])*pt;
        double zz=oldZ[0]+(z[0]-oldZ[0])*pt;
        double age=e.poseAge()+pt;
        double wrap=e.pose()==EntityRailAsp.COIL_WIND?.55*RailAspPose.smooth((age-5)/10):
                e.pose()==EntityRailAsp.COIL_HOLD?.55+.45*RailAspPose.smooth(age/6):
                e.pose()==EntityRailAsp.RECOIL && e.tailSide()>0
                        ?(e.tailSide()==2?.55:1)*(1-RailAspPose.smooth(age/11)):0;
        double slam=e.pose()==EntityRailAsp.TAIL_SLAM ?
                RailAspPose.smooth(age/9)*(1-RailAspPose.smooth((age-RailAspPose.SLAM_HIT)/13)):0;
        double strike=RailAspPose.smooth((age-12)/(RailAspPose.SLAM_HIT-12.0));
        Vec3d grip=e.gripMark();
        double strikeHeading=Math.toRadians(e.attackYaw());
        double approach=e.pose()==EntityRailAsp.COIL_HOLD?
                .91-.19*RailAspPose.smooth(age/37)+.034*Math.sin(age*.55):.95;
        double angle=Math.atan2(e.posZ-grip.z,e.posX-grip.x);
        double yy=neck!=null?Math.min(.86,Math.max(-.35,(neck.y-1.63)*.48)):-.105;
        double grounded=shape.grounded, shoulderSlideX=0,shoulderSlideZ=0, lift=0;
        if(grounded>0 && neck!=null){
            layRoute(e);
            double cx=RailAspStation.centre(e.posX);
            Vec3d shoulder=RailAspPose.world(new Vec3d(px,e.posY,pz),yaw,neck);
            double atX=MathHelper.clamp(shoulder.x,cx-6.57,cx+6.57);
            double atZ=MathHelper.clamp(shoulder.z,61.16,105.67);
            shoulderSlideX=MathHelper.clamp(atX-layX[0],-2.1,2.1);
            shoulderSlideZ=MathHelper.clamp(atZ-layZ[0],-2.1,2.1);
            lift=e.pose()==EntityRailAsp.DAZED?.15*(1-grounded):
                    MathHelper.clamp((neck.y-2.05)*.64,0,1.52);
            xx=mix(xx,atX,grounded);zz=mix(zz,atZ,grounded);yy=mix(yy,.030+lift,grounded);
        }
        GlStateManager.pushMatrix();
        GlStateManager.rotate(yaw-180,0,1,0);
        for(int i=0;i<N-1;i++) {
            double nx=oldX[i+1]+(x[i+1]-oldX[i+1])*pt;
            double nz=oldZ[i+1]+(z[i+1]-oldZ[i+1])*pt;
            double ny=i<3&&neck!=null?-.105+yy*.43:-.105;
            if(grounded>0 && neck!=null){
                int n=i+1;
                double cx=RailAspStation.centre(e.posX),radius=Math.max(RADIUS[n],RADIUS[i])+.50;
                double drag=Math.exp(-n*.58);
                double tx=MathHelper.clamp(layX[n]+shoulderSlideX*drag,cx-9.41+radius,cx+9.41-radius);
                double tz=MathHelper.clamp(layZ[n]+shoulderSlideZ*drag,59.15+radius,108.50-radius);
                double flex=e.pose()==EntityRailAsp.EYE_RIDE ? Math.abs(shape.lateral)*.12*drag : 0;
                nx=mix(nx,tx,grounded);nz=mix(nz,tz,grounded);
                ny=mix(ny,.030+lift*drag+flex,grounded);
            }
            if(wrap>.001 && i>=5){
                int at=i-5;
                double a=angle+(at-1)*1.57,rad=at==0?3.0:at==1?1.26:approach;
                double gx=grip.x+Math.cos(a)*rad,gz=grip.z+Math.sin(a)*rad;
                double gy=grip.y-e.posY+(at==0?-.04:at==1?.25:at==2?.55:at==3?.90:1.28);
                nx+=(gx-nx)*wrap;nz+=(gz-nz)*wrap;ny+=(gy-ny)*wrap;
            }
            if(slam>.001 && i>=4){
                double k=(i-3)/6.0,curve=Math.sin(k*Math.PI),side=e.tailSide();
                double sx=Math.cos(strikeHeading), sz=Math.sin(strikeHeading);
                double swing=side*(-2.7+2.7*strike)*(k+.23*curve);
                double tx=e.posX+(grip.x-e.posX)*k+sx*(swing+side*2.7*curve);
                double tz=e.posZ+(grip.z-e.posZ)*k+sz*(swing+side*2.7*curve);
                double cx=RailAspStation.centre(e.posX),radius=RADIUS[i]+.37;
                tx=MathHelper.clamp(tx,cx-9.5+radius,cx+9.5-radius);
                tz=MathHelper.clamp(tz,59+radius,107.5-radius);
                nx=mix(nx,tx,slam);
                nz=mix(nz,tz,slam);
                double arc=(3.25*(1-strike)+.18)*Math.sin(k*1.26);
                ny=mix(ny,Math.max(.018,grip.y-e.posY)*k+arc,slam);
            }
            double dx=nx-xx,dz=nz-zz,dy=ny-yy;
            double stretch=MathHelper.clamp(Math.sqrt(dx*dx+dy*dy+dz*dz)/length(i),(wrap>.02&&i>=5 || slam>.02&&i>=4)?.26:.70,
                    (wrap>.02&&i>=5 || slam>.02&&i>=4)?2.45:1.42);
            GlStateManager.pushMatrix();
            // The body absorbs the head's recoil as a quick travelling flex.
            int contact=e.pose()==EntityRailAsp.LINE?RailAspStation.LINE_WARN:
                    e.pose()==EntityRailAsp.ECHO?RailAspStation.ECHO_WARN:-100;
            double t=e.poseAge()+pt-contact-i*.86;
            double recoil=contact>0 && t>=0 && t<7?Math.sin(t*Math.PI/7)*(.29-i*.020):0;
            double deckPad=grounded*(.028+.61*Math.abs(dy)/Math.max(.5,Math.hypot(dx,dz)));
            GlStateManager.translate(xx-px,Math.max(yy-recoil,-.105+grounded*.105+deckPad),zz-pz);
            GlStateManager.rotate((float)Math.toDegrees(Math.atan2(dx,dz)),0,1,0);
            GlStateManager.rotate((float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))),1,0,0);
            double narrow=i<7?1:1-Math.max(wrap,slam*.42)*.37;
            double restScute=1-grounded*(i<3?.24:.12);
            GlStateManager.scale(4.0*narrow,SCALE*narrow*restScute,stretch*SCALE);
            GlStateManager.translate(0,0,-JOINT[i]/16);
            boolean fade=fadeClose(eye,(xx+nx)*.5,e.posY,(zz+nz)*.5,RADIUS[i]+.36,RADIUS[i]*1.55);
            try {rig.drawBranch("body"+i,false,null,0,null,0,1);}
            finally {if(fade)GL11.glPopAttrib();}
            GlStateManager.popMatrix();
            xx=nx;zz=nz;yy=ny;
        }
        GlStateManager.popMatrix();
    }
}
