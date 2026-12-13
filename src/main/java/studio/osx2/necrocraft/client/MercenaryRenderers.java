package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityMercFx;
import studio.osx2.necrocraft.EntityMercenary;
import studio.osx2.necrocraft.NecroCraft;

/** The hired hunters, from their Blockbench files (docs/art/mercenaries.js), and their effects. */
final class MercenaryRenderers {
    private MercenaryRenderers() {}

    static final class Hunter extends RenderLiving<EntityMercenary> {
        private static final BlockbenchModel[] MODELS = new BlockbenchModel[EntityMercenary.Kind.values().length];
        private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityMercenary.Kind.values().length];

        Hunter(RenderManager manager) { super(manager, new Pose(), .45F); }

        @Override protected ResourceLocation getEntityTexture(EntityMercenary hunter) {
            int i = hunter.kind().ordinal();
            if (TEXTURES[i] == null) TEXTURES[i] = new ResourceLocation(NecroCraft.ID, "textures/entity/" + hunter.kind().id() + ".png");
            return TEXTURES[i];
        }

        private static BlockbenchModel model(EntityMercenary.Kind kind) {
            int i = kind.ordinal();
            if (MODELS[i] == null)
                MODELS[i] = BlockbenchModel.load(new ResourceLocation(NecroCraft.ID, "models/entity/" + kind.id() + ".bbmodel"), true);
            return MODELS[i];
        }

        /** What one hunter was playing, so the next clip can be faded in over it. */
        private static final class Playing {
            String name, from;
            double time, fromTime;
            float changedAt;
        }

        private static final class Pose extends ModelBase {
            private final Map<Entity, Playing> playing = new WeakHashMap<>();

