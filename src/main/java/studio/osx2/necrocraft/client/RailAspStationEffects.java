package studio.osx2.necrocraft.client;

import java.util.WeakHashMap;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityRailAsp;
import studio.osx2.necrocraft.RailAspStation;

/** Authored in-world signs. Shared with the pulse geometry, no particle engine or x-ray light. */
final class RailAspStationEffects {
    private static final int CREAM=0xffe6af, AMBER=0xf6bb51, RUST=0xa96028, SHADE=0x9d5428;
    private static final int TANGERINE=0xff8e43, VIOLET=0xb69ce8, LILAC=0xf2eaff, INDIGO=0x7867b3;
    private static final int GREEN=0x81dca7, ICE=0xc4fbe0;
    private static final double Y=.071;
    private static final int RAYS=96;
    private static final double[] SIN=new double[RAYS+1],COS=new double[RAYS+1];
    static {
        for(int i=0;i<=RAYS;i++) {
            double a=2*Math.PI*i/RAYS;
            SIN[i]=Math.sin(a);COS[i]=Math.cos(a);
        }
    }

    private static final class Trace {
        final double[] radii=new double[RAYS+1];
        long lastAt=Long.MIN_VALUE, phase=Long.MIN_VALUE;
        boolean newTrace(EntityRailAsp e,Vec3d o){
            long now=e.world.getTotalWorldTime(),key=now-e.poseAge();
            if(lastAt!=Long.MIN_VALUE && now<lastAt+5 && phase==key)return false;
            lastAt=now;phase=key;
            for(int i=0;i<=RAYS;i++) {
                double d=RailAspStation.ECHO_RADIUS;
                radii[i]=RailAspStation.echoCut(e.world,o.x,o.z,o.x+SIN[i]*d,o.z+COS[i]*d);
            }
            return true;
        }
    }
    private static final WeakHashMap<EntityRailAsp,Trace> TRACES=new WeakHashMap<>();

    private RailAspStationEffects(){}

    static boolean active(int pose){return pose==EntityRailAsp.LINE || pose==EntityRailAsp.ECHO || pose==EntityRailAsp.OPEN;}

    static void render(EntityRailAsp e,double x,double y,double z,float pt) {
        int phase=e.pose();
        if(!active(phase))return;
        Vec3d o=e.attackOrigin();
        double age=e.poseAge()+pt;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x+o.x-e.lastTickPosX-(e.posX-e.lastTickPosX)*pt,
                              y+o.y-e.lastTickPosY-(e.posY-e.lastTickPosY)*pt,
                              z+o.z-e.lastTickPosZ-(e.posZ-e.lastTickPosZ)*pt);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            Tessellator tess=Tessellator.getInstance();
            BufferBuilder b=tess.getBuffer();
            b.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
            if(phase==EntityRailAsp.LINE)line(b,e,o,age);
            else if(phase==EntityRailAsp.ECHO)echo(b,e,o,age);
            else open(b,e,age);
            tess.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void line(BufferBuilder b,EntityRailAsp e,Vec3d o,double age) {
        double centre=RailAspStation.centre(o.x);
        double lo=RailAspStation.lineMin(centre,e.tailSide())-o.x,hi=RailAspStation.lineMax(centre,e.tailSide())-o.x;
        int direction=e.attackLength()<0?-1:1;
        double reach=Math.abs(e.attackLength());
        double y=RailAspStation.FLOOR-o.y+Y;
        boolean warn=age<RailAspStation.LINE_WARN;
        double lead=RailAspStation.lineFront(age,reach);
        double alpha=warn?clamp(.24+age/8):1-clamp((age-RailAspStation.LINE_WARN-reach/RailAspStation.LINE_SPEED)/6);
        if(alpha<=0)return;
        double left=warn?0:Math.min(reach,lead);
        double pulse=.83+.17*Math.sin(age*.46);
        if(reach>left) {
            lineRect(b,lo,hi,left,reach,direction,y,SHADE,.30*alpha*pulse);
            for(double edge:new double[]{lo,hi-.103})
                lineRect(b,edge,edge+.103,left,reach,direction,y+.011,CREAM,.96*pulse*alpha);
            for(double f=1.1;f<reach-.1;f+=1.24) if(f>left+.08) {
                lineRect(b,lo+.48,hi-.48,f-.052,f+.052,direction,y+.015,AMBER,.61*pulse*alpha);
                double l=e.tailSide()>0?hi-.63:lo+.63;
                lineRect(b,l-.12,l+.12,f-.12,f+.12,direction,y+.022,CREAM,.91*alpha);
            }
        }
        if(warn){
            double f=Math.min(reach,age/RailAspStation.LINE_WARN*reach);
            lineRect(b,lo+.25,hi-.25,Math.max(0,f-.15),Math.min(reach,f+.15),direction,y+.030,AMBER,.68*alpha);
            double c=(lo+hi)*.5;
            for(double k=2.2;k<reach-1;k+=4.2) {
                tri(b,at(c-.34,y+.032,(k-.32)*direction),at(c+.34,y+.032,(k-.32)*direction),
                        at(c,y+.032,(k+.42)*direction),CREAM,.85*alpha);
            }
        } else {
            double back=Math.max(0,lead-.8);
            lineRect(b,lo,hi,back,lead,direction,y+.03,TANGERINE,.78*alpha);
            lineRect(b,lo,hi,Math.max(0,lead-.14),lead,direction,y+.052,CREAM,.98*alpha);
            for(int i=0;i<16;i++) {
                double x=lo+(hi-lo)*(i+.5)/16,z=(lead-.24)*direction;
                double h=(.19+.45*(.5+.5*Math.sin(i*8.456+age*.73)))*alpha;
                tri(b,at(x-.14,y,z),at(x+.12,y,z+.04*direction),
                        at(x+.079,y+h,z-.35*direction),i%3==0?TANGERINE:CREAM,.92*alpha);
            }
        }
    }

