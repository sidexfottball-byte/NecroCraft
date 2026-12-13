package studio.osx2.necrocraft;

import net.minecraft.util.math.AxisAlignedBB;
import static java.lang.Math.*;

/** The renderer and server sample the same two independent strands, in model pixels. */
public final class StitchSweep {
    static final int WIND=34, TURN=44, END=WIND+TURN, SLOT=98, OPEN=150;
    public static double smooth(double x){x=min(1,max(0,x));return x*x*(3-2*x);}
    public static double pulse(double t,double c,double w){double a=(t-c)/w;return exp(-a*a);}
    public final double t,angle,spin,height,head,tail,headZ,tailZ,progress;
    public final boolean high;
    private final double sin,cos;
    private final int dir;
    private static final double CRUISE = (3 - sqrt(3)) / 6;
    private static double halfTurns(double age) {
        double u = (age - WIND) / TURN;
        return u <= CRUISE ? smooth(u) : smooth(CRUISE) + u - CRUISE;
    }
    static int pass(int age) { return (int)floor(halfTurns(age)); }

    public StitchSweep(int role, double axis, double age){
        high=role==2;
        double motionTime = age < WIND ? age*2.16/WIND : 2.16+(age-WIND)*3.96/TURN;
        // Play the original cast once. Keep sampling the active pose and silk without
        // ever reaching the brake/retract keys or jumping back to the windup.
        t = motionTime <= 4 ? motionTime : 4 + 1.5*sin((motionTime-4)/1.5);
        progress = halfTurns(age)%2;
        spin = sin(PI*smooth(min(.5,(age-WIND)/TURN)));
        double load=pulse(t,.73,.36),shoot=pulse(t,1.045,.16),back=pulse(t,1.34,.19);
        double plant=pulse(t,1.88,.27),brake=pulse(t,6.20,.33),pull=pulse(t,7.36,.38);
        double breath=sin(t*4*PI/8.6);
        dir=role==1?-1:1;
        angle=axis+(role==1?PI:0)+dir*(PI*(progress-smooth((t-7.75)/.83))-.22*pulse(t,.82,.39)+.062*pulse(t,6.42,.19));
        sin=sin(angle);cos=cos(angle);
        height=7.65+.30*breath-1.88*load+1.23*shoot+.52*back-.85*plant+
                spin*(.64+.26*sin(12*PI*progress))-1.32*brake+.49*pulse(t,6.61,.23)-.95*pull;
        headZ=-6+.76*load-1.82*shoot+.56*back-.42*spin+.52*pull;
        tailZ=4-.68*load+1.43*back-.44*plant-.61*pull;
        head=.025+.055*breath+.22*load-.255*shoot+.10*back+.09*brake-.10*spin;
        tail=.082+.033*breath-.105*load+.22*back-.085*plant+.066*spin+.1*pull;
    }
    public double reach(int side){
        double u=max(0,min(1,(t-.93-.23*side)/.62));
        return (1.68*u-.68*u*u)*(1-smooth((t-6.89-.11*side)/.79));
    }
    public double originZ(int side){
        return side==0?headZ-4.95*cos(head)+1.65*sin(head):tailZ+16.98*cos(tail);
    }
    public double originY(int side){
        return side==0?-.8+1.65*cos(head)+4.95*sin(head):-.4-16.98*sin(tail);
    }
    public double wall(AxisAlignedBB box,double px,double pz,int side){
        int dir=side==0?-1:1;
        double dx=dir*sin,dz=-dir*cos;
        double a=(dx<0?px-box.minX:box.maxX-px)/max(1e-7,abs(dx));
        double b=(dz<0?pz-box.minZ:box.maxZ-pz)/max(1e-7,abs(dz));
        return dir*16*min(a,b);
    }
    public double bend(int side,double q){
        double fire=t-.93-.23*side, local=fire-.62-(1-q)*.55,release=t-5.91-q*.59;
        double whip=sin(local*15)*pulse(local,.15,.23),recoil=sin(release*13)*pulse(release,.2,.36);
        return dir*(side==0?-1:1)*4*q*(1-q)*reach(side)*
                (7.8*spin+(.95+.62*(1-smooth(spin*1.6)))*sin(6*t-q*4+side*.9)+2.1*whip-2.35*recoil+
                 3.1*pulse(fire,.32,.25)*sin(9*q-14*fire)+3.6*smooth((t-6.89-side*.11)/.79)*sin(9*q+11*t));
    }
    public double vertical(int side,double q){
        double fire=t-.93-.23*side, local=fire-.62-(1-q)*.55,release=t-5.91-q*.59;
        double w=4*q*(1-q)*reach(side);
        double slack=(side==0?4.95:6.15)*(1-.9*smooth(spin*1.6))*smooth((fire-.12)/.77);
        double dip=w*(slack+1.75*sin(local*15)*pulse(local,.15,.23)+1.4*sin(release*13)*pulse(release,.2,.36)+.54*sin(6.8*t-5*q));
        double bow=sin(PI*min(1,max(0,fire/.62)))*(4.1*q+2.9*w)+pulse(fire,.32,.25)*w*sin(14*fire-q*7)*1.78;
        double target=originY(side)+(height-(high?11.2:8)-originY(side))*q*reach(side)+dip-bow;
        return high?min(target,height-10.3):min(target,height-.89);
    }
    // Rotate the player's centre back to strand space. Allow for the width of the player's feet.
    boolean touches(EntityCrimsonStitcher e,AxisAlignedBB player){
        double dx=((player.minX+player.maxX)*.5-e.posX)*16,dz=((player.minZ+player.maxZ)*.5-e.posZ)*16;
        double x=dx*cos+dz*sin,z=dx*sin-dz*cos;
        int side=z<0?0:1;
        double start=originZ(side),end=wall(e.room(),e.posX,e.posZ,side);
        double q=(z-start)/(end-start);
        if(q<0||q>1||abs(x-bend(side,q))>5.9)return false;
        double y=e.posY+(height-vertical(side,q))/16;
        return player.minY<=y+.045 && player.maxY>=y-.045;
    }
}
