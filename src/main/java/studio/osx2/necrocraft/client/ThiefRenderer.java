package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityThief;
import studio.osx2.necrocraft.NecroCraft;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws the thief from models/entity/thief_vagrant.bbmodel (source: models/blockbench/thief_vagrant.bbmodel). */
final class ThiefRenderer extends RenderLiving<EntityThief> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/thief_vagrant.png");
    private static final ResourceLocation GLOW = new ResourceLocation(NecroCraft.ID, "textures/entity/thief_vagrant_glow.png");
    private static final ResourceLocation MODEL = new ResourceLocation(NecroCraft.ID, "models/entity/thief_vagrant.bbmodel");
    /** Ticks a change from one animation to the next is spread over. */
    private static final float BLEND = 5F;
    private static BlockbenchModel model;
    private static boolean failed;

    ThiefRenderer(RenderManager manager) {
        super(manager, new Pose(), .45F);
    }

    @Override protected ResourceLocation getEntityTexture(EntityThief entity) { return TEXTURE; }

    private static BlockbenchModel model() {
        if (model == null && !failed) {
            model = BlockbenchModel.load(MODEL, true);
            failed = model == null;
        }
        return model;
    }

    /** What one thief was playing, so the next animation can be faded in over it. */
    private static final class Playing {
        String name;
        double time;
        String from;
        double fromTime;
        float changedAt;
    }

    private static final class Pose extends ModelBase {
        private final Map<Entity, Playing> playing = new WeakHashMap<>();

        @Override
        public void render(Entity entity, float step, float speed, float age, float yaw, float pitch, float scale) {
            BlockbenchModel data = model();
            if (data == null) return;
            boolean armed = ((EntityThief) entity).isArmed();
            String name = armed ? "idle_armed" : "idle";
            double time = age / 20.0;
            float swing = ((EntityLivingBase) entity).swingProgress;
            EntityThief thief = (EntityThief) entity;
            int act = thief.act();
            boolean once = false;
            if (thief.resting() && data.animation("sleep") != null) {
                name = "sleep";
            } else if (act == 1 && data.animation("lockpick") != null) {
                name = "lockpick";
            } else if (act == 2 && data.animation("smoke") != null) {
                name = "smoke";
                once = true;
            } else if (act == 3 && data.animation("steal") != null) {
                name = "steal";
                once = true;
            } else if (((EntityLivingBase) entity).hurtTime > 0 && data.animation("hurt") != null) {
                name = "hurt";
                once = true;
            } else if (swing > 0 && data.animation("attack") != null) {
                name = "attack";
                time = swing * data.animation("attack").length();
            } else if (speed > .04F) {
                name = armed ? "run_armed" : "run";
                time = step * .106;
            }

            Playing state = playing.computeIfAbsent(entity, key -> {
                Playing fresh = new Playing();
                fresh.name = null;
                return fresh;
            });
            if (state.name == null) {
                state.name = name;
                state.changedAt = age;
            } else if (!state.name.equals(name)) {
                state.from = state.name;
                state.fromTime = state.time;
                state.changedAt = age;
                state.name = name;
            }
            // One-shot moves play from the moment they start, not from the entity's age.
            if (once) time = Math.max(0, (age - state.changedAt) / 20.0);
            state.time = time;
            float mix = state.from == null ? 1 : (age - state.changedAt) / BLEND;
            if (mix < 0 || mix >= 1) {
                mix = 1;
                state.from = null;
            }
            BlockbenchModel.Animation animation = data.animation(name);
            BlockbenchModel.Animation previous = state.from == null ? null : data.animation(state.from);
            double fade = mix * mix * (3 - 2 * mix);

            // The living renderer flips the model upside down for vanilla models; undo that for a Y-up file.
            GlStateManager.translate(0, 1.501F, 0);
            GlStateManager.scale(-1, -1, 1);
            // Asleep he lies on his back, head towards the pillow; turned here, in model space, so he does not float.
            if (((EntityThief) entity).resting()) {
                GlStateManager.translate(0, .3F, -1F);
                GlStateManager.rotate(90F, 1, 0, 0);
            }
            GlStateManager.disableCull();
            data.draw(animation, time, previous, state.fromTime, fade);
            if (!entity.isInvisible()) glow(data, animation, time, previous, state.fromTime, fade);
            GlStateManager.enableCull();
        }

        /** The eyes: drawn again at full brightness, a little stronger on every breath. */
        private static void glow(BlockbenchModel data, BlockbenchModel.Animation animation, double time,
                                 BlockbenchModel.Animation previous, double previousTime, double fade) {
            float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
            GL11.glPushAttrib(GL11.GL_LIGHTING_BIT);
            try {
                Minecraft.getMinecraft().getTextureManager().bindTexture(GLOW);
                GL11.glDisable(GL11.GL_LIGHTING);
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
                float pulse = .75F + .25F * (float) Math.sin(Minecraft.getSystemTime() / 420.0);
                GlStateManager.color(1, 1, 1, pulse);
                data.draw(animation, time, previous, previousTime, fade);
            } finally {
                GlStateManager.color(1, 1, 1, 1);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
                GL11.glPopAttrib();
            }
        }
    }
}
