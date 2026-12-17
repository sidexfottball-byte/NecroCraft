package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityFrostElf;
import studio.osx2.necrocraft.NecroCraft;

/** White Trapper: one physical hooked blade, keyed whole-body movement and one harmless ice reflection. */
final class FrostElfRenderer extends RenderLiving<EntityFrostElf> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/white_trapper.png");
    private static final ResourceLocation BODY = new ResourceLocation(NecroCraft.ID, "models/entity/white_trapper.bbmodel");
    private static final String[] ACTIONS = {"idle", "perch", "ward", "counter", "split", "intro", "fall", "stagger"};
    /** Floor-anchored visual proportions; the actual hitbox, reach and movement are unchanged. */
    private static final float VISUAL_HEIGHT=.89F;
    private static BlockbenchModel model;
    private static boolean tried;

    FrostElfRenderer(RenderManager manager) { super(manager, new ElfPose(), .44F); }

    @Override protected ResourceLocation getEntityTexture(EntityFrostElf elf) { return TEXTURE; }
    @Override protected float getDeathMaxRotation(EntityFrostElf elf) { return 0; }

    @Override protected void applyRotations(EntityFrostElf elf, float age, float bodyYaw, float partial) {
        float heading=elf.prevRotationYaw+MathHelper.wrapDegrees(elf.rotationYaw-elf.prevRotationYaw)*partial;
        int pose=elf.pose();
        if (pose==EntityFrostElf.WARD || pose==EntityFrostElf.COUNTER) heading=elf.attackYaw();
        super.applyRotations(elf,age,heading,partial);
    }

    @Override public boolean shouldRender(EntityFrostElf elf, ICamera camera, double x, double y, double z) {
        int p=elf.pose();
        // Keep the peg, fixed landing and one reflection within the player's view even if the actor just left the frustum.
        return ((p==EntityFrostElf.HOOK || p==EntityFrostElf.WARD || p==EntityFrostElf.COUNTER || p==EntityFrostElf.TRANSITION)
                && elf.getDistanceSq(x,y,z)<64*64) || super.shouldRender(elf,camera,x,y,z);
    }

    @Override public void doRender(EntityFrostElf elf,double x,double y,double z,float heading,float partial) {
        super.doRender(elf,x,y,z,heading,partial);
        if (!elf.isInvisible() && elf.deathTime == 0) {
            renderReflection(elf,x,y,z,partial);
            FrostElfEffects.render(elf,x,y,z,partial);
        }
    }

    private void renderReflection(EntityFrostElf elf,double x,double y,double z,float partial) {
        if (elf.pose()!=EntityFrostElf.TRANSITION) return;
        double age=elf.poseAge()+partial;
        Vec3d origin=elf.attackOrigin();
        Vec3d actor=elf.getPositionVector();
        if (age<2 || age>=16 || actor.squareDistanceTo(origin)<.28 || !bindEntityTexture(elf)) return;
        BlockbenchModel rig=data();
        if (rig==null) return;
        double px=elf.lastTickPosX+(elf.posX-elf.lastTickPosX)*partial;
        double py=elf.lastTickPosY+(elf.posY-elf.lastTickPosY)*partial;
        double pz=elf.lastTickPosZ+(elf.posZ-elf.lastTickPosZ)*partial;
        float alpha=(float)(.61*smooth((age-2)/2)*smooth((16-age)/4));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x+origin.x-px,y+origin.y-py,z+origin.z-pz);
        // The entity's normal render cancels RenderLivingBase's negative scale/offset
        // inside ElfPose. This direct Blockbench draw is already in upright world units.
        GlStateManager.rotate(180F-elf.attackYaw(),0,1,0);
        GlStateManager.scale(1F,VISUAL_HEIGHT,1F);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            // Real block depth still hides the reflection. The reflection never covers the real actor with a depth buffer.
            GL11.glDepthMask(false);
            GL11.glColor4f(.66F,.92F,1F,alpha);
            rig.draw(rig.animation("perch"),.39);
        } finally {
            GL11.glPopAttrib();
            GlStateManager.popMatrix();
        }
    }

    private static BlockbenchModel data() {
        if (!tried) { tried=true; model=BlockbenchModel.load(BODY); }
        return model;
    }

    private static double smooth(double t) {
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    private static final class ElfPose extends ModelBase {
        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            BlockbenchModel rig=data();
            if(rig==null) return;
            EntityFrostElf elf=(EntityFrostElf)entity;
            float partial=MathHelper.clamp(age-elf.ticksExisted,0F,1F);
            int pose=elf.pose();
            boolean dying=elf.deathTime>0;
            double ticks=dying ? elf.deathTime+partial : elf.poseAge()+partial;
            BlockbenchModel.Animation idle=rig.animation("idle");
            double idleTime=age/20.0;
            BlockbenchModel.Animation clip, from=null;
            double time, fromTime=0,mix=1;
            if(dying || pose==EntityFrostElf.DEATH) {
                clip=rig.animation("fall");
                time=ticks/20.0;
            } else if(pose>EntityFrostElf.IDLE && pose<ACTIONS.length) {
                clip=rig.animation(ACTIONS[pose]);
                time=ticks/20.0;
                if(ticks<3 && pose!=EntityFrostElf.INTRO) {
                    if(pose==EntityFrostElf.COUNTER || pose==EntityFrostElf.OPEN) {
                        from=rig.animation("ward");
                        fromTime=.36;
                    } else {from=idle;fromTime=idleTime;}
                    mix=smooth(ticks/3);
                } else if(clip!=null && pose!=EntityFrostElf.WARD && clip.length()*20-ticks<4) {
                    from=idle;
                    fromTime=idleTime;
                    mix=smooth((clip.length()*20-ticks)/4);
                }
            } else if(elf.hurtTime>3 && speed<.17F) {
                clip=rig.animation("hurt");
                time=(10-elf.hurtTime+partial)/20;
                from=idle;
                fromTime=idleTime;
                mix=smooth((10-elf.hurtTime+partial)/2)*smooth((elf.hurtTime-3-partial)/2);
            } else if(speed>.04F) {
                double phase=step*.155;
                clip=rig.animation("run");
                time=phase*.82;
                from=rig.animation("walk");
                fromTime=phase*1.12;
                mix=smooth((speed-.17)/.23);
                if(speed<.15F) {
                    clip=from;time=fromTime;
                    from=idle;fromTime=idleTime;
                    mix=smooth((speed-.04)/.11);
                }
            } else {
                // A quiet stand has its own clip; the authored attack/locomotion blend source stays untouched.
                clip=pose==EntityFrostElf.IDLE?rig.animation("idle_upright"):idle;
                if(clip==null) clip=idle;
                time=idleTime;
            }
            GlStateManager.pushMatrix();
            GlStateManager.translate(0,1.501F,0);
            GlStateManager.scale(-1,-1,1);
            GlStateManager.scale(1F,VISUAL_HEIGHT,1F);
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            try {
                GL11.glDisable(GL11.GL_CULL_FACE);
                rig.draw(clip,time,from,fromTime,mix);
            } finally {
                GL11.glPopAttrib();
                GlStateManager.popMatrix();
            }
        }
    }
}
