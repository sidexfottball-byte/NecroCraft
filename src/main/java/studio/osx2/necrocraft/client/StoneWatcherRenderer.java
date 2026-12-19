package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityStoneWatcher;
import studio.osx2.necrocraft.NecroCraft;

/** The Watcher is an original, textured stone rig, not a reskinned vanilla skeleton. */
final class StoneWatcherRenderer extends RenderLiving<EntityStoneWatcher> {
    private static final ResourceLocation RAW = texture("");
    private static final ResourceLocation CRACKED = texture("_cracked");
    private static final ResourceLocation MINT = texture("_glow");
    private static final ResourceLocation[] BELLS = {MINT,texture("_count1"),texture("_count2"),texture("_count3")};
    private static final ResourceLocation WARNING = texture("_warning");
    private static final ResourceLocation EMBERS = texture("_embers");
    private static final ResourceLocation BODY = new ResourceLocation(NecroCraft.ID, "models/entity/stone_watcher.bbmodel");
    private static final String[] CLIPS = {"idle", "count", "expose", "warn", "watch", "return",
            "break", "hunt", "sweep", "quake", "jaws", "quake", "sweep", "quake"};
    private static BlockbenchModel model;
    private static boolean tried;

    StoneWatcherRenderer(RenderManager manager) {
        super(manager, new WatcherPose(), .83F);
    }

    private static ResourceLocation texture(String suffix) {
        return new ResourceLocation(NecroCraft.ID, "textures/entity/stone_watcher" + suffix + ".png");
    }

    private static boolean opens(EntityStoneWatcher entity, float partial) {
        return entity.phaseTwo() && (entity.pose() != EntityStoneWatcher.BREAK
                || entity.poseSeconds(partial) >= .53F || entity.deathTime > 0);
    }

    @Override protected ResourceLocation getEntityTexture(EntityStoneWatcher entity) {
        return opens(entity,0) ? CRACKED : RAW;
    }

    @Override protected float getDeathMaxRotation(EntityStoneWatcher entity) { return 0; }

    @Override protected void applyRotations(EntityStoneWatcher entity,float age,float bodyYaw,float partial) {
        // Phase one's slow turn is part of the rule. Use the synchronized entity heading rather
        // than the vanilla head-tracking body helper, which can pull the rig away from that turn.
        float heading = entity.prevRotationYaw + MathHelper.wrapDegrees(entity.rotationYaw - entity.prevRotationYaw) * partial;
        super.applyRotations(entity,age,heading,partial);
    }

    @Override public boolean shouldRender(EntityStoneWatcher boss,ICamera camera,double cameraX,double cameraY,double cameraZ) {
        // The hazard may be under our own feet while the statue is 54 blocks away or behind us.
        // Leave the model depth-tested; only its frustum shortcut must not hide a local floor cue.
        Minecraft mc=Minecraft.getMinecraft();
        return boss.trialVisual().getInteger("Mode")!=0 && mc.player!=null && boss.containsPlayer(mc.player)
                || super.shouldRender(boss,camera,cameraX,cameraY,cameraZ);
    }

    @Override public void doRender(EntityStoneWatcher boss,double x,double y,double z,float heading,float partial) {
        super.doRender(boss,x,y,z,heading,partial);
        if (!boss.isInvisible() && boss.deathTime == 0) WatcherVisual.draw(boss,x,y,z,partial);
    }

    private static BlockbenchModel data() {
        if (!tried) {
            tried = true;
            model = BlockbenchModel.load(BODY);
        }
        return model;
    }

    private static final class WatcherPose extends ModelBase {
        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            BlockbenchModel rig = data();
            if (rig == null) return;
            EntityStoneWatcher watcher = (EntityStoneWatcher) entity;
            int pose = watcher.pose();
            boolean dying = watcher.deathTime > 0;
            float partial = MathHelper.clamp(age - watcher.ticksExisted,0F,1F);
            String name = pose >= 0 && pose < CLIPS.length ? CLIPS[pose] : "idle";
            double t = watcher.poseSeconds(partial);
            if (dying) {
                name = "death";
                t = (watcher.deathTime + partial) / 20.0;
            } else if (pose == EntityStoneWatcher.HUNT) {
                if (speed > .041F) t = step * .193; // distance-driven boots, never cadence from absolute world time
                else { name = "idle"; t = 0; }
            }
            BlockbenchModel.Animation clip = rig.animation(name);
            GlStateManager.pushMatrix();
            GlStateManager.translate(0,1.501F,0);
            GlStateManager.scale(-1,-1,1);
            // Isolate cull/texture state from base rendering and restore it even on a bad resource.
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            try {
                GL11.glDisable(GL11.GL_CULL_FACE);
                rig.draw(clip,t);
                if (entity.isInvisible()) return;
                boolean warn = pose == EntityStoneWatcher.WARN || pose == EntityStoneWatcher.WATCH;
                int beat = MathHelper.clamp(watcher.countBeat(),0,3);
                ResourceLocation tint = warn ? WARNING : opens(watcher,partial) ? EMBERS
                        : pose == EntityStoneWatcher.COUNT ? BELLS[beat] : pose == EntityStoneWatcher.EXPOSE ? BELLS[3] : MINT;
                float alpha = warn ? .95F : pose == EntityStoneWatcher.EXPOSE ? 1F
                        : .86F + .08F * MathHelper.sin(age * .12F);
                if (dying) alpha *= MathHelper.clamp(1.0F - (watcher.deathTime + partial) / 15F, 0,1);
                if (alpha > .01F) addLight(rig,clip,t,tint,alpha);
            } finally {
                GL11.glPopAttrib();
                GlStateManager.popMatrix();
            }
        }

        private void addLight(BlockbenchModel rig, BlockbenchModel.Animation clip,double time,
                              ResourceLocation tint,float alpha) {
            float a = OpenGlHelper.lastBrightnessX, b = OpenGlHelper.lastBrightnessY;
            try {
                Minecraft.getMinecraft().getTextureManager().bindTexture(tint);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glDepthMask(false);
                GL11.glColor4f(1,1,1,alpha);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
                rig.draw(clip,time);
            } finally {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,a,b);
            }
        }
    }
}
