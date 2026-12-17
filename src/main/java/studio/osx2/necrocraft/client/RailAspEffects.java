package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityRailAsp;

/** Low, texture-free combat signposts. Only the asp's locked attack geometry is rendered. */
final class RailAspEffects {
    private static final int IVORY=0xffefb5,GOLD=0xedb460,COPPER=0xb8784a,DARK=0x5e4433,
            GREEN=0x8cdf9d,MINT=0xc6f4cf,PINK=0xf49b8e,RED=0xca6e66;
    private static final double Y=.052;

    private RailAspEffects() {}

    static void render(EntityRailAsp e,double x,double y,double z,float pt) {
        int phase=e.pose();
        if (phase!=EntityRailAsp.CHARGE && phase!=EntityRailAsp.SNAP && phase!=EntityRailAsp.TAIL) return;
        Vec3d origin=e.attackOrigin();
        if (origin==null) return;
        double age=e.poseAge()+pt;
        double yaw=Math.toRadians(e.attackYaw()), c=Math.cos(yaw), s=Math.sin(yaw);
        double moved=(e.posZ-origin.z)*c-(e.posX-origin.x)*s;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x+origin.x-e.lastTickPosX-(e.posX-e.lastTickPosX)*pt,
                    y+origin.y-e.lastTickPosY-(e.posY-e.lastTickPosY)*pt,
                    z+origin.z-e.lastTickPosZ-(e.posZ-e.lastTickPosZ)*pt);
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
            switch (phase) {
                case EntityRailAsp.CHARGE: rails(b,yaw,e.attackLength()+e.snout(),moved+e.snout(),age,e.chargeHalfWidth()); break;
                case EntityRailAsp.SNAP: jaws(b,yaw,age,e.biteRadius()); break;
                case EntityRailAsp.TAIL: scrape(b,yaw,e,age); break;
                default: break;
            }
            tess.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void rails(BufferBuilder b,double yaw,double length,double moved,double age,double w) {
        double hit=EntityRailAsp.CHARGE_START,last=EntityRailAsp.CHARGE_LAST;
        if (!(length>.04) || age<0 || age>=EntityRailAsp.CHARGE_END) return;
        boolean warn=age<hit;
        double end=warn?length:Math.max(0,Math.min(length,moved));
        if (end<=.02) return;
        double fade=warn?1:1-clamp((age-last)/9);
        if (fade<=0) return;
        double pulse=.82+.17*Math.sin(age*.64);
        rect(b,yaw,-w,w,0,end,Y,DARK,(warn?.30:.23)*fade);
        double lip=.055;
        rect(b,yaw,-w,-w+lip,0,end,Y+.009,warn?IVORY:COPPER,.94*pulse*fade);
        rect(b,yaw,w-lip,w,0,end,Y+.009,warn?IVORY:COPPER,.94*pulse*fade);
        int ties=Math.min(12,Math.max(1,(int)(end/.40)));
        for(int i=1;i<=ties;i++) {
            double q=end*i/(ties+1);
            double f=Math.min(.042,Math.min(q,end-q));
            double width=w*(i==ties?.84:.68);
            rect(b,yaw,-width,width,q-f,q+f,Y+.014,i%3==0?IVORY:GOLD,(warn?.72:.39)*pulse*fade);
        }
        if (warn) rect(b,yaw,-w,w,Math.max(0,end-.048),end,Y+.013,IVORY,.95*pulse);
        else if (age<last+4) {
            for(int i=0;i<5;i++) {
                double d=end*(i+.58)/5;
                sliver(b,yaw,(i%2==0?-.63:.63),d,
                        .06,Math.min(.11,Math.min(d,end-d)),.10+(.04*(i%3)),GOLD,.74*fade);
            }
        }
    }

    private static void jaws(BufferBuilder b,double yaw,double age,double r) {
        double half=Math.toRadians(EntityRailAsp.SNAP_HALF_ANGLE);
        double hit=EntityRailAsp.SNAP_HIT;
        if (age<0 || age>=Math.min(EntityRailAsp.SNAP_END,hit+8)) return;
        double fade=1-clamp((age-hit)/8);
        double warm=.76+.24*clamp(age/hit);
        sector(b,yaw,half,0,r,Y,GREEN,.19*warm*fade);
        sector(b,yaw,half,r-.072,r,Y+.007,MINT,.93*warm*fade);
        for(int s=-1;s<=1;s+=2) {
            double a=yaw+s*(half-.025);
            rect(b,a,-.016,.016,.06,r-.025,Y+.006,MINT,.77*warm*fade);
            // Each fang is a chevron inside the announced sector.
            double scale=r/EntityRailAsp.SNAP_RADIUS;
            tri(b,at(yaw,s*.89*scale,1.58*scale,Y+.011),at(yaw,s*.57*scale,1.77*scale,Y+.011),
                    at(yaw,s*.43*scale,2.24*scale,Y+.011),IVORY,.93*warm*fade);
            if(age>=hit) sliver(b,yaw+s*.24,0,2.27,.085,.20,.27*fade,MINT,.92*fade);
        }
    }

