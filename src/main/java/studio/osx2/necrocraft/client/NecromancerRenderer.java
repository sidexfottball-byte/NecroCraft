package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityNecromancer;
import studio.osx2.necrocraft.NecroCraft;

/** Draws the Necromancer from the Blockbench file models/blockbench/necromancer.bbmodel. */
final class NecromancerRenderer extends RenderLiving<EntityNecromancer> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/necromancer.png");
    private static final ResourceLocation GLOW = new ResourceLocation(NecroCraft.ID, "textures/entity/necromancer_glow.png");
    private static final ResourceLocation MODEL = new ResourceLocation(NecroCraft.ID, "models/entity/necromancer.bbmodel");
    private static final String[] POSES = {"idle", "cast", "summon", "slam", "ritual", "stun", "roar", "cleave", "beam", "blink", "spin", "float"};
    /** What each Necromancer played last, so that one pose melts into the next instead of snapping. */
    private static final java.util.Map<Integer, Memory> MEMORY = new java.util.HashMap<>();

    private static final class Memory {
        String name = "idle";
        double time;
        String from;
        double fromTime;
        long changedAt;
    }
    private static BlockbenchModel model;
    private static boolean failed;

    NecromancerRenderer(RenderManager manager) {
        super(manager, new Pose(), .9F);
    }

    @Override protected ResourceLocation getEntityTexture(EntityNecromancer entity) { return TEXTURE; }
    @Override protected float getDeathMaxRotation(EntityNecromancer entity) { return 0; }

    private static BlockbenchModel model() {
        if (model == null && !failed) {
            model = BlockbenchModel.load(MODEL);
            failed = model == null;
        }
        return model;
    }

    private static final class Pose extends ModelBase {
        @Override
        public void render(Entity entity, float step, float speed, float age, float yaw, float pitch, float scale) {
            BlockbenchModel data = model();
            if (data == null) return;
            EntityNecromancer necromancer = (EntityNecromancer) entity;
            String name = "idle";
            double time = age / 20.0;
            float partial = Math.max(0, Math.min(1, age - necromancer.ticksExisted));
            if (necromancer.deathTime > 0) {
                name = "death";
                time = (necromancer.deathTime + partial) / 20.0;
            } else if (necromancer.pose() != EntityNecromancer.IDLE) {
                name = POSES[necromancer.pose()];
                time = necromancer.poseSeconds(partial);
            } else if (speed > .04F) {
                name = "walk";
                time = step * .106;
            }
            BlockbenchModel.Animation animation = data.animation(name);
            // Cross-fade: when the animation changes, the last pose of the old one melts into the first of the new one.
            long nowMs = net.minecraft.client.Minecraft.getSystemTime();
            Memory memory = MEMORY.computeIfAbsent(entity.getEntityId(), id -> new Memory());
            if (!name.equals(memory.name)) {
                memory.from = memory.name;
                memory.fromTime = memory.time;
                memory.changedAt = nowMs;
                memory.name = name;
            }
            memory.time = time;
            double mix = memory.from == null ? 1 : Math.min(1, (nowMs - memory.changedAt) / 260.0);
            mix = mix * mix * (3 - 2 * mix);
            BlockbenchModel.Animation fromAnimation = memory.from == null || mix >= 1 ? null : data.animation(memory.from);
            double fromTime = memory.fromTime;
            // The blink: he is gone for a moment, in smoke.
            boolean gone = necromancer.deathTime == 0 && necromancer.pose() == EntityNecromancer.BLINK && time > .22 && time < .46;
            // The living renderer flips the model upside down for vanilla models; undo that for a Y-up file.
            GlStateManager.translate(0, 1.501F, 0);
            GlStateManager.scale(-1, -1, 1);
            GlStateManager.disableCull();
            if (!gone) data.draw(animation, time, fromAnimation, fromTime, mix);
            if (!entity.isInvisible() && !gone) {
                boolean fierce = necromancer.pose() == EntityNecromancer.RITUAL || necromancer.pose() == EntityNecromancer.ROAR
                        || necromancer.pose() == EntityNecromancer.CAST || necromancer.pose() == EntityNecromancer.SUMMON
                        || necromancer.pose() == EntityNecromancer.BEAM || necromancer.pose() == EntityNecromancer.SPIN;
                // The runes breathe; in the big moves they burn at full strength.
                float pulse = fierce ? 1F : .62F + .38F * (float) Math.sin(net.minecraft.client.Minecraft.getSystemTime() / 330.0);
                GlStateManager.color(1, 1, 1, pulse);
                glow(data, animation, time, fromAnimation, fromTime, mix);
                GlStateManager.color(1, 1, 1, 1);
            }
            GlStateManager.enableCull();
        }

        private static void glow(BlockbenchModel data, BlockbenchModel.Animation animation, double time, BlockbenchModel.Animation from, double fromTime, double mix) {
            float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
            GL11.glPushAttrib(GL11.GL_LIGHTING_BIT);
            try {
                net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(GLOW);
                GL11.glDisable(GL11.GL_LIGHTING);
                GlStateManager.enableBlend();
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
                data.draw(animation, time, from, fromTime, mix);
            } finally {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
                GlStateManager.disableBlend();
                GL11.glPopAttrib();
            }
        }
    }
}