package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityStoneWatcher;

/** Arena-local cues rendered from authoritative geometry; does not spawn particles or touch world blocks. */
final class WatcherTrapVisual {
    private static final int LIGHT = 0xffe6a1, AMBER = 0xf6ad53, BRONZE = 0xa5643c,
            DARK = 0x412d25, RED = 0xf76644, SLATE = 0x66544a, GREEN = 0xc3eed8;
    private static final double TAU = Math.PI * 2;

    private WatcherTrapVisual() {}

    static void draw(EntityStoneWatcher boss, double x, double y, double z, float partial) {
        if (!boss.inArenaFight()) return;
        NBTTagCompound trial = boss.trialVisual();
        int mode = trial.getInteger("Mode");
        if (mode != 1 && mode != 2) return;
        int now = (int) boss.world.getTotalWorldTime();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x - interp(boss.lastTickPosX,boss.posX,partial),
                    y - interp(boss.lastTickPosY,boss.posY,partial), z - interp(boss.lastTickPosZ,boss.posZ,partial));
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder b = tess.getBuffer();
            b.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
            if (mode == 1) {
                NBTTagList marks = trial.getTagList("Marks", 10);
                double age = elapsed(now, trial.getInteger("MarkAt"), partial);
                double hit = elapsed(now, trial.getInteger("HitAt"), partial);
                if (age >= 0 && hit < 9) {
                    for (int i = 0; i < Math.min(12, marks.tagCount()); i++) {
                        NBTTagCompound tag = marks.getCompoundTagAt(i);
                        mark(b, point(tag, ""), tag.getFloat("R"), age, hit, trial.getBoolean("MarkHit"));
                    }
                }
                if (trial.getBoolean("Lever") || trial.getBoolean("LeverUsed")) {
                    lever(b, point(trial, "Lever"), elapsed(now,trial.getInteger("LeverAt"),partial),
                            trial.getBoolean("LeverUsed"));
                }
            } else {
                double age = elapsed(now,trial.getInteger("JawAt"),partial);
                if (age >= 0 && age < EntityStoneWatcher.JAWS_TIME) {
                    jaws(b, point(trial,"Jaw"), Math.toRadians(trial.getFloat("JawYaw")), age);
                }
            }
            tess.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void mark(BufferBuilder b, Vec3d p, double r, double age, double hit, boolean struck) {
        if (!(r > .15 && r <= 12)) return;
        double warm = .62 + .22 * Math.sin(age * .45);
        double fade = hit < 0 ? 1 : 1 - clamp(hit/9);
        if (!struck && hit > 2) return;
        for (int i=0; i<24; i++) {
            double a=TAU*i/24, n=TAU*(i+1)/24;
            quad(b, radial(p,r-.066,a,.035), radial(p,r,a,.035),
                    radial(p,r,n,.035), radial(p,r-.066,n,.035), AMBER, warm*fade);
        }
        for (int i=0; i<8; i++) {
            double a = TAU*i/8, s = (i%2 == 0 ? 1 : -1);
            Vec3d edge=radial(p,r-.015,a,.047), joint=radial(p,r*.69,a+s*.13,.047),
                    tip=radial(p,r*.39,a-s*.055,.047);
            stroke(b,edge,joint,.078,BRONZE,.95*fade);
            stroke(b,joint,tip,.06,LIGHT,.79*fade);
            stroke(b,joint,radial(p,r*.78,a+s*.31,.047),.048,AMBER,.77*fade);
            if (struck && hit >= 0) {
                double rise=Math.sin(Math.PI*clamp((hit+1)/10))*(.36 + (i%3)*.10);
                Vec3d low=radial(p,r*.86,a,.04), l=radial(p,r*.88,a-.10,.04),
                        rr=radial(p,r*.96,a+.09,.04), top=radial(p,r*.75,a+s*.045,rise);
                tri(b,low,l,top,BRONZE,.96*fade);
                tri(b,l,rr,top,AMBER,.93*fade);
                tri(b,rr,low,top,LIGHT,.90*fade);
            }
        }
    }

    private static void lever(BufferBuilder b, Vec3d p, double age, boolean used) {
        if (age < 0) return;
        double a=used?.36:.92, sway=.68+.26*Math.sin(age*.31);
        box(b,p.addVector(0,.035,0),0,.28,.22,.11,DARK,BRONZE,a);
        box(b,p.addVector(0,.14,0),0,.18,.13,.09,BRONZE,AMBER,a);
        Vec3d foot=p.addVector(0,.215,0), handle=p.addVector(0,used?.31:.62,used?.22:-.13);
        box(b,handle.addVector(0,-.045,0),0,.12,.064,.11,BRONZE,LIGHT,a);
        double w=.042;
        quad(b,foot.addVector(-w,0,0),foot.addVector(w,0,0),handle.addVector(w,0,0),
                handle.addVector(-w,0,0),AMBER,a);
        quad(b,foot.addVector(0,0,-w),foot.addVector(0,0,w),handle.addVector(0,0,w),
                handle.addVector(0,0,-w),LIGHT,a);
        if (used) return;
        Vec3d d=p.addVector(0,.061,0);
        for (int i=0;i<4;i++) {
            double t = Math.PI*.25 + TAU*i/4;
            stroke(b,radial(d,.42,t,0),radial(d,.42,t+TAU/4,0),.043,LIGHT,sway);
        }
        double height=.76+.052*Math.sin(age*.29);
        tri(b,p.addVector(-.09,height+.11,-.01),p.addVector(.09,height+.11,-.01),
                p.addVector(0,height,-.01),LIGHT,sway);
        tri(b,p.addVector(-.01,height+.11,-.09),p.addVector(-.01,height+.11,.09),
                p.addVector(-.01,height,0),LIGHT,sway);
    }

