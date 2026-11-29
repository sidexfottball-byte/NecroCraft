package studio.osx2.necrocraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PersonalSkill;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class RitualRunes {
    private static final Deque<Seal> SEALS = new ArrayDeque<>();
    private static World world;
    private RitualRunes() {}

    public static void receive(INetHandler connection, int dimension, PersonalSkill skill, Vec3d point,
                               int anchor, int duration, float radius, float height) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if (mc.getConnection()!=connection || mc.world==null || mc.world.provider.getDimension()!=dimension) return;
            if (world!=mc.world) { SEALS.clear(); world=mc.world; }
            if (SEALS.size()>=48) SEALS.removeFirst();
            SEALS.addLast(new Seal(skill,point,anchor,duration,radius,height,world.getTotalWorldTime()));
        });
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload e) {
        if (world!=null && e.getWorld()==world) { SEALS.clear(); world=null; }
    }

    @SubscribeEvent public static void render(RenderWorldLastEvent e) {
        Minecraft mc=Minecraft.getMinecraft();
        if (world==null || mc.world!=world || SEALS.isEmpty()) return;
        Entity camera=mc.getRenderViewEntity();
        if (camera==null) return;
        float partial=e.getPartialTicks();
        long tick=world.getTotalWorldTime();
        SEALS.removeIf(s -> tick-s.start>=s.duration || s.lostAt!=Long.MAX_VALUE && tick-s.lostAt>=7);
        if (SEALS.isEmpty()) return;
        Vec3d view=position(camera,partial);
        Vec3d forward=camera.getLook(partial);
        double yaw=Math.toRadians(camera.prevRotationYaw+net.minecraft.util.math.MathHelper.wrapDegrees(camera.rotationYaw-camera.prevRotationYaw)*partial);
        Vec3d right=new Vec3d(Math.cos(yaw),0,Math.sin(yaw));
        Vec3d up=forward.crossProduct(right).normalize();
        if (up.lengthSquared()<.01) up=new Vec3d(0,1,0);
        final Vec3d vertical=up;
        Tessellator tess=Tessellator.getInstance();
        BufferBuilder buffer=tess.getBuffer();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            buffer.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            for (Seal s : SEALS) {
                Entity target=s.anchor<0 ? null : world.getEntityByID(s.anchor);
                if (s.skill==PersonalSkill.VOID_SENSE && (!(target instanceof studio.osx2.necrocraft.EntitySpiderQueen)
                        || !target.isEntityAlive() || !((studio.osx2.necrocraft.EntitySpiderQueen)target).ambushHidden())) {
                    // Never draw the trace at an unverified fallback position.
                    if (tick-s.start>4) s.lostAt=tick-7;
                    continue;
                }
                if (s.lostAt==Long.MAX_VALUE && s.anchor>=0) {
                    if (target!=null && target.isEntityAlive()) s.lastPoint=position(target,partial).addVector(0,s.height,0);
                    else if (tick-s.start>4) s.lostAt=tick;
                }
                Vec3d origin=s.lastPoint.subtract(view);
                if (origin.lengthSquared()>72*72) continue;
                double age=tick-s.start+partial;
                float vanish=s.lostAt==Long.MAX_VALUE ? 1 : (float)RuneGeometry.smooth(1-(tick-s.lostAt+partial)/7);
                double tilt=s.skill==PersonalSkill.SLASH ? .33 : 0;
                RuneGeometry.draw(s.skill,age,s.duration,(x,z,u,v,rgb,alpha,width) -> {
                    alpha*=vanish;
                    quad(buffer,origin,s.radius,tilt,x,z,u,v,width*3.2,rgb,alpha*.15F);
                    quad(buffer,origin,s.radius,tilt,x,z,u,v,width*1.7,rgb,alpha*.33F);
                    quad(buffer,origin,s.radius,tilt,x,z,u,v,width,rgb,alpha*.88F);
                });
                RuneMotes.draw(s.skill,age,s.duration,(x,y,z,size,rgb,alpha) -> {
                    Vec3d point=origin.addVector(x*s.radius,y*Math.min(2,s.radius)+z*s.radius*tilt,z*s.radius);
                    double r=size*Math.min(2.5,s.radius);
                    diamond(buffer,point,right,vertical,r*2,rgb,alpha*.19F*vanish);
                    diamond(buffer,point,right,vertical,r,rgb,alpha*vanish);
                });
            }
            tess.draw();
        } finally { GL11.glPopAttrib(); }
    }

    private static void diamond(BufferBuilder b,Vec3d p,Vec3d right,Vec3d up,double r,int rgb,float alpha) {
        if (alpha<=0) return;
        moteVertex(b,p,up,r*1.15,rgb,alpha); moteVertex(b,p,right,r*.72,rgb,alpha);
        moteVertex(b,p,up,-r*1.15,rgb,alpha); moteVertex(b,p,right,-r*.72,rgb,alpha);
    }

    private static void moteVertex(BufferBuilder b,Vec3d p,Vec3d axis,double r,int rgb,float alpha) {
        b.pos(p.x+axis.x*r,p.y+axis.y*r,p.z+axis.z*r).color(rgb>>16&255,rgb>>8&255,rgb&255,(int)(255*alpha)).endVertex();
    }
    private static Vec3d position(Entity e,float partial) {
        return new Vec3d(e.lastTickPosX+(e.posX-e.lastTickPosX)*partial,e.lastTickPosY+(e.posY-e.lastTickPosY)*partial,
                e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*partial);
    }
    private static void quad(BufferBuilder b,Vec3d o,double r,double tilt,double x,double z,double u,double v,double w,int rgb,float alpha) {
        double len=Math.hypot(u-x,v-z);
        if (len<1e-6) return;
        double a=-(v-z)/len*w*.5, c=(u-x)/len*w*.5;
        vertex(b,o,r,tilt,x+a,z+c,rgb,alpha); vertex(b,o,r,tilt,x-a,z-c,rgb,alpha);
        vertex(b,o,r,tilt,u-a,v-c,rgb,alpha); vertex(b,o,r,tilt,u+a,v+c,rgb,alpha);
    }
    private static void vertex(BufferBuilder b,Vec3d o,double r,double tilt,double x,double z,int rgb,float a) {
        b.pos(o.x+x*r,o.y+z*r*tilt,o.z+z*r).color(rgb>>16&255,rgb>>8&255,rgb&255,(int)(255*a)).endVertex();
    }
    private static final class Seal {
        final PersonalSkill skill;
        Vec3d lastPoint;
        final int anchor,duration;
        final float radius,height;
        final long start;
        long lostAt=Long.MAX_VALUE;
        Seal(PersonalSkill skill,Vec3d point,int anchor,int duration,float radius,float height,long start) {
            this.skill=skill; this.lastPoint=point; this.anchor=anchor; this.duration=duration;
            this.radius=radius; this.height=height; this.start=start;
        }
    }
}
