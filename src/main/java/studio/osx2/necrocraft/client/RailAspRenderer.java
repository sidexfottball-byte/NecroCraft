package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import java.util.WeakHashMap;
import studio.osx2.necrocraft.EntityRailAsp;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.RailAspStation;
import studio.osx2.necrocraft.RailAspPose;

/** Original armored metro asp, with the shell's heading locked to the server's committed attack. */
final class RailAspRenderer extends RenderLiving<EntityRailAsp> {
    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/rail_asp.png");
    private static final ResourceLocation BODY=new ResourceLocation(NecroCraft.ID,"models/entity/rail_asp.bbmodel");
    private static final ResourceLocation STATION_TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/rail_asp_station.png");
    private static final ResourceLocation STATION_BODY=new ResourceLocation(NecroCraft.ID,"models/entity/rail_asp_station.bbmodel");
    private static BlockbenchModel model, station;
    private static boolean tried, triedStation;

    RailAspRenderer(RenderManager manager) {super(manager,new AspPose(),.62F);}

    @Override protected ResourceLocation getEntityTexture(EntityRailAsp entity) {return entity.giant()?STATION_TEXTURE:entity.role()==1?SCOUT:entity.role()==2?BRUISER:TEXTURE;}
    private static final ResourceLocation SCOUT=new ResourceLocation(NecroCraft.ID,"textures/entity/rail_asp_scout.png");
    private static final ResourceLocation BRUISER=new ResourceLocation(NecroCraft.ID,"textures/entity/rail_asp_bruiser.png");
    @Override protected float getDeathMaxRotation(EntityRailAsp entity) {return 0;}
    @Override protected void preRenderCallback(EntityRailAsp e,float partial) {
        if(e.giant())return;
        float s=e.role()==1?.85F:e.role()==2?1.25F:1F;
        GlStateManager.scale(s,s,s);
    }

    private static float facing(EntityRailAsp e,float partial) {
        float heading=e.prevRotationYaw+MathHelper.wrapDegrees(e.rotationYaw-e.prevRotationYaw)*partial;
        int pose=e.pose();
        if(e.giant() && RailAspPose.actor(pose))return e.renderHeading(partial);
        if (!e.giant() && (pose==EntityRailAsp.CHARGE || pose==EntityRailAsp.SNAP || pose==EntityRailAsp.TAIL))
            heading=e.attackYaw();
        return heading;
    }

    @Override protected void applyRotations(EntityRailAsp e,float age,float bodyYaw,float partial) {
        super.applyRotations(e,age,facing(e,partial),partial);
    }

    @Override public boolean shouldRender(EntityRailAsp e,ICamera view,double x,double y,double z) {
        int p=e.pose();
        return ((RailAspPose.actor(p) || RailAspStationEffects.active(p) || p==EntityRailAsp.CHARGE || p==EntityRailAsp.SNAP || p==EntityRailAsp.TAIL)
                && e.getDistanceSq(x,y,z)<48*48) || super.shouldRender(e,view,x,y,z);
    }

    @Override public void doRender(EntityRailAsp e,double x,double y,double z,float heading,float partial) {
        shadowSize=e.giant()?2.28F:.62F;
        // Lay the warning down first, so that a near-camera fading loop
        // does not prevent the player from reading the floor.
        boolean warn=!e.isInvisible() && e.deathTime==0;
        boolean face=e.pose()==EntityRailAsp.DAZED || e.pose()==EntityRailAsp.EYE_RIDE;
        if(warn && e.giant() && !face) {
            if(RailAspPose.actor(e.pose())) RailAspQteEffects.render(e,x,y,z,partial);
            else RailAspStationEffects.render(e,x,y,z,partial);
        }
        super.doRender(e,x,y,z,heading,partial);
        if(warn && face && e.giant()){
            RailAspQteEffects.render(e,x,y,z,partial);
            if(e.pose()==EntityRailAsp.EYE_RIDE)RailAspQteClient.renderLocalGrip(e,x,y,z,partial);
        }
        if(warn && !e.giant()) RailAspEffects.render(e,x,y,z,partial);
    }

    private static BlockbenchModel data(boolean giant) {
        if(giant) {
            if(!triedStation){triedStation=true;station=BlockbenchModel.load(STATION_BODY);}
            return station;
        }
        if (!tried) {tried=true;model=BlockbenchModel.load(BODY);}
        return model;
    }

