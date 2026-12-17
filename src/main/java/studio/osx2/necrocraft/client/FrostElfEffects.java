package studio.osx2.necrocraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityFrostElf;
import studio.osx2.necrocraft.WhiteTrapperArc;

/** Authored ice highlights. The peg, arc, warning and hit patch share the server's locked points. */
final class FrostElfEffects {
    private static final int IVORY=0xeafcff, ICE=0xa8e9ff, PALE=0x75c9f5, BLUE=0x377cbb, DARK=0x20486d;
    private static final double GROUND=.052;
    private static final Map<EntityFrostElf,Track> TRACKS=new WeakHashMap<>();

    private FrostElfEffects() {}

    private static final class Track {
        final Deque<Print> prints=new ArrayDeque<>();
        Vec3d last;
        int side;
    }

    private static final class Print {
        final Vec3d position;
        final double yaw;
        final int expires;
        Print(Vec3d position,double yaw,int expires){this.position=position;this.yaw=yaw;this.expires=expires;}
    }

    static void render(EntityFrostElf e,double renderX,double renderY,double renderZ,float pt) {
        final int pose=e.pose();
        final double age=e.poseAge()+pt;
        final Vec3d current=e.getPositionVector();
        final Track track=track(e,current);
        if (pose==EntityFrostElf.IDLE && track==null) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(renderX-e.lastTickPosX-(e.posX-e.lastTickPosX)*pt,
                    renderY-e.lastTickPosY-(e.posY-e.lastTickPosY)*pt,
                    renderZ-e.lastTickPosZ-(e.posZ-e.lastTickPosZ)*pt);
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
            if (track!=null) drawPrints(b,track,e.ticksExisted+pt);
            Vec3d origin=e.attackOrigin();
            switch (pose) {
                case EntityFrostElf.HOOK:
                    hook(b,origin,e.pegPosition(),e.landingPosition(),e.attackYaw(),age);
                    break;
                case EntityFrostElf.WARD: ward(b,current,e.attackYaw(),age); break;
                case EntityFrostElf.COUNTER: counter(b,origin,e.attackYaw(),age); break;
                case EntityFrostElf.OPEN:
                    quietIce(b,current,age,EntityFrostElf.OPEN_END,.47,.29);
                    break;
                case EntityFrostElf.TRANSITION:
                    quietIce(b,current,age,EntityFrostElf.TRANSITION_END,.71,.56);
                    break;
                case EntityFrostElf.INTRO:
                    quietIce(b,current,age,EntityFrostElf.INTRO_END,.49,.42);
                    break;
                case EntityFrostElf.DEATH: quietIce(b,current,age,22,.55,.44); break;
                default: break;
            }
            // The identical pinned reflection is drawn by the entity renderer, not here.
            if (e.secondPhase() && (pose==EntityFrostElf.HOOK || pose==EntityFrostElf.COUNTER)
                    && age>=14 && age<20 && origin!=null) {
                for (int i=0;i<5;i++) {
                    double y=17+i*72;
                    Vec3d p=local(origin,y,0,.24+.035*(age-14),.60+.21*(i%3)+.025*(age-14));
                    splinter(b,p,y,.039,.12,.19,.28*(1-(age-14)/6));
                }
            }
            tess.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static Track track(EntityFrostElf e,Vec3d pos) {
        if (!e.secondPhase() || e.pose()==EntityFrostElf.DEATH) return null;
        Track t=TRACKS.computeIfAbsent(e,key->new Track());
        int now=e.ticksExisted;
        while (!t.prints.isEmpty() && t.prints.peekFirst().expires<now) t.prints.removeFirst();
        if (t.last==null || pos.squareDistanceTo(t.last)>16) {
            t.last=pos;
        } else if (e.onGround) {
            double dx=pos.x-t.last.x,dz=pos.z-t.last.z;
            if (dx*dx+dz*dz>=.36*.36) {
                double yaw=Math.toDegrees(Math.atan2(-dx,dz));
                t.side^=1;
                Vec3d location=local(pos,yaw,t.side==0?-.18:.18,-.07,0);
                if (t.prints.size()>=10) t.prints.removeFirst();
                t.prints.addLast(new Print(location,yaw,now+18));
                t.last=pos;
            }
        }
        return t;
    }

    private static void drawPrints(BufferBuilder b,Track track,double now) {
        for (Print print:track.prints) {
            double fade=clamp((print.expires-now)/12);
            Vec3d p=print.position;
            quad(b,local(p,print.yaw,-.08,-.13,GROUND),local(p,print.yaw,.08,-.13,GROUND),
                    local(p,print.yaw,.095,.15,GROUND),local(p,print.yaw,-.095,.15,GROUND),DARK,.62*fade);
            for (int i=0;i<3;i++) {
                double d=.11-i*.09;
                stroke(b,local(p,print.yaw,-.066,d,GROUND+.003),
                        local(p,print.yaw,.061,d+.035,GROUND+.003),.027,IVORY,.83*fade);
            }
        }
    }

    private static void hook(BufferBuilder b,Vec3d origin,Vec3d peg,Vec3d landing,double yaw,double t) {
        if (origin==null || peg==null || landing==null || t<0 || t>=EntityFrostElf.HOOK_END) return;
        double start=EntityFrostElf.HOOK_START, drop=EntityFrostElf.HOOK_DROP, hit=EntityFrostElf.HOOK_HIT;
        double r=EntityFrostElf.HOOK_RADIUS;
        double melt=t<hit?1:1-clamp((t-hit)/(EntityFrostElf.HOOK_END-hit));
        if (t<drop+4) {
            // Physical-looking stationary peg; highlight front and silhouette against the dark arena.
            double opacity=t<=drop?.95:.95*(1-(t-drop)/4);
            Vec3d anchor=peg.addVector(0,.034,0);
            splinter(b,anchor,yaw,.26,.23,1.12,opacity);
            splinter(b,anchor.addVector(.16,-.02,.08),yaw+52,.12,.13,.48,opacity*.82);
            stroke(b,local(anchor,yaw,-.22,0,.026),local(anchor,yaw,.22,0,.026),.068,ICE,opacity);
        }
        if (t>=start && t<=drop+3) {
            double u=clamp((t-start+1)/(hit-start+1));
            for (int i=0;i<7;i++) {
                double v=u-i*.078;
                if (v<=0) break;
                Vec3d p=WhiteTrapperArc.sample(origin,peg,landing,v).addVector(0,.35,0);
                Vec3d q=WhiteTrapperArc.sample(origin,peg,landing,Math.max(0,v-.067)).addVector(0,.35,0);
                double a=(.68-i*.068)*(t<=drop?1:1-(t-drop)/3);
                stroke(b,q,p,.040,IVORY,a);
                if (i%2==0) splinter(b,p,yaw+i*33,.047,.085,.12,a*.86);
            }
        }
        // A fixed, filled landing footprint, with perimeter corners at (not beyond) the server radius.
        // The contour never travels or expands; ice thins where the blade landed.
        double pulse=.82+.17*Math.sin(t*.51);
        for (int i=0;i<20;i++) {
            double a=18*i+yaw,n=a+18;
            Vec3d po=local(landing,a,0,r,GROUND),qo=local(landing,n,0,r,GROUND);
            tri(b,landing.addVector(0,GROUND,0),po,qo,DARK,(t<hit?.43:.26)*melt);
            if (i%5==1 || i%5==2) {
                Vec3d pi=local(landing,a,0,r-.10,GROUND+.006),qi=local(landing,n,0,r-.10,GROUND+.006);
                quad(b,pi,po,qo,qi,i%5==1?IVORY:PALE,.93*pulse*melt);
            }
        }
        for (int i=0;i<4;i++) {
            double a=yaw+45+90*i;
            Vec3d corner=local(landing,a,0,r*.77,GROUND+.012);
            tri(b,local(corner,a,-.17,.08,0),local(corner,a,.17,.08,0),
                    local(corner,a,0,-.27,0),ICE,.94*pulse*melt);
            if (t>=hit) {
                double d=.31+.12*i;
                Vec3d p=local(landing,a,0,d,.060), q=local(landing,a,.17,d+.23,.060);
                stroke(b,landing.addVector(0,.063,0),p,.051,IVORY,.86*melt);
                stroke(b,p,q,.040,PALE,.88*melt);
                stroke(b,q,local(landing,a,-.08,Math.min(r*.86,d+.58),.061),.039,ICE,.77*melt);
                splinter(b,local(landing,a,0,r*.66,.039),a,.11,.14,.28*melt,.84*melt);
            }
        }
    }

    private static void ward(BufferBuilder b,Vec3d p,double yaw,double t) {
        if (t<EntityFrostElf.WARD_START || t>EntityFrostElf.WARD_END) return;
        double a=.76-.18*Math.cos(t*.56);
        // No ground hazard: only a narrow, steel-white edge in front of the chest.
        Vec3d m=local(p,yaw,-.34,.42,1.10), n=local(p,yaw,.28,.46,1.61);
        Vec3d lip=local(p,yaw,.33,.51,1.63), heel=local(p,yaw,-.29,.49,1.10);
        quad(b,m,n,lip,heel,ICE,a);
        tri(b,heel,lip,local(p,yaw,.40,.48,1.71),IVORY,a*.86);
    }

    private static void counter(BufferBuilder b,Vec3d p,double yaw,double t) {
        if (p==null || t>=EntityFrostElf.COUNTER_END) return;
        double hit=EntityFrostElf.COUNTER_HIT, reach=EntityFrostElf.COUNTER_REACH,
                side=EntityFrostElf.COUNTER_HALF_WIDTH;
        double fade=t<=hit?1:1-clamp((t-hit)/8);
        if (fade<=0) return;
        // Front point is light and short; narrow flanks reflect the actual projected width.
        Vec3d start=local(p,yaw,0,.24,.062), end=local(p,yaw,0,reach,.061);
        stroke(b,start,end,.074,ICE,.80*fade);
        double d=reach-.36;
        tri(b,local(p,yaw,-side,d,.064),end,local(p,yaw,side,d,.064),IVORY,.58*fade);
        if (t>=hit) for (int i=0;i<4;i++) {
            double f=reach*(i+.73)/5;
            splinter(b,local(p,yaw,i%2==0?-.34:.34,f,.059),yaw,.10,.10,.18*fade,.80*fade);
        }
    }

    private static void quietIce(BufferBuilder b,Vec3d origin,double t,double end,double span,double opacity) {
        if (t<0 || t>=end) return;
        double a=opacity*Math.sin(Math.PI*clamp(t/end));
        for (int i=0;i<6;i++) {
            double yaw=i*60+17;
            Vec3d p=local(origin,yaw,0,span+(i%2)*.08,.04);
            splinter(b,p,yaw,.062,.092,(.13+(i%3)*.07)*a,a);
        }
    }

    private static void splinter(BufferBuilder b,Vec3d p,double yaw,double w,double length,double height,double a) {
        Vec3d left=local(p,yaw,-w,-length,0), right=local(p,yaw,w,-length,0);
        Vec3d front=local(p,yaw,0,length,.018), tip=local(p,yaw,w*.23,length*.34,height);
        tri(b,left,right,tip,BLUE,a);
        tri(b,right,front,tip,ICE,a);
        tri(b,front,left,tip,IVORY,a*.95);
        tri(b,left,front,right,DARK,a*.80);
    }

    private static Vec3d local(Vec3d p,double yaw,double side,double f,double y) {
        double s=Math.sin(Math.toRadians(yaw)),c=Math.cos(Math.toRadians(yaw));
        return p.addVector(side*c-f*s,y,side*s+f*c);
    }

    private static void stroke(BufferBuilder b,Vec3d p,Vec3d q,double width,int color,double a) {
        Vec3d d=q.subtract(p);
        double n=Math.hypot(d.x,d.z);
        if(n<1E-4)return;
        Vec3d t=new Vec3d(-d.z*width/(2*n),0,d.x*width/(2*n));
        quad(b,p.add(t),q.add(t),q.subtract(t),p.subtract(t),color,a);
    }

    private static void quad(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,Vec3d s,int color,double a) {
        tri(b,p,q,r,color,a); tri(b,p,r,s,color,a);
    }
    private static void tri(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,int color,double a) {
        vertex(b,p,color,a); vertex(b,q,color,a); vertex(b,r,color,a);
    }
    private static void vertex(BufferBuilder b,Vec3d p,int color,double a) {
        b.pos(p.x,p.y,p.z).color((color>>>16)&255,(color>>>8)&255,color&255,(int)(255*clamp(a))).endVertex();
    }
    private static double clamp(double a) { return Math.max(0,Math.min(1,a)); }
}
