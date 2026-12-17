package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityRailAsp;
import studio.osx2.necrocraft.RailAspPose;

/** Authored path, coil, and eye marks without vanilla particles. */
final class RailAspQteEffects {
    private static final int CREAM=0xffe6bc, AMBER=0xe6a249, RUST=0xa35033, TEAL=0x9fe0c8;
    private RailAspQteEffects(){}

    static void render(EntityRailAsp e,double x,double y,double z,float pt){
        if(!RailAspPose.actor(e.pose()))return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT|GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            double px=e.lastTickPosX+(e.posX-e.lastTickPosX)*pt,py=e.lastTickPosY+(e.posY-e.lastTickPosY)*pt,
                    pz=e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*pt;
            GL11.glTranslated(x-px,y-py,z-pz);
            GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            double age=e.poseAge()+pt;
            Tessellator t=Tessellator.getInstance();BufferBuilder b=t.getBuffer();
            b.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
            if(e.pose()==EntityRailAsp.LUNGE)path(b,e,age);
            else if(e.pose()==EntityRailAsp.COIL_WIND || e.pose()==EntityRailAsp.COIL_HOLD)coil(b,e,age);
            else if(e.pose()==EntityRailAsp.TAIL_SLAM)slam(b,e,age);
            else if(e.pose()==EntityRailAsp.DAZED && age>=6 || e.pose()==EntityRailAsp.EYE_RIDE){
                eyes(b,e,pt,age);
                if(e.eyeRunning() && e.eyeTurn()!=0)turn(b,e);
            }
            t.draw();
        }finally{GL11.glPopMatrix();GL11.glPopAttrib();}
    }

    private static void path(BufferBuilder b,EntityRailAsp e,double t){
        double a=Math.toRadians(e.attackYaw()),len=e.attackLength()+1.77;
        Vec3d d=new Vec3d(-Math.sin(a),0,Math.cos(a)), r=new Vec3d(Math.cos(a),0,Math.sin(a));
        Vec3d at=e.attackOrigin().addVector(0,.071,0);
        double opacity=t<RailAspPose.RUN_AT?.61+.27*Math.sin(t*.25):.54*(1-RailAspPose.smooth((t-RailAspPose.RUN_AT)/10));
        if(opacity<.03)return;
        for(double s:new double[]{-1.22,1.22})
            quad(b,at.add(r.scale(s-.057)),at.add(r.scale(s+.057)),at.add(r.scale(s+.057)).add(d.scale(len)),
                    at.add(r.scale(s-.057)).add(d.scale(len)),AMBER,opacity);
        for(double f=1.0;f<len-.3;f+=1.55) {
            double fade=.6+.34*Math.sin(f*.55-t*.47);
            Vec3d p=at.add(d.scale(f));
            tri(b,p.add(r.scale(-.43)),p.add(r.scale(.43)),p.add(d.scale(.4)),CREAM,opacity*fade);
        }
        if(e.tailSide()>0){
            Vec3d p=at.add(d.scale(len-.62));
            quad(b,p.add(r.scale(-1.22)),p.add(r.scale(1.22)),p.add(r.scale(1.22)).add(d.scale(.14)),
                    p.add(r.scale(-1.22)).add(d.scale(.14)),RUST,opacity);
        }
    }

    private static void coil(BufferBuilder b,EntityRailAsp e,double age){
        if(e.pose()==EntityRailAsp.COIL_WIND) {
            double t=RailAspPose.smooth(age/RailAspPose.TAIL_AT);
            Vec3d at=e.gripMark().addVector(0,.075,0);
            circle(b,at,1.32,1.36,AMBER,.45+.37*t);
            circle(b,at,.3+.8*(1-t),.35+.8*(1-t),RUST,.35+.42*t);
        } else {
            // Small brackets near the tail give a teammate a readable rescue point.
            Vec3d at=e.gripMark().addVector(0,.68,0);
            double pulse=.59+.18*Math.sin(age*.42);
            for(double s:new double[]{-1,1})for(boolean cross:new boolean[]{false,true}){
                Vec3d k=at.addVector(cross?0:s*1.14,0,cross?s*1.14:0);
                Vec3d d=new Vec3d(cross?.19:0,0,cross?0:.19);
                tri(b,k.subtract(d).addVector(0,.14,0),k.add(d).addVector(0,.14,0),k.addVector(0,-.04,0),CREAM,pulse);
            }
        }
    }

    private static void slam(BufferBuilder b,EntityRailAsp e,double age){
        Vec3d mark=e.gripMark().addVector(0,.084,0);
        double time=RailAspPose.SLAM_HIT, warning=RailAspPose.smooth(age/time);
        double fade=age<time?.58+.30*warning:.9*(1-RailAspPose.smooth((age-time)/9));
        if(fade<.035)return;
        circle(b,mark,1.58,1.75,age<time?AMBER:CREAM,fade);
        circle(b,mark,.50+1.05*(1-warning),.56+1.05*(1-warning),RUST,fade*.9);
        double a=Math.toRadians(e.attackYaw());
        Vec3d course=new Vec3d(-Math.sin(a),0,Math.cos(a));
        Vec3d right=new Vec3d(-course.z,0,course.x);
        for(int i=-2;i<=2;i++){
            Vec3d k=mark.add(course.scale(i*.47)),w=right.scale(.62-Math.abs(i)*.08);
            quad(b,k.subtract(w).add(course.scale(-.035)),k.add(w).add(course.scale(-.035)),
                    k.add(w).add(course.scale(.035)),k.subtract(w).add(course.scale(.035)),CREAM,fade*.47);
        }
    }

    private static void turn(BufferBuilder b,EntityRailAsp e){
        Vec3d from=e.getPositionVector().addVector(0,.07,0);
        Vec3d to=e.gripMark().addVector(0,.07,0);
        Vec3d delta=to.subtract(from);
        double len=delta.lengthVector();if(len<1.6 || len>12.5)return;
        Vec3d dir=delta.normalize(),right=new Vec3d(-dir.z,0,dir.x);
        for(int i=1;i<=3;i++){
            Vec3d at=from.add(delta.scale(.29+i*.16));
            tri(b,at.subtract(dir.scale(.23)).add(right.scale(.36)),
                    at.subtract(dir.scale(.23)).subtract(right.scale(.36)),
                    at.add(dir.scale(.50)),AMBER,.64);
        }
    }

    private static void eyes(BufferBuilder b,EntityRailAsp e,float pt,double age){
        RailAspPose.Frame frame=RailAspPose.renderFrame(e,pt);
        for(int s:new int[]{-1,1}){
            Vec3d eye=frame.eye(s);
            if(e.carrier(s)>=0) {
                sword(b,eye,frame.hands(s),e.bladeTint(s));
                continue;
            }
            if((e.eyeScars()&(s<0?1:2))!=0)continue;
            Vec3d handle=frame.hands(s);
            Vec3d f=handle.subtract(eye).normalize(), u=new Vec3d(0,1,0);
            Vec3d r=u.crossProduct(f).normalize();
            Vec3d p=eye.add(f.scale(.105));
            double a=.64+.26*Math.sin(age*.27);
            for(int j=0;j<20;j++){
                if(j%5==1||j%5==2)continue;
                double t0=j*Math.PI/10,t1=t0+Math.PI/10;
                Vec3d v=r.scale(Math.sin(t0)).add(u.scale(Math.cos(t0)));
                Vec3d w=r.scale(Math.sin(t1)).add(u.scale(Math.cos(t1)));
                quad(b,p.add(v.scale(.49)),p.add(v.scale(.56)),p.add(w.scale(.56)),p.add(w.scale(.49)),TEAL,a);
            }
        }
    }

    private static void sword(BufferBuilder b,Vec3d eye,Vec3d handle,int material){
        Vec3d d=eye.subtract(handle).normalize(), r=d.crossProduct(new Vec3d(0,1,0)).normalize(),
                u=r.crossProduct(d).normalize();
        Vec3d guard=handle.add(d.scale(.20)), steel=guard.add(d.scale(.11));
        box(b,handle.subtract(d.scale(.107)),guard,d,r,u,.073,.064,0x775544,.97);
        box(b,handle.subtract(d.scale(.12)),handle.subtract(d.scale(.061)),d,r,u,.10,.08,0xa48460,1);
        box(b,guard.subtract(d.scale(.033)),guard.add(d.scale(.081)),d,r,u,.239,.083,0xc98e49,1);
        box(b,steel,eye.add(d.scale(.22)),d,r,u,.119,.039,material==0?0xe2e6ee:material,1);
        // Long polished bevel facing upward makes the blade readable in the underground light.
        box(b,steel.add(u.scale(.04)).subtract(r.scale(.089)),eye.add(d.scale(.11)).add(u.scale(.04)).subtract(r.scale(.089)),
                d,r,u,.012,.008,0xfff1cc,.93);
    }
    private static void box(BufferBuilder b,Vec3d a,Vec3d z,Vec3d d,Vec3d r,Vec3d u,double hw,double ht,int rgb,double op){
        Vec3d l=r.scale(hw),h=u.scale(ht), p=a.subtract(l).subtract(h),q=a.add(l).subtract(h),
                c=a.add(l).add(h),s=a.subtract(l).add(h),zp=z.subtract(l).subtract(h),zq=z.add(l).subtract(h),
                zc=z.add(l).add(h),zs=z.subtract(l).add(h);
        quad(b,p,q,zq,zp,rgb,op*.78);quad(b,s,c,zc,zs,rgb,op);
        quad(b,p,s,zs,zp,rgb,op*.87);quad(b,q,c,zc,zq,rgb,op*.93);
        quad(b,p,q,c,s,rgb,op*.92);quad(b,zp,zq,zc,zs,rgb,op);
    }
    private static void circle(BufferBuilder b,Vec3d p,double inner,double outer,int color,double alpha){
        for(int i=0;i<48;i++){
            double a=i*Math.PI/24,c=a+Math.PI/24;
            Vec3d d=new Vec3d(Math.sin(a),0,Math.cos(a)),f=new Vec3d(Math.sin(c),0,Math.cos(c));
            quad(b,p.add(d.scale(inner)),p.add(d.scale(outer)),p.add(f.scale(outer)),p.add(f.scale(inner)),color,alpha);
        }
    }
    private static void quad(BufferBuilder b,Vec3d a,Vec3d c,Vec3d d,Vec3d e,int rgb,double alpha){
        tri(b,a,c,d,rgb,alpha);tri(b,a,d,e,rgb,alpha);
    }
    private static void tri(BufferBuilder b,Vec3d a,Vec3d c,Vec3d d,int rgb,double alpha){
        for(Vec3d v:new Vec3d[]{a,c,d})b.pos(v.x,v.y,v.z).color((rgb>>16)&255,(rgb>>8)&255,rgb&255,(int)(255*alpha)).endVertex();
    }
}