    private static double smooth(double t) {
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    private static final class AspPose extends ModelBase {
        private final WeakHashMap<EntityRailAsp,RailAspSpine> spines=new WeakHashMap<>();

        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            EntityRailAsp e=(EntityRailAsp)entity;
            BlockbenchModel rig=data(e.giant());
            if (rig==null) return;
            float pt=MathHelper.clamp(age-e.ticksExisted,0F,1F);
            int pose=e.pose();
            boolean dying=e.deathTime>0 || pose==EntityRailAsp.DEATH;
            double ticks=dying?e.deathTime+pt:e.poseAge()+pt;
            BlockbenchModel.Animation idle=rig.animation("idle");
            BlockbenchModel.Animation clip=idle, from=null;
            double idleTime=age/20.0,time=idleTime,fromTime=idleTime,mix=1;
            if (dying) {
                clip=rig.animation("fall");
                time=ticks/20;
            } else if (pose==EntityRailAsp.INTRO) {
                clip=rig.animation("intro");
                time=ticks/20;
            } else if (e.giant() && RailAspPose.actor(pose)) {
                clip=null;
            } else if (RailAspStationEffects.active(pose)) {
                if(pose==EntityRailAsp.OPEN) {
                    clip=rig.animation("station_open");
                    if(clip!=null)time=clip.length()*MathHelper.clamp(ticks/Math.max(1,e.attackLength()),0,1);
                } else {
                    int warn=pose==EntityRailAsp.LINE?RailAspStation.LINE_WARN:RailAspStation.ECHO_WARN;
                    double rate=pose==EntityRailAsp.LINE?RailAspStation.LINE_SPEED:RailAspStation.ECHO_SPEED;
                    double total=warn+Math.ceil(Math.abs(e.attackLength())/rate)+RailAspStation.SETTLE;
                    int facingSide=Math.cos(Math.toRadians(facing(e,pt)))>=0?e.tailSide():-e.tailSide();
                    clip=rig.animation(pose==EntityRailAsp.ECHO?"station_echo":
                            facingSide>0?"station_line_right":"station_line_left");
                    if(clip!=null)time=ticks<=warn?ticks/20:warn/20.0+
                            (clip.length()-warn/20.0)*MathHelper.clamp((ticks-warn)/(total-warn),0,1);
                }
                if(clip!=null && ticks<4){from=idle;mix=smooth(ticks/4);}
            } else if (pose==EntityRailAsp.CHARGE || pose==EntityRailAsp.SNAP || pose==EntityRailAsp.TAIL) {
                clip=rig.animation(pose==EntityRailAsp.CHARGE?"charge":pose==EntityRailAsp.SNAP?"snap":
                        e.tailSide()>0?"tail_right":"tail_left");
                time=ticks/20;
                if (clip!=null) {
                    double left=clip.length()*20-ticks;
                    if (ticks<3) {from=idle;mix=smooth(ticks/3);}
                    else if (left<3) {from=idle;mix=smooth(left/3);}
                }
            } else if (e.hurtTime>3 && speed<.16F) {
                clip=rig.animation("hurt");
                time=(10-e.hurtTime+pt)/20;
                from=idle;
                mix=smooth((10-e.hurtTime+pt)/2)*smooth((e.hurtTime-3-pt)/2);
            } else if (speed>.035F) {
                clip=rig.animation("slither");
                time=step*.117;
                from=idle;
                mix=smooth((speed-.035)/.15);
            }
            if (clip==null && !(e.giant() && RailAspPose.actor(pose))) {clip=idle;from=null;time=idleTime;mix=1;}
            GlStateManager.pushMatrix();
            GlStateManager.translate(0,1.501F,0);
            GlStateManager.scale(-1,-1,1);
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            try {
                GL11.glDisable(GL11.GL_CULL_FACE);
                if(!e.giant()) rig.draw(clip,time,from,fromTime,mix);
                else {
                    Entity view=Minecraft.getMinecraft().getRenderViewEntity();
                    Vec3d eye=view==null?null:ActiveRenderInfo.projectViewFromEntity(view,pt);
                    float face=facing(e,pt);
                    Vec3d joint=rig.socket("neck",new Vec3d(0,7.1,16),clip,time,from,fromTime,mix);
                    boolean choreographed=RailAspPose.actor(pose);
                    RailAspPose shape=RailAspPose.renderFrame(e,pt).shape;
                    Vec3d neck=choreographed&&joint!=null ? shape.part(new Vec3d(joint.x*RailAspPose.SCALE_X,
                            joint.y*RailAspPose.SCALE_YZ,RailAspPose.HEAD_Z+joint.z*RailAspPose.SCALE_YZ)) : null;
                    spines.computeIfAbsent(e,k->new RailAspSpine()).draw(rig,e,face,pt,eye,joint,neck,shape);
                    if(choreographed){
                        Vec3d p=RailAspPose.PIVOT;
                        GlStateManager.translate(shape.x,shape.y,shape.z);
                        GlStateManager.translate(p.x,p.y,p.z);
                        GlStateManager.scale(1,shape.height,1);
                        GlStateManager.rotate((float)shape.yaw,0,1,0);
                        GlStateManager.rotate((float)shape.roll,0,0,1);
                        GlStateManager.rotate((float)shape.pitch,1,0,0);
                        GlStateManager.translate(-p.x,-p.y,-p.z);
                    }
                    GlStateManager.translate(0,0,RailAspSpine.HEAD_OFFSET);
                    GlStateManager.scale(4F,RailAspSpine.SCALE,RailAspSpine.SCALE);
                    double ox=e.lastTickPosX+(e.posX-e.lastTickPosX)*pt;
                    double oz=e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*pt;
                    double a=Math.toRadians(face), back=RailAspSpine.HEAD_OFFSET-.25;
                    boolean fade=RailAspSpine.fadeClose(eye,ox+Math.sin(a)*back,e.posY,
                            oz-Math.cos(a)*back,4.14,8.35);
                    try {rig.drawBranch("neck",true,clip,time,from,fromTime,mix);}
                    finally {if(fade)GL11.glPopAttrib();}
                }
            } finally {
                GL11.glPopAttrib();
                GlStateManager.popMatrix();
            }
        }
    }
}
