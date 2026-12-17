package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.util.math.Vec3d;

/** Restoration only: an open, mint-glass vault built from angular ribs and corner-set tiles. */
public final class RestorationDomeMesh {
    private static final int SIDES=48, SECTORS=8;
    private static final double[] C=new double[SIDES], S=new double[SIDES];
    private static final int MINT=0x9ff6ca, MINT_SHADOW=0x3a9c7d, PALE=0xdbffe3, GOLD=0xf0d89a;
    static {
        for (int i=0;i<SIDES;i++){double a=i*Math.PI*2/SIDES;C[i]=Math.cos(a);S[i]=Math.sin(a);}
    }
    private RestorationDomeMesh() {}

    /** Draws into an existing GL_TRIANGLES/POSITION_COLOR buffer. All distances are blocks. */
    public static void shell(BufferBuilder b,Vec3d origin,float radius,double age,int duration) {
        if (!(radius>0F) || !Float.isFinite(radius) || !(age>=0. && age<duration)) return;
        double left=duration-age;
        double life=smooth(left/18.), rise=smooth(age/15.);
        double collapse=smooth((26.-left)/26.);
        double foundation=.69+.31*smooth(age/4.);
        double r=radius, startY=.027, tall=r*.74;
        // 48 short chords. Outer vertices remain exactly on the true gameplay circle.
        for (int i=0;i<SIDES;i++) {
            int j=(i+1)%SIDES;
            double sweep=.5+.5*Math.cos(i*Math.PI/12-age*.105);
            int tie=i%6;
            double inner=r-Math.min(r*.12,tie==0?.135:.081);
            quad(b,point(origin,i,r,startY),point(origin,j,r,startY),
                point(origin,j,inner,startY),point(origin,i,inner,startY),
                tie==0?GOLD:MINT,(int)((tie==0?177:121+32*sweep)*life*foundation));
            if(tie==0 || tie==1 || tie==5) {
                double yTop=startY+(tie==0?.10:.052)*foundation;
                quad(b,point(origin,i,r-.003,startY),point(origin,j,r-.003,startY),
                    point(origin,j,r-.003,yTop),point(origin,i,r-.003,yTop),
                    tie==0?GOLD:MINT_SHADOW,(int)(146*life*foundation));
            }
        }
        if(age<20.) lift(b,origin,r,age,life);
        if(left<=26.) unravel(b,origin,r,tall,left);
        if (rise<.01) return;
        // Dodecagonal profile in elevation. Eight meridians have a bright inner bevel.
        int levels=10;
        for (int k=0;k<SECTORS;k++) {
            int idx=k*SIDES/SECTORS;
            double side=smooth((age-.24*(k%3))/14.);
            // Remove the topmost bands in order, rather than fading a complete dome in place.
            double roof=1.-collapse*(.86+.12*(k%3)/2.);
            for(int j=0;j<levels;j++){
                double a=j/(double)levels, z=(j+1.)/levels;
                if (a>=Math.min(side,roof)) break;
                z=Math.min(z,Math.min(side,roof));
                double ri=radial(r*.9995,a), ro=radial(r*.9995,z);
                double ya=startY+height(tall,a), yb=startY+height(tall,z);
                double w=Math.min(r*.04,.046-.022*a), w2=Math.min(r*.04,.046-.022*z);
                Vec3d q=meridian(origin,idx,ri,ya,0), p=meridian(origin,idx,ro,yb,0);
                Vec3d l=meridian(origin,idx,ri,ya,-w), L=meridian(origin,idx,ro,yb,-w2);
                Vec3d m=meridian(origin,idx,ri,ya,w), M=meridian(origin,idx,ro,yb,w2);
                double flash=.5+.5*Math.cos(age*.16-j*.89-k*.68);
                double tip=Math.abs((a+z)*.5-side);
                double rail=age<18.?1.-smooth(tip/.27):0.;
                if(age>=18. && left>26.) {
                    double chase=((age-18.)/24.+(k%2)*.18)%1.18;
                    rail=1.-smooth(Math.abs((a+z)*.5-chase)/.15);
                }
                int alpha=(int)((97+24*flash+59*rail)*life*smooth(age/4.));
                quad(b,l,q,p,L,MINT,alpha);
                quad(b,q,m,M,p,j==0||rail>.47?GOLD:PALE,(int)(alpha*.86));
                // Short offset tiles adjacent to alternating ribs; no enclosing glass sheet.
                if(j==2 || j==5 || (j==7 && (k&1)==0)) {
                    double wing=(k%2==0?1.:-1.)*Math.min(r*.08,j==2?.26:j==5?.21:.14);
                    Vec3d panel0=meridian(origin,idx,ri,ya,wing);
                    Vec3d panel1=meridian(origin,idx,ro,yb,wing*.74);
                    quad(b,q,p,panel1,panel0,j==5?MINT:MINT_SHADOW,(int)((22+16*flash)*life));
                    quad(b,panel0,panel1,meridian(origin,idx,ro,yb,wing*.74-.016),
                        meridian(origin,idx,ri,ya,wing-.016),MINT,(int)(59*life));
                }
                if (z>=side && side<.997) {
                    quad(b,l,L,M,m,GOLD,(int)(110*life*smooth(age/4.)));
                }
            }
        }
        if(rise>.92 && collapse<.065) {
            double tint=smooth((rise-.92)/.08)*life*(1.-smooth(collapse/.065));
            double y=startY+tall, jewel=Math.min(.10,r*.05);
            for(int k=0;k<4;k++){
                int i=k*12,j=(i+12)%SIDES;
                tri(b,point(origin,i,jewel,y),point(origin,j,jewel,y),origin.addVector(0,y+.099,0),
                    (k%2==0?GOLD:PALE),(int)(145*tint));
            }
        }
    }

