package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityNecromancer;
import studio.osx2.necrocraft.NecroCraft;

/** Draws the Necromancer from the Blockbench file models/blockbench/necromancer.bbmodel. */
final class NecromancerRenderer extends RenderLiving<EntityNecromancer> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/necromancer.png");
    private static final ResourceLocation GLOW = new ResourceLocation(NecroCraft.ID, "textures/entity/necromancer_glow.png");
    private static final ResourceLocation MODEL = new ResourceLocation(NecroCraft.ID, "models/entity/necromancer.bbmodel");
    private static final ResourceLocation CROWN = new ResourceLocation(NecroCraft.ID, "models/entity/necromancer_crown_anims.bbmodel");
    private static final ResourceLocation SOUL = new ResourceLocation(NecroCraft.ID, "models/entity/necromancer_soul_anims.bbmodel");
    private static BlockbenchModel soulClips;
    private static boolean triedSoul;
    private static BlockbenchModel crownClips;
    private static boolean triedCrown;
    private static final String[] POSES = {"idle", "cast", "summon", "slam", "ritual", "stun", "roar", "cleave", "beam", "blink", "spin", "float", "crown_rift", "crown_shadow", "crown_seal", "soul_drain", "soul_lamp_call"};
    // Key by entity identity, not a reused network ID; stale rigs disappear on unload.
    private static final java.util.Map<EntityNecromancer, Memory> MEMORY = new java.util.WeakHashMap<>();
    private static final double STRIDE_BLOCKS = 1.80;

    private static final class Memory {
        String name;
        double time;
        String from;
        double fromTime;
        double changedAt;
        int motionTick = Integer.MIN_VALUE;
        double distance, lastStride, filteredStride;
        boolean walking;
        float drawingAt = Float.NaN, direction;
        float previousAge = Float.NaN, previousStamp, clock;
        int lastPose = -1;
        Vec3d soulPalm = new Vec3d(.35,1.66,-1.36);

        // Vanilla's idle body helper can yaw the whole skeleton while a spell or a
        // cut is locked. Anchor actions to the interpolated combat heading instead.
        float orientation(EntityNecromancer boss, float body, float partial) {
            float age = boss.ticksExisted + partial;
            float base = boss.prevRotationYaw + MathHelper.wrapDegrees(boss.rotationYaw - boss.prevRotationYaw) * partial;
            float look = boss.prevRotationYawHead + MathHelper.wrapDegrees(boss.rotationYawHead - boss.prevRotationYawHead) * partial;
            boolean action = boss.pose() != EntityNecromancer.IDLE || boss.deathTime > 0;
            float target = action ? base : body + .30F * MathHelper.clamp(MathHelper.wrapDegrees(look - body), -36F, 36F);
            float elapsed = age - drawingAt;
            if (Float.isNaN(drawingAt) || elapsed < 0 || elapsed > 5) direction = target;
            else if (elapsed > 0) {
                float limit = (action ? 38F : 10F) * elapsed;
                direction += MathHelper.clamp(MathHelper.wrapDegrees(target - direction), -limit, limit);
            }
            drawingAt = age;
            return direction;
        }

        // Preserve sub-frame motion during a correction to world time. Never
        // replay a stroke. New attacks and large jumps resynchronise immediately.
        double actionSeconds(EntityNecromancer boss, float age, float partial) {
            float stamp = 20F * boss.poseSeconds(partial);
            float dt = age - previousAge;
            if (boss.pose() != lastPose || Float.isNaN(dt) || dt < 0 || dt > 4
                    || stamp - previousStamp < -2 || stamp - previousStamp > dt + 2) {
                clock = stamp;
            } else if (dt > 0) {
                clock += dt;
                clock += MathHelper.clamp(stamp - clock, -.25F * dt, .25F * dt);
                if (Math.abs(clock - stamp) > 1.1F) clock = stamp;
            }
            lastPose = boss.pose();
            previousStamp = stamp;
            previousAge = age;
            return clock / 20.0;
        }

        void measure(EntityNecromancer mob) {
            if (motionTick == mob.ticksExisted) return;
            if (motionTick != Integer.MIN_VALUE) distance = (distance + lastStride) % STRIDE_BLOCKS;
            // Do not turn a teleport, packet correction or the fall into a giant walking step.
            double moved = Math.hypot(mob.posX - mob.prevPosX, mob.posZ - mob.prevPosZ);
            lastStride = mob.onGround && moved < .85 ? moved : 0;
            filteredStride = .58 * filteredStride + .42 * lastStride;
            walking = mob.onGround && filteredStride > (walking ? .012 : .026);
            motionTick = mob.ticksExisted;
        }

        double walkTime(double length, float partial) {
            return (distance + partial * lastStride) * length / STRIDE_BLOCKS;
        }
    }
    private static BlockbenchModel model;
    private static boolean failed;

    NecromancerRenderer(RenderManager manager) {
        super(manager, new Pose(), .9F);
    }

    @Override protected ResourceLocation getEntityTexture(EntityNecromancer entity) { return TEXTURE; }
    @Override protected float getDeathMaxRotation(EntityNecromancer entity) { return 0; }

    @Override
    protected void applyRotations(EntityNecromancer entity, float age, float yaw, float partial) {
        Memory state = MEMORY.computeIfAbsent(entity, key -> new Memory());
        super.applyRotations(entity, age, state.orientation(entity, yaw, partial), partial);
    }

    @Override public void doRender(EntityNecromancer boss,double x,double y,double z,float yaw,float partial) {
        super.doRender(boss,x,y,z,yaw,partial);
        Memory state = MEMORY.get(boss);
        if (state == null || boss.isInvisible() || boss.deathTime > 0) return;
        Vec3d p = state.soulPalm;
        double a = Math.toRadians(state.direction);
        Vec3d palm = new Vec3d(-p.x*Math.cos(a)+p.z*Math.sin(a),p.y,-p.x*Math.sin(a)-p.z*Math.cos(a));
        NecromancerSoulVisual.draw(boss,palm,x,y,z,partial);
    }

    private static BlockbenchModel model() {
        if (model == null && !failed) {
            model = BlockbenchModel.load(MODEL);
            failed = model == null;
        }
        return model;
    }

    private static BlockbenchModel.Animation clip(BlockbenchModel data, String name) {
        if (name.startsWith("soul_")) {
            if (!triedSoul) {
                triedSoul = true;
                soulClips = BlockbenchModel.load(SOUL);
            }
            if (soulClips != null) return soulClips.animation(name);
        }
        if (name.startsWith("crown_")) {
            if (!triedCrown) {
                triedCrown = true;
                crownClips = BlockbenchModel.load(CROWN);
            }
            if (crownClips != null) return crownClips.animation(name);
        }
        return data.animation(name);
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
            Memory memory = MEMORY.computeIfAbsent(necromancer, id -> new Memory());
            memory.measure(necromancer);
            if (necromancer.deathTime > 0) {
                name = "death";
                time = (necromancer.deathTime + partial) / 20.0;
            } else if (necromancer.pose() != EntityNecromancer.IDLE) {
                name = POSES[necromancer.pose()];
                time = memory.actionSeconds(necromancer, age, partial);
                BlockbenchModel.Animation floatEntry = necromancer.pose() == EntityNecromancer.FLOAT ? data.animation("float") : null;
                if (floatEntry != null && time >= floatEntry.length() && data.animation("float_cycle") != null) {
                    name = "float_cycle";
                    time -= floatEntry.length();
                } else if (necromancer.isDiving() && data.animation("dive") != null) {
                    name = "dive";
                } else if (necromancer.pose() == EntityNecromancer.STUN && data.animation("land") != null) {
                    float touchdown = necromancer.touchdownSeconds(partial);
                    if (touchdown >= 0 && touchdown < .65F) {
                        name = "land";
                        time = touchdown;
                    }
                }
            } else if (memory.walking && data.animation("walk") != null) {
                name = "walk";
                time = memory.walkTime(data.animation("walk").length(), partial);
            }
            // A broken airborne ward stuns for longer than the normal stagger.
            // Keep the landing and kneeling sequence continuous across the
            // scripted STUN restart. Touchdown is an existing server timestamp.
            if ("stun".equals(name)) {
                float ground = necromancer.touchdownSeconds(partial);
                if (ground >= .65F && ground < 4.5F)
                    time = Math.min(2.90, .96 + (ground - .65) * .554);
            }
            // The ritual repeats while the shield is intact. Play the opening
            // only once, then cycle only the sustained gestures, never neutral.
            if ("ritual".equals(name) && "ritual".equals(memory.name) && age - memory.changedAt >= 20F)
                time = (20F + (age - memory.changedAt - 20F) % 48F) / 20.0;
            BlockbenchModel.Animation animation = clip(data,name);
            // Blend in entity ticks, not system time. The first bolt and subsequent loops meet
            // on the exact same authored pose; a freeze-frame crossfade there only delays the gesture.
            if (!name.equals(memory.name)) {
                boolean continuous = "float_cycle".equals(name) && "float".equals(memory.name)
                        || "land".equals(name) && "dive".equals(memory.name);
                memory.from = continuous ? null : memory.name;
                memory.fromTime = memory.time;
                memory.changedAt = age;
                memory.name = name;
            }
            memory.time = time;
            double blendTicks = "death".equals(name) ? 1.1 : "blink".equals(name) || "land".equals(name) || "dive".equals(name) ? 1.65
                    : "walk".equals(name) || "idle".equals(name) ? 3.4 : 2.35;
            double mix = memory.from == null ? 1 : Math.max(0, Math.min(1, (age - memory.changedAt) / blendTicks));
            mix = mix * mix * (3 - 2 * mix);
            BlockbenchModel.Animation fromAnimation = memory.from == null || mix >= 1 ? null : clip(data,memory.from);
            double fromTime = memory.fromTime;
            // Keep a stride alive under the cross-fade. Freezing the previous
            // support foot here produced an obvious skid into the first slash.
            if ("walk".equals(memory.from) && fromAnimation != null)
                fromTime = memory.walkTime(fromAnimation.length(), partial);
            else if ("idle".equals(memory.from)) fromTime = age / 20.0;
            if (necromancer.pose() == EntityNecromancer.CROWN_DRAIN || "soul_drain".equals(memory.from) && mix < 1) {
                Vec3d posePalms = data.socket("palm",new Vec3d(10.5,13.5,-2.85),animation,time,fromAnimation,fromTime,mix);
                if (posePalms != null) memory.soulPalm = posePalms;
            }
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
                        || necromancer.pose() == EntityNecromancer.BEAM || necromancer.pose() == EntityNecromancer.SPIN
                        || necromancer.pose() == EntityNecromancer.CROWN_DRAIN || necromancer.pose() == EntityNecromancer.CROWN_CALL;
                // The runes breathe; in the big moves they burn at full strength.
                float pulse = fierce ? 1F : .66F + .31F * MathHelper.sin(age * .135F);
                if (necromancer.deathTime > 0) pulse = MathHelper.clamp(1.2F - .065F * (necromancer.deathTime + partial), 0F, 1F);
                GlStateManager.color(1, 1, 1, pulse);
                glow(data, animation, time, fromAnimation, fromTime, mix, necromancer.deathTime > 0 ? necromancer.deathTime + partial : 0F);
                GlStateManager.color(1, 1, 1, 1);
            }
            GlStateManager.enableCull();
        }

        private static void glow(BlockbenchModel data, BlockbenchModel.Animation animation, double time, BlockbenchModel.Animation from, double fromTime, double mix, float deathTicks) {
            float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
            GL11.glPushAttrib(GL11.GL_LIGHTING_BIT | GL11.GL_TRANSFORM_BIT);
            try {
                net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(GLOW);
                GL11.glDisable(GL11.GL_LIGHTING);
                // Extinguish just the emissive pass, crown first. The base model
                // keeps its complete silhouette through the last visible tick.
                if (deathTicks > 0) {
                    java.nio.DoubleBuffer edge = org.lwjgl.BufferUtils.createDoubleBuffer(4);
                    edge.put(0).put(-1).put(0).put(3.75D - .205D * deathTicks).flip();
                    GL11.glClipPlane(GL11.GL_CLIP_PLANE0, edge);
                    GL11.glEnable(GL11.GL_CLIP_PLANE0);
                }
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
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