            @Override public void render(Entity entity, float step, float speed, float age, float yaw, float pitch, float scale) {
                EntityMercenary hunter = (EntityMercenary) entity;
                BlockbenchModel data = model(hunter.kind());
                if (data == null) return;
                float partial = Math.max(0, Math.min(1, age - hunter.ticksExisted));
                String name = "idle";
                double time = (age + hunter.getEntityId() * 7) / 20.0;
                if (hunter.act() != EntityMercenary.NONE) {
                    name = hunter.act() == EntityMercenary.ATTACK2 && data.animation("attack2") != null ? "attack2" : "attack";
                    time = hunter.actTicks(partial) / 20.0;
                } else if (speed > .05F) {
                    name = "walk";
                    time = step * .075;
                }
                Playing now = playing.computeIfAbsent(entity, key -> new Playing());
                if (!name.equals(now.name)) {
                    now.from = now.name;
                    now.fromTime = now.time;
                    now.changedAt = age;
                    now.name = name;
                }
                now.time = time;
                double mix = now.from == null ? 1 : Math.max(0, Math.min(1, (age - now.changedAt) / 4));
                mix = mix * mix * (3 - 2 * mix);
                BlockbenchModel.Animation from = now.from == null || mix >= 1 ? null : data.animation(now.from);
                GlStateManager.translate(0, 1.501F, 0);
                GlStateManager.scale(-1, -1, 1);
                GlStateManager.disableCull();
                data.draw(data.animation(name), time, from, now.fromTime, mix);
                GlStateManager.enableCull();
            }
        }
    }

    static final class Effect extends Render<EntityMercFx> {
        Effect(RenderManager manager) { super(manager); }

        @Override protected ResourceLocation getEntityTexture(EntityMercFx fx) { return null; }

        @Override public void doRender(EntityMercFx fx, double x, double y, double z, float yaw, float partial) {
            float age = fx.ticksExisted + partial;
            float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            switch (fx.kind()) {
                case EntityMercFx.ARROW: {
                    // a bright shaft lying along its flight
                    float along = (float) Math.toDegrees(Math.atan2(fx.motionX, fx.motionZ));
                    float down = (float) -Math.toDegrees(Math.atan2(fx.motionY, Math.sqrt(fx.motionX * fx.motionX + fx.motionZ * fx.motionZ)));
                    GlStateManager.rotate(along, 0, 1, 0);
                    GlStateManager.rotate(down, 1, 0, 0);
                    for (int i = 0; i < 9; i++) {
                        GlStateManager.pushMatrix();
                        GlStateManager.translate(0, 0, .35 - i * .16);
                        GlStateManager.rotate(90, 1, 0, 0);
                        crystal(b, i == 0 ? .09F : .05F - i * .004F, 1F, .93F, .7F, i == 0 ? 1F : .8F - i * .08F);
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.FLASK:
                    GlStateManager.rotate(age * 25, 1, 0, .4F);
                    crystal(b, .17F, .5F, 1F, .35F, .9F);
                    crystal(b, .09F, .95F, 1F, .9F, .9F);
                    break;
                case EntityMercFx.SPLASH: {
                    float t = Math.min(1, age / 30F), wide = Math.min(1, age / 6F);
                    GlStateManager.translate(0, .08, 0);
                    ring(b, .4F + wide * 2.6F, .9F, 0, 360, .45F, .95F, .25F, (1 - t) * .7F);
                    for (int i = 0; i < 9; i++) {
                        GlStateManager.pushMatrix();
                        double a = i * 2.4;
                        float out = .5F + i % 3 * .8F;
                        GlStateManager.translate(Math.sin(a) * out * wide, t * (1 + i % 4 * .3), Math.cos(a) * out * wide);
                        GlStateManager.rotate(age * 9 + i * 40, .3F, 1, .2F);
                        crystal(b, .11F * (1 - t), .55F, 1F, .3F, .8F * (1 - t));
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.WAVE:
                case EntityMercFx.WAVE_HEAL: {
                    boolean heal = fx.kind() == EntityMercFx.WAVE_HEAL;
                    float t = Math.min(1, age / (heal ? 20F : 9F)), size = .5F + t * (heal ? 8 : 3.8F);
                    GlStateManager.translate(0, .1, 0);
                    ring(b, size, (heal ? 1.4F : .9F) * (1 - t) + .1F, 0, 360, heal ? .45F : 1F, heal ? 1F : .8F, heal ? .65F : .45F, (1 - t) * .9F);
                    for (int i = 0; i < 12 && !heal; i++) {
                        GlStateManager.pushMatrix();
                        double a = i * Math.PI / 6;
                        GlStateManager.translate(Math.sin(a) * size, Math.sin(t * Math.PI) * .7, Math.cos(a) * size);
                        GlStateManager.rotate(i * 50 + age * 20, 1, .4F, 0);
                        crystal(b, .14F * (1 - t), .75F, .68F, .55F, .9F);
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.BLINK:
                case EntityMercFx.RAGE: {
                    boolean rage = fx.kind() == EntityMercFx.RAGE;
                    float t = Math.min(1, age / (rage ? 20F : 9F));
                    for (int i = 0; i < 14; i++) {
                        GlStateManager.pushMatrix();
                        double a = i * 2.4 + age * .2;
                        float out = rage ? .7F : .2F + t * 1.1F;
                        GlStateManager.translate(Math.sin(a) * out, .2 + i % 7 * .27 + (rage ? t * .9 : 0), Math.cos(a) * out);
                        GlStateManager.rotate(age * 30 + i * 25, .5F, 1, .2F);
                        crystal(b, .1F * (1 - t), rage ? 1F : .65F, rage ? .2F : .5F, rage ? .12F : 1F, 1 - t);
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.BOLT:
                    // a turning crystal in a halo, with a tapering tail behind it
                    GlStateManager.translate(0, .15, 0);
                    for (int shell = 0; shell < 3; shell++) {
                        GlStateManager.pushMatrix();
                        GlStateManager.rotate(age * (22 - shell * 9) + shell * 40, .4F, 1, .3F);
                        crystal(b, .12F + shell * .09F, shell == 0 ? 1F : .6F, shell == 0 ? .9F : .35F, 1F, shell == 0 ? .95F : .4F / shell);
                        GlStateManager.popMatrix();
                    }
                    for (int i = 1; i <= 6; i++) {
                        GlStateManager.pushMatrix();
                        GlStateManager.translate(-fx.motionX * i * .38, -fx.motionY * i * .38, -fx.motionZ * i * .38);
                        GlStateManager.rotate(age * 30 + i * 33, 1, .5F, 0);
                        crystal(b, .13F - i * .017F, .7F, .4F, 1F, .6F - i * .08F);
                        GlStateManager.popMatrix();
                    }
                    break;
                case EntityMercFx.HEAL: {
                    float t = Math.min(1, age / 20F);
                    for (int i = 0; i < 3; i++) {
                        float lift = t * 1.9F - i * .35F;
                        if (lift < 0) continue;
                        GlStateManager.pushMatrix();
                        GlStateManager.translate(0, lift, 0);
                        GlStateManager.rotate(age * 14 + i * 40, 0, 1, 0);
                        ring(b, .75F - i * .08F, .12F, 0, 360, .45F, 1F, .6F, (1 - t) * .85F);
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.SLASH: {
                    float t = Math.min(1, age / 8F);
                    GlStateManager.translate(0, 1.1, 0);
                    GlStateManager.rotate(-fx.rotationYaw, 0, 1, 0);
                    GlStateManager.rotate(fx.getEntityId() % 2 == 0 ? 24 : -24, 0, 0, 1);
                    float sweep = -70 + t * 190;
                    ring(b, 1.55F, .5F * (1 - t) + .08F, sweep - 90, sweep, .95F, .97F, 1F, (1 - t) * .9F);
                    break;
                }
                default: {
                    float t = Math.min(1, age / 8F);
                    GlStateManager.translate(0, 1, 0);
                    GlStateManager.rotate(-fx.rotationYaw, 0, 1, 0);
                    GlStateManager.translate(0, 0, .9 + t * .9);
                    GlStateManager.rotate(90, 1, 0, 0);
                    ring(b, .25F + t * .95F, .22F * (1 - t) + .04F, 0, 360, 1F, .85F, .4F, (1 - t) * .9F);
                }
            }
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GlStateManager.depthMask(true);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.popMatrix();
        }

        /** A flat band of an arc lying in the ground plane; 0 degrees is ahead (+Z). */
        private static void ring(BufferBuilder b, float radius, float width, float from, float to, float r, float g, float blue, float alpha) {
            int parts = 24;
            b.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i <= parts; i++) {
                double a = Math.toRadians(from + (to - from) * i / parts), s = Math.sin(a), c = Math.cos(a);
                // the tail of an arc thins away
                float fade = to - from >= 360 ? 1 : (float) i / parts;
                b.pos(s * radius, 0, c * radius).color(r, g, blue, alpha * fade).endVertex();
                b.pos(s * (radius - width * fade), 0, c * (radius - width * fade)).color(r, g, blue, 0F).endVertex();
            }
            Tessellator.getInstance().draw();
        }

        private static void crystal(BufferBuilder b, float size, float r, float g, float blue, float alpha) {
            if (size <= 0 || alpha <= 0) return;
            float[][] p = {{size, 0, 0}, {0, 0, size}, {-size, 0, 0}, {0, 0, -size}};
            b.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < 4; i++) {
                float[] one = p[i], two = p[(i + 1) % 4];
                for (float tip : new float[]{size * 1.5F, -size * 1.5F}) {
                    b.pos(0, tip, 0).color(r, g, blue, alpha).endVertex();
                    b.pos(one[0], one[1], one[2]).color(r, g, blue, alpha * .5F).endVertex();
                    b.pos(two[0], two[1], two[2]).color(r, g, blue, alpha * .5F).endVertex();
                }
            }
            Tessellator.getInstance().draw();
        }
    }
}
