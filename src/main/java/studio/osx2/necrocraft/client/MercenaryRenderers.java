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
        private static final ResourceLocation HOST_TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/tavern_host.png");
        private static final ResourceLocation HOST_FILE = new ResourceLocation(NecroCraft.ID, "models/entity/tavern_host.bbmodel");
        private static BlockbenchModel hostModel;
        private static final ResourceLocation BARD_TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/tavern_lorn.png");
        private static final ResourceLocation BARD_FILE = new ResourceLocation(NecroCraft.ID, "models/entity/tavern_lorn.bbmodel");
        private static BlockbenchModel bardModel;

        private static boolean isBard(EntityMercenary hunter) {
            return hunter instanceof EntityMercenary.Berserk && ((EntityMercenary.Berserk) hunter).tavernBardAppearance();
        }

        private static boolean isHost(EntityMercenary hunter) {
            return hunter instanceof EntityMercenary.Guard && ((EntityMercenary.Guard) hunter).tavernHostAppearance();
        }

        Hunter(RenderManager manager) { super(manager, new Pose(), .45F); }

        @Override protected ResourceLocation getEntityTexture(EntityMercenary hunter) {
            if (isHost(hunter)) return HOST_TEXTURE;
            if (isBard(hunter)) return BARD_TEXTURE;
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

        private static BlockbenchModel model(EntityMercenary hunter) {
            if (isBard(hunter)) {
                if (bardModel == null) bardModel = BlockbenchModel.load(BARD_FILE, true);
                return bardModel;
            }
            if (!isHost(hunter)) return model(hunter.kind());
            if (hostModel == null) hostModel = BlockbenchModel.load(HOST_FILE, true);
            return hostModel;
        }

        /** What one hunter was playing, so the next clip can be faded in over it. */
        private static final class Playing {
            String name, from;
            double time, fromTime;
            float changedAt;
            boolean running;
        }

        private static final class Pose extends ModelBase {
            private final Map<Entity, Playing> playing = new WeakHashMap<>();

            @Override public void render(Entity entity, float step, float speed, float age, float yaw, float pitch, float scale) {
                EntityMercenary hunter = (EntityMercenary) entity;
                BlockbenchModel data = model(hunter);
                if (data == null) return;
                float partial = Math.max(0, Math.min(1, age - hunter.ticksExisted));
                Playing now = playing.computeIfAbsent(entity, key -> new Playing());
                String name = "idle";
                double time = (age + hunter.getEntityId() * 7) / 20.0;
                if (hunter.act() != EntityMercenary.NONE) {
                    name = hunter.act() == EntityMercenary.ATTACK2 && data.animation("attack2") != null ? "attack2" : "attack";
                    time = hunter.actTicks(partial) / 20.0;
                    if (hunter.kind() == EntityMercenary.Kind.HEALER) {
                        // Point the staff for a single mend, open both arms for the grove,
                        // fold over the book for cover. Use the approved hunter rig as-is.
                        double tick = time * 20;
                        if (hunter.act() == EntityMercenary.ATTACK) {
                            name = "attack2";
                            time = (tick <= 9 ? tick * 16 / 9 : 16 + (tick - 9) * 10 / 7) / 20;
                        } else {
                            name = "attack";
                            if (hunter.act() == EntityMercenary.VEIL) time *= 1.4;
                        }
                    }
                } else if (!hunter.onGround && hunter.kind() == EntityMercenary.Kind.BERSERK
                        && !hunter.isInWater() && data.animation("jump") != null) {
                    name = "jump";
                    // Sample the jump from vertical speed, not from time spent on screen.
                    time = Math.max(0, Math.min(.60, (.5 - hunter.motionY) * .65));
                } else if (hunter.hurtTime > 3 && data.animation("hurt") != null) {
                    name = "hurt";
                    time = Math.max(0, hunter.maxHurtTime - hunter.hurtTime + partial) / 20.0;
                } else if (speed > ("walk".equals(now.name) || "run".equals(now.name) ? .035F : .065F)) {
                    // Hysteresis keeps a hunter at the gait boundary from flickering.
                    now.running = speed > (now.running ? .58F : .74F);
                    name = now.running && data.animation("run") != null ? "run" : "walk";
                    time = step * ("run".equals(name) ? .0625 : .103);
                } else {
                    now.running = false;
                    if (isBard(hunter) && (hunter.onGround ||
                            hunter.getRidingEntity() instanceof studio.osx2.necrocraft.EntityTavernSeat)
                            && hunter.hurtTime == 0 && hunter.isSwingInProgress) {
                        BlockbenchModel.Animation strum = data.animation("strum");
                        if (strum != null && strum.length() > 0) {
                            name = "strum";
                            time = Math.max(0, Math.min(.999, hunter.getSwingProgress(partial))) * strum.length();
                        }
                    }
                }
                if (!name.equals(now.name)) {
                    now.from = now.name;
                    now.fromTime = now.time;
                    now.changedAt = age;
                    now.name = name;
                }
                now.time = time;
                // A four-tick transition would swallow the berserker's five-tick slam.
                double fadeTicks = name.startsWith("attack") ? 1.65 : "hurt".equals(name) ? 1.15
                        : "jump".equals(name) ? 2 : "strum".equals(name) || "strum".equals(now.from) ? 1.25 : 3.2;
                double mix = now.from == null ? 1 : Math.max(0, Math.min(1, (age - now.changedAt) / fadeTicks));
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
                case EntityMercFx.QUAKE: {
                    float front = .8F + Math.min(age, 18) * .48F, fade = Math.min(1, (22 - age) / 6F);
                    if (fade <= 0) break;
                    GlStateManager.translate(0, .1, 0);
                    sealBand(b, front, .55F, 0, 360, .72F, 1F, .36F, .75F * fade);
                    sealBand(b, front * .8F, .22F, 0, 360, .5F, .85F, .25F, .4F * fade);
                    for (int i = 0; i < 18; i++) {
                        GlStateManager.pushMatrix();
                        double a = i * Math.PI / 9;
                        GlStateManager.translate(Math.sin(a) * front, .35 * fade, Math.cos(a) * front);
                        GlStateManager.rotate((float) Math.toDegrees(a), 0, 1, 0);
                        GlStateManager.scale(1, 2.4, 1);
                        crystal(b, (.17F + i % 3 * .04F) * fade, .62F, .95F, .28F, .9F * fade);
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.RAIN: {
                    float t = age - fx.delay();
                    if (t < 0) break;
                    GlStateManager.translate(0, .08, 0);
                    float fade = Math.min(1, (36 - t) / 10F);
                    if (fade <= 0) break;
                    if (t < 22) {
                        sealBand(b, 1.35F, .12F, 0, 360, 1F, .85F, .35F, .3F + t / 22F * .65F);
                        sealBand(b, .15F + 1.15F * t / 22F, .1F, 0, 360, 1F, .95F, .6F, .8F);
                    } else sealBand(b, 1.35F, .22F, 0, 360, 1F, .85F, .35F, .65F * fade);
                    if (t > 16) for (int i = 0; i < 7; i++) {
                        float fall = Math.min(1, (t - 16 - i % 3) / 6F);
                        if (fall < 0) continue;
                        GlStateManager.pushMatrix();
                        double a = i * 2.4;
                        float out = i == 0 ? 0 : .3F + i % 3 * .38F;
                        GlStateManager.translate(Math.sin(a) * out, .55 + (1 - fall * fall) * 9, Math.cos(a) * out);
                        GlStateManager.scale(1, fall < 1 ? 7 : 3.2, 1);
                        crystal(b, .085F, 1F, .93F, .6F, .95F * fade);
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.KNIFE: {
                    float along = (float) Math.toDegrees(Math.atan2(fx.motionX, fx.motionZ));
                    float down = (float) -Math.toDegrees(Math.atan2(fx.motionY, Math.sqrt(fx.motionX * fx.motionX + fx.motionZ * fx.motionZ)));
                    GlStateManager.rotate(along, 0, 1, 0);
                    GlStateManager.rotate(down, 1, 0, 0);
                    for (int i = 0; i < 6; i++) {
                        GlStateManager.pushMatrix();
                        GlStateManager.translate(0, 0, .3 - i * .17);
                        GlStateManager.rotate(90, 1, 0, 0);
                        crystal(b, i == 0 ? .11F : .055F - i * .007F, .82F, .48F, 1F, i == 0 ? 1F : .75F - i * .11F);
                        GlStateManager.popMatrix();
                    }
                    break;
                }
                case EntityMercFx.ROOT: {
                    float rootAge = age - fx.delay();
                    if (rootAge < 0) break;
                    GlStateManager.translate(0, .08, 0);
                    if (rootAge < 20) {
                        float t = rootAge / 20F;
                        sealBand(b, 1.35F, .12F, 0, 360, .55F, 1F, .3F, .35F + t * .6F);
                        sealBand(b, .15F + 1.15F * t, .1F, 0, 360, .85F, 1F, .45F, .8F);
                    } else {
                        float up = Math.min(1, (rootAge - 20) / 4F), fade = Math.min(1, (42 - rootAge) / 10F);
                        if (fade <= 0) break;
                        up = 1 - (1 - up) * (1 - up);
                        sealBand(b, 1.35F, .2F, 0, 360, .55F, 1F, .3F, .6F * fade);
                        for (int i = 0; i < 9; i++) {
                            GlStateManager.pushMatrix();
                            double a = i * 2.4;
                            float out = i == 0 ? 0 : .35F + i % 3 * .38F, tall = (2.6F - out * 1.1F) * up * fade;
                            GlStateManager.translate(Math.sin(a) * out, tall * .5, Math.cos(a) * out);
                            GlStateManager.rotate((float) Math.toDegrees(a), 0, 1, 0);
                            GlStateManager.rotate(out * 22, 1, 0, 0);
                            GlStateManager.scale(1, Math.max(.05F, tall / .42F), 1);
                            crystal(b, .14F, i % 2 == 0 ? .62F : .42F, i % 2 == 0 ? .95F : .7F, .2F, .9F * fade);
                            GlStateManager.popMatrix();
                        }
                    }
                    break;
                }
                case EntityMercFx.MEND:
                case EntityMercFx.GROVE:
                case EntityMercFx.VEIL:
                    healingCircle(b, fx.kind(), age);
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

        /** A golden seal at the patient, a leafy green field, or a violet closing veil. */
        private static void healingCircle(BufferBuilder b, int kind, float age) {
            boolean grove = kind == EntityMercFx.GROVE, veil = kind == EntityMercFx.VEIL;
            float t = Math.min(1, age / (grove ? 32F : 22F));
            float alpha = Math.min(1, 4 * (1 - t));
            float bloom = Math.min(1, age / (grove ? 12F : 5F));
            bloom = 1 - (1 - bloom) * (1 - bloom);
            float radius = grove ? .8F + 7.2F * bloom : veil ? 1.45F - .9F * t : .42F + .62F * bloom;
            float r = grove ? .21F : veil ? .7F : 1F, g = grove ? 1F : veil ? .52F : .84F;
            float blue = grove ? .62F : veil ? 1F : .34F;
            GlStateManager.translate(0, .18, 0);
            GlStateManager.rotate(age * (veil ? -7 : grove ? 1.7F : 4), 0, 1, 0);
            sealBand(b, radius, grove ? .17F : .092F, 0, 360, r, g, blue, alpha);
            sealBand(b, .78F * radius, grove ? .102F : .054F, 0, 360, r, g, blue, .78F * alpha);
            if (grove) sealBand(b, 1.7F * bloom + .2F, .108F, 0, 360, .72F, 1F, .32F, alpha);
            int count = grove ? 12 : veil ? 6 : 4;
            for (int i = 0; i < count; ++i) {
                GlStateManager.pushMatrix();
                GlStateManager.rotate(360F * i / count, 0, 1, 0);
                if (veil) {
                    GlStateManager.translate(0, t * 1.9, 0);
                    sealBand(b, radius, .103F, -42, 4, r, g, blue, .9F * alpha);
                } else {
                    sealBand(b, radius * .91F, grove ? .19F : .07F, -14, 4, r, g, blue, .90F * alpha);
                    sealBand(b, radius * .97F, radius * .16F, -1.5F, 1.5F, r, g, blue, alpha);
                }
                GlStateManager.translate(0, veil ? .08 : .13 + .63 * t + .1 * Math.sin(i + .3 * age), radius * .87);
                GlStateManager.scale(1, veil ? 2.8 : 1.4, 1);
                crystal(b, (grove ? .18F : .108F) * alpha, r, g, blue, alpha);
                GlStateManager.popMatrix();
            }
        }

        // Flat shading can use just the last vertex of each primitive. A transparent
        // inside edge would then erase the entire band. Give all four corners colour.
        private static void sealBand(BufferBuilder b, float radius, float width, float from, float to,
                                     float r, float g, float blue, float alpha) {
            if (alpha <= 0) return;
            int n = Math.max(1, (int) Math.ceil((to - from) / 4));
            double inner = Math.max(.01, radius - width);
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < n; i++) {
                double a = Math.toRadians(from + (to - from) * i / n);
                double z = Math.toRadians(from + (to - from) * (i + 1) / n);
                double x0 = Math.sin(a), z0 = Math.cos(a), x1 = Math.sin(z), z1 = Math.cos(z);
                b.pos(x0 * radius, 0, z0 * radius).color(r, g, blue, alpha).endVertex();
                b.pos(x1 * radius, 0, z1 * radius).color(r, g, blue, alpha).endVertex();
                b.pos(x1 * inner, 0, z1 * inner).color(r, g, blue, alpha).endVertex();
                b.pos(x0 * inner, 0, z0 * inner).color(r, g, blue, alpha).endVertex();
            }
            Tessellator.getInstance().draw();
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