    private static void scrape(BufferBuilder b,double yaw,EntityRailAsp e,double age) {
        double hit=EntityRailAsp.TAIL_HIT;
        if (age<0 || age>=Math.min(hit+8,EntityRailAsp.TAIL_END)) return;
        double anchor=EntityRailAsp.TAIL_SIDE_MIN, edge=e.sweepOuter();
        double back=e.sweepBack(),fore=e.sweepFront();
        int sign=e.tailSide()<0?-1:1;
        double lo=sign>0?anchor:-edge, hi=sign>0?edge:-anchor;
        double fade=1-clamp((age-hit)/8), pulse=.8+.17*Math.sin(age*.66), lip=.055;
        rect(b,yaw,lo,hi,back,fore,Y,RED,.17*pulse*fade);
        rect(b,yaw,lo,lo+lip,back,fore,Y+.006,PINK,.80*fade);
        rect(b,yaw,hi-lip,hi,back,fore,Y+.006,PINK,.80*fade);
        rect(b,yaw,lo,hi,back,back+lip,Y+.006,PINK,.80*pulse*fade);
        rect(b,yaw,lo,hi,fore-lip,fore,Y+.006,PINK,.80*pulse*fade);
        for(int i=0;i<6;i++) {
            double x=sign*(anchor+(edge-anchor)*(i+.55)/6);
            double q=back+(fore-back)*(.27+.06*(i%5));
            tri(b,at(yaw,x-sign*.09,q-.35,Y+.014),at(yaw,x+sign*.16,q-.08,Y+.014),
                    at(yaw,x-sign*.10,q+.48,Y+.014),i%2==0?IVORY:PINK,.88*fade);
            if(age>=hit) sliver(b,yaw,x,q,.075,.17,(.13+.045*(i%3))*fade,PINK,.80*fade);
        }
    }

    private static void sliver(BufferBuilder b,double yaw,double x,double z,double w,double d,double h,int color,double a) {
        Vec3d p=at(yaw,x-w,z-d,Y+.018),q=at(yaw,x+w,z-d,Y+.018),r=at(yaw,x+w*.30,z+d,Y+.021);
        Vec3d tip=at(yaw,x+w*.10,z+d*.33,Y+h);
        tri(b,p,q,tip,COPPER,a);tri(b,q,r,tip,color,a);tri(b,r,p,tip,IVORY,a*.86);
    }

    private static void sector(BufferBuilder b,double yaw,double half,double in,double out,double y,int color,double a) {
        final int parts=20;
        for(int i=0;i<parts;i++) {
            double start=yaw-half+(2*half*i)/parts,end=yaw-half+(2*half*(i+1))/parts;
            quad(b,at(start,0,in,y),at(start,0,out,y),at(end,0,out,y),at(end,0,in,y),color,a);
        }
    }

    private static void rect(BufferBuilder b,double yaw,double lo,double hi,double back,double fore,double y,int color,double a) {
        quad(b,at(yaw,lo,back,y),at(yaw,hi,back,y),at(yaw,hi,fore,y),at(yaw,lo,fore,y),color,a);
    }
    private static Vec3d at(double yaw,double side,double f,double y) {
        double s=Math.sin(yaw),c=Math.cos(yaw);
        return new Vec3d(side*c-f*s,y,side*s+f*c);
    }
    private static void quad(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,Vec3d s,int color,double a) {
        tri(b,p,q,r,color,a);tri(b,p,r,s,color,a);
    }
    private static void tri(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,int color,double a) {
        vertex(b,p,color,a);vertex(b,q,color,a);vertex(b,r,color,a);
    }
    private static void vertex(BufferBuilder b,Vec3d v,int color,double a) {
        b.pos(v.x,v.y,v.z).color((color>>>16)&255,(color>>>8)&255,color&255,(int)(255*clamp(a))).endVertex();
    }
    private static double clamp(double a) {return Math.max(0,Math.min(1,a));}
}