    private static void echo(BufferBuilder b,EntityRailAsp e,Vec3d o,double age) {
        Trace trace=TRACES.computeIfAbsent(e,k->new Trace());
        trace.newTrace(e,o);
        boolean warn=age<RailAspStation.ECHO_WARN;
        double reach=RailAspStation.ECHO_RADIUS,lead=RailAspStation.echoFront(age);
        double floor=RailAspStation.FLOOR-o.y;
        double pulse=.78+.22*Math.sin(age*.4);
        double a=warn?clamp(.26+age/9):1-clamp((age-RailAspStation.ECHO_WARN-reach/RailAspStation.ECHO_SPEED)/6);
        if(a<=0)return;
        for(int i=0;i<RAYS;i++) {
            double d0=trace.radii[i],d1=trace.radii[i+1],limit=Math.min(d0,d1);
            // Do not fill the triangular shadow made by a wagon corner.
            if(limit<.13)continue;
            double top0=surface(e,o,i,limit),top1=surface(e,o,i+1,limit);
            if(warn) {
                tri(b,at(0,floor+Y,0),ray(i,limit,top0+Y),ray(i+1,limit,top1+Y),INDIGO,.14*a);
                strip(b,i,Math.max(.05,limit-.10),limit,top0+Y+.01,top1+Y+.01,VIOLET,(i%3==0?.93:.61)*a);
                double live=1.6+(6.4*age/RailAspStation.ECHO_WARN);
                if(live<limit)strip(b,i,live-.10,live,floor+Y+.025,floor+Y+.025,LILAC,.46*a*pulse);
                if(i%8==0 && limit>2) {
                    double step=Math.max(.4,limit-.43);
                    tri(b,ray(i,step,top0+Y+.019),ray(i+1,step,top1+Y+.019),ray(i,limit,top0+Y+.019),LILAC,.92*a);
                }
            } else {
                if(lead-.77>=limit)continue;
                double tip=Math.min(lead,limit);
                double bottom0=surface(e,o,i,tip)+Y,bottom1=surface(e,o,i+1,tip)+Y;
                double base=Math.max(0,tip-.67);
                strip(b,i,base,tip,bottom0,bottom1,VIOLET,.62*a);
                strip(b,i,Math.max(0,tip-.13),tip,bottom0+.025,bottom1+.025,LILAC,.94*a);
                double h=(.33+.24*(.5+.5*Math.sin(i*1.71+age*.52)))*a;
                tri(b,ray(i,tip,bottom0),ray(i+1,tip,bottom1),ray(i,base,bottom0+h),LILAC,.80*a);
                tri(b,ray(i,base,bottom0+h),ray(i+1,tip,bottom1),ray(i+1,base,bottom1+h*.84),VIOLET,.71*a);
            }
        }
    }

    private static double surface(EntityRailAsp e,Vec3d o,int i,double d){
        return RailAspStation.deck(e.world,o.x+SIN[i]*d,o.z+COS[i]*d)-o.y;
    }

    private static void open(BufferBuilder b,EntityRailAsp e,double age) {
        double a=clamp(.30+age/4)*clamp((e.attackLength()-age)/6);
        if(a<=0)return;
        for(int i=0;i<RAYS;i++){
            int side=i%24;
            if(side>=4&&side<=17)continue;
            strip(b,i,2.38,2.49,Y,Y,i%3==0?ICE:GREEN,.76*a);
        }
        // Thin upturned brackets, distinct from the filled danger marks.
        double theta=Math.toRadians(e.attackYaw());
        for(int s=-1;s<=1;s+=2) {
            double x=Math.cos(theta)*s*1.45-Math.sin(theta)*2.34;
            double z=Math.sin(theta)*s*1.45+Math.cos(theta)*2.34;
            double h=.63+.12*Math.sin(age*.22);
            tri(b,at(x-.07,Y,z),at(x+.07,Y,z),at(x,h,z+.095),ICE,.73*a);
        }
    }

    private static void strip(BufferBuilder b,int ray,double inner,double outer,double y1,double y2,int rgb,double a) {
        quad(b,ray(ray,inner,y1),ray(ray,outer,y1),ray(ray+1,outer,y2),ray(ray+1,inner,y2),rgb,a);
    }

    private static void lineRect(BufferBuilder b,double lo,double hi,double a,double d,int sign,double y,int rgb,double opacity){
        if(d<=a)return;
        quad(b,at(lo,y,a*sign),at(hi,y,a*sign),at(hi,y,d*sign),at(lo,y,d*sign),rgb,opacity);
    }
    private static Vec3d at(double x,double y,double z){return new Vec3d(x,y,z);}
    private static Vec3d ray(int i,double radius,double y){return at(SIN[i]*radius,y,COS[i]*radius);}
    private static void quad(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,Vec3d s,int rgb,double a){tri(b,p,q,r,rgb,a);tri(b,p,r,s,rgb,a);}
    private static void tri(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,int rgb,double a){v(b,p,rgb,a);v(b,q,rgb,a);v(b,r,rgb,a);}
    private static void v(BufferBuilder b,Vec3d p,int rgb,double a) {
        b.pos(p.x,p.y,p.z).color((rgb>>>16)&255,(rgb>>>8)&255,rgb&255,(int)(255*clamp(a))).endVertex();
    }
    private static double clamp(double a){return Math.max(0,Math.min(1,a));}
}