    /** Mint/gold chips leave the ground band, but never read as an HP event at player feet. */
    private static void lift(BufferBuilder b,Vec3d o,double r,double age,double life) {
        for(int i=0;i<24;i++) {
            double lag=(i*17%19)*.42;
            double u=(age-lag)/(7.+(i%5)*.63);
            if(u<=0. || u>=1.)continue;
            int dir=(i*11)%SIDES;
            double w=Math.min(.030+(i%4)*.009,r*.022);
            double rr=r*(.965-(.10+(i%3)*.029)*smooth(u));
            double y=.033+(1.05+(i%4)*.16)*smooth(u)*Math.min(1.,r/2.);
            int alpha=(int)(life*217*smooth(u/.17)*smooth((1.-u)/.32));
            blockGlint(b,point(o,dir,rr,y),w,w*(1.02+.3*u),i%3==0?GOLD:PALE,alpha);
        }
    }

    /** Fixed budget: local ribs shed up to 24 blocky motes inside the boundary as the top breaks. */
    private static void unravel(BufferBuilder b,Vec3d o,double r,double tall,double left) {
        double phase=26.-left;
        for(int i=0;i<24;i++){
            int spoke=i%SECTORS, tier=i/SECTORS;
            double breakAt=3.+tier*4.9+(spoke%3)*.60;
            double age=phase-breakAt;
            if(age<0. || age>=11.)continue;
            double band=.92-tier*.22;
            double u=age/11.;
            double y=.043+Math.max(0.,height(tall,band)-.028*age*age);
            double rr=Math.min(r*.925,radial(r*.985,band)+r*.071*smooth(u));
            int idx=(spoke*6+(tier==1?1:0))%SIDES;
            double w=Math.min(r*.025,.047+(i%4)*.007);
            int alpha=(int)(198*smooth(age/1.2)*smooth((1.-u)/.55)*smooth(left/3.));
            blockGlint(b,point(o,idx,rr,y),w,w*.86,i%4==0?GOLD:MINT,alpha);
        }
    }

    private static void blockGlint(BufferBuilder b,Vec3d p,double w,double h,int color,int alpha) {
        Vec3d a=p.addVector(-w,0,-w),c=p.addVector(w,0,-w),d=p.addVector(w,0,w),e=p.addVector(-w,0,w);
        Vec3d A=a.addVector(0,h,0),C=c.addVector(0,h,0),D=d.addVector(0,h,0),E=e.addVector(0,h,0);
        quad(b,A,C,D,E,color,alpha);
        quad(b,a,c,C,A,color,(int)(alpha*.79));
        quad(b,c,d,D,C,color,(int)(alpha*.66));
        quad(b,d,e,E,D,color,(int)(alpha*.79));
        quad(b,e,a,A,E,color,(int)(alpha*.66));
    }

    /** Short grounded glints; callers send/render one only for a genuine HP gain. */
    public static void heal(BufferBuilder b,Vec3d origin,double age,int duration) {
        double span=Math.min(12.,duration);
        if (!(age>=0 && age<span))return;
        for(int i=0;i<9;i++){
            double delay=(i%4)*.64, u=(age-delay)/Math.max(1,span-delay);
            if(u<=0 || u>=1)continue;
            int a=(i*19)%SIDES;
            double ring=.18+(i%3)*.098+u*.10;
            double y=.025+(.14+(i%4)*.055)*Math.sin(u*Math.PI*.82);
            double w=.033+(i%2)*.011,h=.075+(i%3)*.019;
            Vec3d center=point(origin,a,ring,y);
            int alpha=(int)(226*smooth(u/.14)*smooth((1-u)/.39));
            blockGlint(b,center,w,h,i%3==0?GOLD:PALE,alpha);
            if(i%3==0 && u<.64) {
                // A compact cross at ankle height, distinct from the rim's rising motes.
                double uW=w*1.5, ya=h*.43, yb=h*.66;
                quad(b,center.addVector(-uW,ya,0),center.addVector(uW,ya,0),
                    center.addVector(uW,yb,0),center.addVector(-uW,yb,0),MINT,alpha);
                quad(b,center.addVector(0,ya,-uW),center.addVector(0,ya,uW),
                    center.addVector(0,yb,uW),center.addVector(0,yb,-uW),MINT,alpha);
            }
        }
    }

    private static double radial(double r,double v) {return Math.max(Math.min(.018,r*.15),r*Math.cos(v*Math.PI/2));}
    private static double height(double h,double v) {return h*Math.sin(v*Math.PI/2);}
    private static double smooth(double x) {x=Math.max(0.,Math.min(1.,x));return x*x*(3.-2.*x);}
    private static Vec3d point(Vec3d v,int i,double r,double y) {return v.addVector(C[i]*r,y,S[i]*r);}
    private static Vec3d meridian(Vec3d v,int i,double r,double y,double w) {
        return v.addVector(C[i]*r-S[i]*w,y,S[i]*r+C[i]*w);
    }
    private static void quad(BufferBuilder b,Vec3d a,Vec3d c,Vec3d d,Vec3d e,int rgb,int alpha) {
        tri(b,a,c,d,rgb,alpha);tri(b,a,d,e,rgb,alpha);
    }
    private static void tri(BufferBuilder b,Vec3d a,Vec3d c,Vec3d d,int rgb,int alpha) {
        if(alpha<=0)return;
        vert(b,a,rgb,alpha);vert(b,c,rgb,alpha);vert(b,d,rgb,alpha);
    }
    private static void vert(BufferBuilder b,Vec3d p,int rgb,int alpha) {
        b.pos(p.x,p.y,p.z).color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).endVertex();
    }
}