    private static void jaws(BufferBuilder b, Vec3d p, double yaw, double age) {
        double w=EntityStoneWatcher.JAWS_HALF_WIDTH,l=EntityStoneWatcher.JAWS_HALF_LENGTH;
        double hit=EntityStoneWatcher.JAWS_HIT, jam=EntityStoneWatcher.JAWS_JAM;
        double fade=1-clamp((age-(EntityStoneWatcher.JAWS_TIME-7))/7);
        double pulse=.68+.20*Math.sin(age*.45), warn=age<hit?pulse:.9;
        // Exact hit-box edge remains fixed even as the mesh comes forward from outside the strip.
        for(int s=-1;s<=1;s+=2) {
            stroke(b, local(p,yaw,s*w,-l,.045),local(p,yaw,s*w,l,.045), .082,RED,fade*warn);
            stroke(b, local(p,yaw,s*(w+.18),-l,.055),local(p,yaw,s*(w+.18),l,.055), .053,LIGHT,fade*warn);
            stroke(b, local(p,yaw,-w,s*l,.045),local(p,yaw,w,s*l,.045), .066,RED,fade*warn);
            for (int i=0;i<3;i++) {
                double u=(i-1)*1.58;
                tri(b,local(p,yaw,s*(w+.2),u-.16,.055),local(p,yaw,s*(w+.2),u+.16,.055),
                        local(p,yaw,s*(w+.51),u,.055),GREEN,.82*fade);
            }
            double close = age < hit ? clamp((age-(hit-5))/5) : 1;
            double back = age < jam ? 0 : .67*clamp((age-jam)/5);
            double hinge = w+.10-(w+.025)*close+back;
            double lift = clamp(age/4);
            for (int i=0;i<7;i++) {
                double u=(i-3)*(.26*l);
                Vec3d base=local(p,yaw,s*hinge,u,.035);
                box(b,base,yaw,.12,.32,.19*lift,SLATE,BRONZE,.92*fade);
                Vec3d left=local(p,yaw,s*hinge,u-.20,.15*lift),
                        right=local(p,yaw,s*hinge,u+.20,.15*lift),
                        tip=local(p,yaw,s*(hinge-.26),u,.59*lift),
                        spine=local(p,yaw,s*(hinge+.13),u,.40*lift);
                tri(b,left,right,tip,BRONZE,.93*fade);
                tri(b,right,spine,tip,AMBER,.96*fade);
                tri(b,spine,left,tip,LIGHT,.93*fade);
            }
        }
    }

    private static void box(BufferBuilder b, Vec3d p,double yaw,double width,double length,double h,
                            int side,int top,double a) {
        Vec3d[] c={local(p,yaw,-width,-length,0),local(p,yaw,width,-length,0),
                local(p,yaw,width,length,0),local(p,yaw,-width,length,0)};
        Vec3d[] t={c[0].addVector(0,h,0),c[1].addVector(0,h,0),
                c[2].addVector(0,h,0),c[3].addVector(0,h,0)};
        for(int i=0;i<4;i++) quad(b,c[i],c[(i+1)%4],t[(i+1)%4],t[i],side,a);
        quad(b,t[0],t[1],t[2],t[3],top,a);
    }

    private static Vec3d local(Vec3d p,double yaw,double right,double forward,double height) {
        double c=Math.cos(yaw), s=Math.sin(yaw);
        return p.addVector(right*c-forward*s,height,right*s+forward*c);
    }

    private static Vec3d radial(Vec3d p,double r,double angle,double height) {
        return p.addVector(Math.cos(angle)*r,height,Math.sin(angle)*r);
    }

    private static Vec3d point(NBTTagCompound tag, String prefix) {
        return new Vec3d(tag.getDouble(prefix+"X"),tag.getDouble(prefix+"Y"),tag.getDouble(prefix+"Z"));
    }

    private static void stroke(BufferBuilder b,Vec3d p,Vec3d q,double width,int rgb,double a) {
        Vec3d d=q.subtract(p);
        double n=Math.hypot(d.x,d.z);
        if (n < 1E-4) return;
        Vec3d t=new Vec3d(-d.z*width/(2*n),0,d.x*width/(2*n));
        quad(b,p.add(t),q.add(t),q.subtract(t),p.subtract(t),rgb,a);
    }

    private static void quad(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,Vec3d s,int rgb,double a) {
        tri(b,p,q,r,rgb,a); tri(b,p,r,s,rgb,a);
    }

    private static void tri(BufferBuilder b,Vec3d p,Vec3d q,Vec3d r,int rgb,double a) {
        vertex(b,p,rgb,a); vertex(b,q,rgb,a); vertex(b,r,rgb,a);
    }

    private static void vertex(BufferBuilder b,Vec3d p,int rgb,double a) {
        b.pos(p.x,p.y,p.z).color((rgb>>>16)&255,(rgb>>>8)&255,rgb&255,(int)(255*clamp(a))).endVertex();
    }

    private static double elapsed(int now,int first,float partial) { return (double)(now-first)+partial; }
    private static double interp(double a,double b,float partial) { return a+(b-a)*partial; }
    private static double clamp(double a) { return Math.max(0,Math.min(1,a)); }
}
