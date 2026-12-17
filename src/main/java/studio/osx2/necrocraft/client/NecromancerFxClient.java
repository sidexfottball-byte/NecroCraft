package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.network.INetHandler;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static studio.osx2.necrocraft.NecromancerFx.*;

/** The Warden's own palette and hard-edged silhouettes. No particle atlases or vanilla effect sprites. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class NecromancerFxClient {
    private static final int CAP = 144;
    private static final int[] LIFE = {15, 18, 19, 18, 10, 11, 13, 11, 16, 11, 24, 58, 18,
            20, 19, 22, 22, 17, 7, 9, 18, 22, 39, 13, 11, 14, 16, 11, 20, 9, 23, 11, 29, 16, 30, 23, 23};
    private static final int JADE = 0x51F6AD, MINT = 0xC8FFE3, DEEP = 0x146B58, VOID = 0x0B2829,
            BONE = 0xF5DCAD, WARM = 0xDFA869, ROYAL = 0xAD83F1, SHADE = 0x42336D, PALE = 0xE2D9FF,
            DARK = 0x11151D;
    private static final double TAU = Math.PI * 2;
    private static final List<Fx> QUEUE = new ArrayList<>();
    private static final ResourceLocation ECHO_MODEL = new ResourceLocation(NecroCraft.ID, "models/entity/necromancer_echo.bbmodel");
    private static final ResourceLocation ECHO_TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/necromancer_echo.png");
    private static final Map<Integer, EchoTrack> ECHOES = new LinkedHashMap<>();
    private static final Map<Integer, Long> RETIRED_ECHOES = new LinkedHashMap<>();
    private static final int ECHO_KEEP = 9, ECHO_CAP = 16;
    private static long echoTick;
    private static double echoFrame;
    private static BlockbenchModel echoModel;
    private static boolean triedEchoModel;
    private static int untrackedId;
    private static World scene;
    private static long sequence;
    private static final Vec3d UP = new Vec3d(0, 1, 0);

    private NecromancerFxClient() {}

    public static void receive(INetHandler connection, int dimension, int kind, double x, double y, double z,
                               float yaw, float size, int lifetime) {
        receive(connection, dimension, kind, x, y, z, yaw, size, lifetime, 0, Long.MIN_VALUE);
    }

    /** trackId is used by echoes alone; ordinary visual fragments retain the old behavior. */
    public static void receive(INetHandler connection, int dimension, int kind, double x, double y, double z,
                               float yaw, float size, int lifetime, int trackId) {
        receive(connection, dimension, kind, x, y, z, yaw, size, lifetime, trackId, Long.MIN_VALUE);
    }

    /** Source ticks describe the recorded route, not packet receive time. */
    public static void receive(INetHandler connection, int dimension, int kind, double x, double y, double z,
                               float yaw, float size, int lifetime, int trackId, long sourceTick) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if (mc.getConnection() != connection || mc.world == null || mc.world.provider.getDimension() != dimension) return;
            local(mc.world, kind, x, y, z, yaw, size, lifetime, trackId, sourceTick);
        });
    }

    public static void local(World world, int kind, double x, double y, double z, float yaw, float size, int lifetime) {
        local(world, kind, x, y, z, yaw, size, lifetime, 0, Long.MIN_VALUE);
    }

    private static void local(World world, int kind, double x, double y, double z, float yaw, float size, int lifetime, int trackId, long sourceTick) {
        Minecraft mc = Minecraft.getMinecraft();
        if (world == null || world != mc.world || kind < 0 || kind >= LIFE.length) return;
        resetIfNeeded(world);
        if (kind == ECHO) {
            sampleEcho(trackId, new Vec3d(x, y, z), yaw, size, echoTick,
                    sourceTick == Long.MIN_VALUE ? echoTick : sourceTick);
            return;
        }
        if (QUEUE.size() >= CAP) {
            // Reserve capacity for attack telegraphs and impacts instead of retaining ambient dust.
            int low = -1;
            for (int i = 0; i < QUEUE.size(); i++) {
                int old = QUEUE.get(i).kind;
                if (old == AURA || old == ECHO_TRAIL || old == FLIGHT || old == DESCENT) { low = i; break; }
            }
            if (low >= 0) QUEUE.remove(low);
            else if (kind == AURA || kind == ECHO_TRAIL || kind == FLIGHT || kind == DESCENT) return;
            else QUEUE.remove(0);
        }
        QUEUE.add(new Fx(kind, new Vec3d(x, y, z), yaw, size, world.getTotalWorldTime(),
                lifetime == 0 ? LIFE[kind] : lifetime, ++sequence));
    }

    private static void resetIfNeeded(World current) {
        if (current != scene) {
            QUEUE.clear();
            ECHOES.clear();
            RETIRED_ECHOES.clear();
            untrackedId = 0;
            echoFrame = echoTick = 0;
            scene = current;
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        World world = Minecraft.getMinecraft().world;
        resetIfNeeded(world);
        if (world == null) return;
        // WorldClient's total time can be corrected by incoming time-sync packets. Never drive ghost motion with it.
        if (!Minecraft.getMinecraft().isGamePaused()) echoTick++;
        Iterator<Map.Entry<Integer, EchoTrack>> shadows = ECHOES.entrySet().iterator();
        while (shadows.hasNext()) {
            Map.Entry<Integer, EchoTrack> row = shadows.next();
            if (echoTick >= row.getValue().updated + ECHO_KEEP) {
                retireEcho(row.getKey(), row.getValue().latest().tick);
                shadows.remove();
            }
        }
        long tick = world.getTotalWorldTime();
        Iterator<Fx> iter = QUEUE.iterator();
        while (iter.hasNext()) {
            Fx fx = iter.next();
            if (tick >= fx.start + fx.life || tick < fx.start) iter.remove();
        }
    }

    @SubscribeEvent public static void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity camera = mc.getRenderViewEntity();
        if (scene == null || scene != mc.world || camera == null || (QUEUE.isEmpty() && ECHOES.isEmpty())) return;
        float partial = event.getPartialTicks();
        Vec3d view = new Vec3d(camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partial,
                camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partial,
                camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partial);
        long now = scene.getTotalWorldTime();
        double ghostFrame = echoFrame = Math.max(echoFrame, echoTick + Math.max(0, Math.min(1, partial)));
        if (!ECHOES.isEmpty() && !triedEchoModel) {
            triedEchoModel = true;
            echoModel = BlockbenchModel.load(ECHO_MODEL, true);
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_POLYGON_BIT);
        try {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDepthMask(false);
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder b = tess.getBuffer();
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (Fx fx : QUEUE) {
                double age = (now - fx.start + partial) / fx.life;
                if (age < 0 || age > 1 || fx.at.squareDistanceTo(view) > 68 * 68) continue;
                draw(b, fx, fx.at.subtract(view), age);
            }
            if (echoModel == null) {
                for (EchoTrack track : ECHOES.values()) {
                    track.frame(ghostFrame);
                    Vec3d at = track.position;
                    if (at.squareDistanceTo(view) > 68 * 68) continue;
                    apparition(b, at.subtract(view), new Fx(ECHO, at, track.facing, track.size, now, ECHO_KEEP, 0),
                            1 - track.alpha(ghostFrame));
                }
            }
            tess.draw();
            if (echoModel != null && !ECHOES.isEmpty()) renderEchoes(mc, view, ghostFrame);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void sampleEcho(int trackId, Vec3d target, float yaw, float size, long arrival, long source) {
        int id = trackId;
        if (id == 0) {
            // Compatibility fallback. Leader samples never displace tracked bodies at path intersections.
            double nearest = 3.24;
            for (Map.Entry<Integer, EchoTrack> row : ECHOES.entrySet()) {
                EchoTrack t = row.getValue();
                if (row.getKey() >= 0 || arrival <= t.updated || arrival - t.updated > 6) continue;
                double candidate = t.latest().point.squareDistanceTo(target);
                if (candidate < nearest) {
                    nearest = candidate;
                    id = row.getKey();
                }
            }
            if (id == 0) id = --untrackedId;
        }
        EchoTrack track = ECHOES.get(id);
        if (track == null) {
            Long retired = RETIRED_ECHOES.get(id);
            if (retired != null && source <= retired) return;
            if (ECHOES.size() >= ECHO_CAP) {
                Iterator<Map.Entry<Integer, EchoTrack>> entries = ECHOES.entrySet().iterator();
                Map.Entry<Integer, EchoTrack> eldest = entries.next();
                retireEcho(eldest.getKey(), eldest.getValue().latest().tick);
                entries.remove();
            }
            ECHOES.put(id, new EchoTrack(target, yaw, size, arrival, source));
        } else {
            track.accept(target, yaw, size, arrival, source);
        }
    }

    private static void retireEcho(int trackId, long source) {
        if (trackId <= 0) return;
        RETIRED_ECHOES.put(trackId, source);
        while (RETIRED_ECHOES.size() > 64) RETIRED_ECHOES.remove(RETIRED_ECHOES.keySet().iterator().next());
    }

    private static void renderEchoes(Minecraft mc, Vec3d view, double tick) {
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glFrontFace(GL11.GL_CW); // The shared Blockbench cube reader emits clockwise exterior quads.
        GL11.glCullFace(GL11.GL_BACK);
        GL11.glDepthMask(true);
        mc.getTextureManager().bindTexture(ECHO_TEXTURE);
        BlockbenchModel.Animation glide = echoModel.animation("shadow_glide");
        BlockbenchModel.Animation hover = echoModel.animation("shadow_hover");
        try {
            for (EchoTrack track : ECHOES.values()) {
                track.frame(tick);
                Vec3d at = track.position;
                if (at.squareDistanceTo(view) > 68 * 68) continue;
                Vec3d p = at.subtract(view);
                float dwell = (float) track.alpha(tick);
                if (dwell < .03F) continue;
                GL11.glColor4f(1, 1, 1, .95F * dwell);
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(p.x, p.y, p.z);
                    GlStateManager.rotate(180F - track.facing, 0F, 1F, 0F);
                    GlStateManager.scale(track.size, track.size, track.size);
                    // Bank around the chest, not the feet; never displace the network route.
                    GlStateManager.translate(0, .96, 0);
                    GlStateManager.rotate((float) track.lean, 0, 0, 1);
                    GlStateManager.translate(0, -.96, 0);
                    echoModel.draw(glide, track.cycle, hover, track.cycle, track.moving);
                } finally {
                    GlStateManager.popMatrix();
                }
            }
        } finally {
            GlStateManager.bindTexture(previous);
        }
    }

    private static final class EchoTrack {
        // 2.3 ticks plus fractional frame averaging; latest packets can already bracket most render timestamps.
        private static final double BUFFER = 2.30, CARRY = 1.05, EXTRAPOLATION_TAIL = 1.35;
        private final List<EchoSample> samples = new ArrayList<>();
        private final double[] offsets = new double[8];
        private int offsetIndex, offsetCount;
        private double offset, minOffset, sourceFrame, frameAt;
        private long barrier = Long.MIN_VALUE;
        long updated;
        Vec3d position;
        float facing, size;
        double moving, cycle, pace, lean;

        EchoTrack(Vec3d at, float yaw, float size, long arrival, long source) {
            samples.add(new EchoSample(at, yaw, source));
            position = at;
            facing = yaw;
            this.size = size;
            updated = arrival;
            offset = minOffset = arrival - (double) source;
            noteOffset(offset);
            sourceFrame = source - BUFFER;
            frameAt = arrival;
        }

        EchoSample latest() { return samples.get(samples.size() - 1); }

        void accept(Vec3d point, float yaw, float size, long arrival, long source) {
            EchoSample recent = latest();
            if (source < barrier || (source <= recent.tick && source + 3 < sourceFrame)) return;
            int insert = samples.size();
            while (insert > 0 && samples.get(insert - 1).tick > source) insert--;
            if (insert > 0 && samples.get(insert - 1).tick == source) return;
            if (insert == samples.size()) {
                double gap = Math.max(1, source - (double) recent.tick);
                if (point.squareDistanceTo(recent.point) > Math.max(8, gap * gap * 1.1)) {
                    // True route discontinuity, not a render freeze; never drag a ghost through a wall.
                    samples.clear();
                    insert = 0;
                    barrier = source;
                    position = point;
                    facing = yaw;
                    moving = pace = lean = 0;
                    sourceFrame = source - BUFFER;
                }
                updated = arrival;
                this.size = size;
                noteOffset(arrival - (double) source);
            }
            samples.add(insert, new EchoSample(point, yaw, source));
            if (samples.size() > 10) samples.remove(0);
        }

        private void noteOffset(double measured) {
            offsets[offsetIndex] = measured;
            offsetIndex = (offsetIndex + 1) % offsets.length;
            offsetCount = Math.min(offsetCount + 1, offsets.length);
            minOffset = offsets[0];
            for (int i = 1; i < offsetCount; i++) minOffset = Math.min(minOffset, offsets[i]);
        }

        double alpha(double tick) {
            // A missed sample or a short burst of delay should not flicker a still-relevant target.
            return Math.max(0, Math.min(1, (ECHO_KEEP - (tick - updated)) / 3.0));
        }

        void frame(double tick) {
            double elapsed = tick - frameAt;
            if (elapsed <= 0) return;
            frameAt = tick;
            offset += Math.max(-elapsed * .18, Math.min(elapsed * .12, minOffset - offset));
            sourceFrame = Math.max(sourceFrame, tick - offset - BUFFER);
            EchoSample goal = route(sourceFrame);
            Vec3d previous = position;
            double blend = -Math.expm1(-elapsed * 2.4);
            Vec3d correction = goal.point.subtract(previous).scale(blend);
            EchoSample end = latest();
            EchoSample older = samples.size() >= 2 ? samples.get(samples.size() - 2) : end;
            double strideSpeed = end.point.subtract(older.point).lengthVector()
                    / Math.max(1, end.tick - (double) older.tick);
            // A late burst may shift the sampled route ahead, but it never gets a one-frame position snap.
            double budget = elapsed * Math.min(.95, Math.max(.28, strideSpeed * 1.55 + .12));
            double distance = correction.lengthVector();
            position = previous.add(distance <= budget ? correction : correction.scale(budget / distance));
            double turn = shortest(goal.yaw - facing) * -Math.expm1(-elapsed * 1.35);
            facing += (float) Math.max(-28 * elapsed, Math.min(28 * elapsed, turn));
            double speed = position.subtract(previous).lengthVector() / elapsed;
            // Network strides are discrete, the cloth is not. Filter the speed
            // before choosing a gait and bank softly into changes of heading.
            pace += (speed - pace) * -Math.expm1(-elapsed * .47);
            double goalMix = Math.max(0, Math.min(1, (pace - .018) / .17));
            goalMix *= goalMix * (3 - 2 * goalMix);
            moving += (goalMix - moving) * -Math.expm1(-elapsed * .36);
            double bank = Math.max(-10, Math.min(10, -turn / elapsed * .55)) * moving;
            lean += (bank - lean) * -Math.expm1(-elapsed * .40);
            cycle += elapsed * (.86 + .34 * moving) / 20.0;
        }

        private EchoSample route(double time) {
            EchoSample first = samples.get(0);
            if (time <= first.tick || samples.size() == 1) return first;
            for (int i = 1; i < samples.size(); i++) {
                EchoSample next = samples.get(i);
                if (time > next.tick) continue;
                EchoSample prev = samples.get(i - 1);
                EchoSample before = i >= 2 ? samples.get(i - 2) : null;
                EchoSample after = i + 1 < samples.size() ? samples.get(i + 1) : null;
                double length = next.tick - (double) prev.tick, u = (time - prev.tick) / length;
                Vec3d linear = next.point.subtract(prev.point).scale(1 / length);
                Vec3d incoming = before == null ? linear : prev.point.subtract(before.point).scale(1 / (prev.tick - (double) before.tick));
                Vec3d outgoing = after == null ? linear : after.point.subtract(next.point).scale(1 / (after.tick - (double) next.tick));
                Vec3d a = slope(linear, incoming), b = slope(linear, outgoing);
                // Hermite: uninterrupted running carries velocity through a keyframe; corners do not overshoot.
                double u2 = u * u, u3 = u2 * u;
                Vec3d point = prev.point.scale(2 * u3 - 3 * u2 + 1)
                        .add(a.scale((u3 - 2 * u2 + u) * length))
                        .add(next.point.scale(-2 * u3 + 3 * u2))
                        .add(b.scale((u3 - u2) * length));
                return new EchoSample(point, (float) (prev.yaw + shortest(next.yaw - prev.yaw) * u), prev.tick);
            }
            EchoSample end = latest(), prior = samples.get(samples.size() - 2);
            double forward = Math.max(0, time - end.tick);
            // Short, decelerating extrapolation masks a delayed packet but never predicts indefinitely.
            double tail = Math.max(0, Math.min(EXTRAPOLATION_TAIL, forward - CARRY));
            double extension = Math.min(forward, CARRY) + tail * (1 - .5 * tail / EXTRAPOLATION_TAIL);
            Vec3d v = end.point.subtract(prior.point).scale(1 / (end.tick - (double) prior.tick));
            return new EchoSample(end.point.add(v.scale(extension)), end.yaw, end.tick);
        }

        private static Vec3d slope(Vec3d a, Vec3d b) {
            return new Vec3d(slope(a.x, b.x), slope(a.y, b.y), slope(a.z, b.z));
        }
        private static double slope(double a, double b) {
            return a * b <= 0 ? 0 : 2 * a * b / (a + b);
        }
        private static double shortest(double delta) {
            return delta - 360 * Math.rint(delta / 360);
        }
    }

    private static final class EchoSample {
        final Vec3d point;
        final float yaw;
        final long tick;
        EchoSample(Vec3d point, float yaw, long tick) { this.point = point; this.yaw = yaw; this.tick = tick; }
    }

    private static void draw(BufferBuilder b, Fx fx, Vec3d p, double t) {
        final double s = fx.size, face = fx.angle;
        final double f = Math.pow(1 - t, 1.35), e = 1 - (1 - t) * (1 - t);
        switch (fx.kind) {
            case AURA:
                for (int i = 0; i < 3; i++) {
                    double a = fx.seedy + i * TAU / 3 + t * .85;
                    double radius = (.35 + i * .12) * s * (1 + t * .12);
                    Vec3d m = radial(p, a, radius, (.15 + i * .46 + t * .65) * s);
                    pixel(b, m, (.042 + .023 * i) * s, a, i == 1 ? MINT : JADE, 128 * f);
                }
                break;
            case CROWN_RIFT_TELL: case CROWN_RIFT_HIT:
                crownLane(b,p,fx,t); break;
            case CROWN_DASH_TELL: case CROWN_DASH_HIT:
                crownDash(b,p,fx,t); break;
            case CROWN_SEAL_TELL: case CROWN_SEAL_HIT: case CROWN_SAFE:
                crownArc(b,p,fx,t); break;
            case CROWN_LAMP_TELL: case CROWN_LAMP_RISE: case CROWN_LAMP_FALL:
                crownLamp(b,p,fx,t); break;
            case CROWN_ORBS:
                crownOrbs(b,p,fx,t); break;
            case CAST_CHARGE:
                orbit(b, p, fx, t, s, JADE, MINT, 7);
                break;
            case CAST_MARK: case BOLT_MARK:
                seal(b, p, fx, t, fx.kind == BOLT_MARK);
                break;
            case CAST_BURST:
                wave(b, p, fx, t, s * .92, .13, JADE, MINT, 12, 176);
                fan(b, p, fx, t, s * .68, 1.5, JADE, VOID, 18, true);
                for (int i = 0; i < 5; i++) {
                    double a = face + i * TAU / 5 + .52;
                    Vec3d foot = radial(p, a, (.35 + .21 * i) * e, .09);
                    Vec3d top = radial(foot, a, (.2 + .045 * i) * s * t + .12, (.6 + .2 * i) * s * e);
                    stroke(b, foot, top, .045 * s * f, a, i % 2 == 0 ? JADE : MINT, 185 * f);
                }
                break;
            case SHOCKWAVE:
                wave(b, p, fx, t, s, .095, WARM, BONE, 32, 180);
                wave(b, p.addVector(0, .03, 0), fx, Math.max(0, t - .14), s * .82, .058, DEEP, JADE, 24, 132 * f);
                fan(b, p, fx, t, s * .93, .6, WARM, DARK, 22, false);
                break;
            case SLASH:
                if (s > 5F) blade(b, p, fx, t, Math.PI * .5, false);
                else downcut(b, p, fx, t);
                break;
            case SPIN:
                blade(b, p, fx, t, Math.PI, true);
                break;
            case BEAM_CHARGE:
                beamCharge(b, p, fx, t);
                break;
            case BEAM_FIRE:
                beam(b, p, fx, t);
                break;
            case BLINK_OUT: case BLINK_IN:
                collapse(b, p, fx, t, fx.kind == BLINK_IN);
                break;
            case SUMMON:
                summon(b, p, fx, t);
                break;
            case RITUAL:
                ritual(b, p, fx, t);
                break;
            case STUN:
                for (int i = 0; i < 5; i++) {
                    double a = face + i * TAU / 5 + t * 1.7;
                    Vec3d m = radial(p, a, s * (.48 + .24 * t), .14 + .25 * e);
                    pixel(b, m, .075 + .03 * (i % 3), a, i % 2 == 0 ? PALE : ROYAL, 183 * f);
                }
                break;
            case ROAR:
                for (int i = 0; i < 3; i++) {
                    double q = (t - i * .14) / .77;
                    if (q <= 0 || q >= 1) continue;
                    double height = .08 + .32 * i;
                    double radius = (.10 + .90 * (1 - (1 - q) * (1 - q))) * s;
                    ring(b, p, radius, .07 + i * .03, height, face + .22 * i, 12, .83,
                         i == 0 ? JADE : i == 1 ? ROYAL : DEEP, 164 * (1 - q));
                }
                fan(b, p, fx, t, .58 * s, .5, ROYAL, JADE, 13, false);
                break;
            case FLIGHT:
                for (int i = 0; i < 5; i++) {
                    double a = fx.seedy + i * TAU / 5 + t * 1.4;
                    Vec3d m = radial(p, a, (.58 + .23 * t) * s, (.03 - t * .76 - i * .1) * s);
                    pixel(b, m, (.04 + .013 * (i % 3)) * s, a, i % 3 == 0 ? PALE : JADE, 156 * f);
                    stroke(b, m, m.addVector(0, .14 * s, 0), .017 * s, a, DEEP, 102 * f);
                }
                break;
            case STEP:
                ring(b, p, .58 * s, .04 * s, .055 + .19 * t, Math.PI / 4, 4, .94,
                        JADE, 190 * f);
                fan(b, p, fx, t, .45 * s, .48, JADE, PALE, 8, false);
                break;
            case BOLT_HIT:
                bolt(b, p, fx, t);
                break;
            case ECHO_TRAIL:
                for (int i = 0; i < 2; i++) {
                    Vec3d foot = radial(p, face + (i == 0 ? .8 : -.8), .18, .045 + t * .14);
                    plate(b, foot, .086, .17, face, i == 0 ? JADE : ROYAL, 113 * f);
                }
                break;
            case ECHO_BURST:
                fan(b, p, fx, t, 1.8 * s, 1.2, ROYAL, DEEP, 16, true);
                wave(b, p, fx, t, 1.4 * s, .085, ROYAL, JADE, 9, 160);
                break;
            case LAND:
                fan(b, p, fx, t, .8 * s, 1.2, BONE, DEEP, 16, false);
                wave(b, p, fx, t, s, .10, WARM, JADE, 16, 165);
                break;
            case DEATH:
                fan(b, p.addVector(0, t * 1.0, 0), fx, t, 2.6 * s, 2.2, JADE, ROYAL, 24, true);
                ring(b, p, (.8 + 2.4 * e) * s, .06, .045, face - t, 12, .81, JADE, 190 * f);
                break;
            case WARD:
                ward(b, p, fx, t);
                break;
            case DESCENT:
                for (int i = 0; i < 6; i++) {
                    double a = fx.seedy + i * TAU / 6;
                    Vec3d m = radial(p, a, s * (.32 + .38 * e), (i % 3) * .34 + t * .8);
                    stroke(b, m, m.addVector(0, .56 * s * f, 0), .032 * s, a, i % 2 == 0 ? JADE : BONE, 150 * f);
                }
                break;
            default:
                break;
        }
    }

    private static void crownLamp(BufferBuilder b, Vec3d p, Fx fx, double t) {
        boolean tell = fx.kind == CROWN_LAMP_TELL, rise = fx.kind == CROWN_LAMP_RISE;
        double flare = tell ? .22 + .78 * Math.min(1,t*3) : (1 - t)*(1 - .5*t);
        double r = (tell ? 1 : .48+.72*t)*fx.size;
        ring(b,p,r,.085,.008,-t*1.1,8,.74,WARM,185*flare);
        ring(b,p,r*.70,.035,.014,t*.8,4,.85,JADE,145*flare);
        for (int i = 0; i < 8; i++) {
            double a = i * TAU / 8.0;
            Vec3d foot = radial(p,a,r*.84,.03);
            Vec3d top = radial(foot,a,r*(rise ? -.24*t : tell ? -.08 : .35*t),
                    tell ? .10 + .62*t*t : (rise ? 1.75 : .68)*Math.sin(t*Math.PI));
            stroke(b,foot,top,(tell ? .042 : .078)*flare,a,i%2 == 0 ? WARM : MINT,215*flare);
            if (!tell) pixel(b,top,.09*flare,a+t*2,i%2==0?BONE:JADE,220*flare);
        }
    }

    private static void crownLane(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double a=fx.angle, r=fx.size;
        Vec3d d=direction(a), side=direction(a+Math.PI*.5);
        boolean tell=fx.kind==CROWN_RIFT_TELL;
        double alpha=tell ? 135+44*Math.sin(t*Math.PI) : 222*Math.pow(1-t,.87);
        for (int s : new int[]{-1,1}) {
            Vec3d centre=p.add(side.scale(1.20*s));
            if (tell) {
                plate(b,centre.add(d.scale((r+.52)*.5)).addVector(0,.026,0),.55,(r-.52)*.5,a,0x842C2D,58+55*t);
                for (int k : new int[]{-1,1}) {
                    Vec3d rail=centre.add(side.scale(k*.55)).addVector(0,.034,0);
                    stroke(b,rail.add(d.scale(.52)),rail.add(d.scale(r)),.025,a,WARM,alpha);
                }
                for (double at=.78;at<r-.26;at+=.85)
                    chevron(b,centre.add(d.scale(at)).addVector(0,.048,0),a,.31,0xFFAA7D,alpha);
            } else {
                for (double at=.63;at<r;at+=.54) {
                    double sign=((int)(at/.54+s)&1)==0?1:-1;
                    Vec3d base=centre.add(d.scale(at)).addVector(0,.065,0);
                    Vec3d b0=base.add(side.scale(-.54)), b1=base.add(side.scale(.54));
                    Vec3d tip=base.add(side.scale(.16*sign)).add(d.scale(.24)).addVector(0,(.58+.52*Math.sin(at*2.7))*(1-t),0);
                    quad(b,b0,b1,tip,tip,JADE,alpha);
                    stroke(b,b0,tip,.028,a,MINT,alpha);
                    stroke(b,tip,base.add(d.scale(.52)),.020,a,VOID,alpha);
                }
            }
        }
    }

    private static void chevron(BufferBuilder b, Vec3d p, double a, double s, int color, double alpha) {
        Vec3d tip=p.add(direction(a).scale(s*.65)), heel=p.subtract(direction(a).scale(s*.55));
        Vec3d wing=direction(a+Math.PI*.5).scale(s);
        stroke(b,heel.add(wing),tip,.026,a,color,alpha);
        stroke(b,heel.subtract(wing),tip,.026,a,color,alpha);
    }

    private static void crownDash(BufferBuilder b,Vec3d p,Fx fx,double t) {
        double a=fx.angle,r=fx.size;
        Vec3d ahead=direction(a), side=direction(a+Math.PI*.5);
        if (fx.kind==CROWN_DASH_TELL) {
            double alpha=158+37*Math.sin(Math.PI*t);
            plate(b,p.add(ahead.scale((r+.18)*.5)).addVector(0,.025,0),.76,(r-.18)*.5,a,0x914837,62+t*48);
            for (double d=.32;d<r;d+=.67)
                chevron(b,p.add(ahead.scale(d)).addVector(0,.047,0),a,.47,0xFFD597,alpha);
            for (int s : new int[]{-1,1}) {
                Vec3d ghost=p.add(side.scale(s*(1.60+.7*t))).add(ahead.scale(.55+.8*t));
                apparition(b,ghost,new Fx(ECHO,ghost,(float)(-Math.toDegrees(a)),1.28F,0,1,fx.start), .22+t*.65);
                for (int i=0;i<4;i++) {
                    Vec3d cross=ghost.add(ahead.scale(.55+i*.66)).addVector(0,.04,0);
                    plate(b,cross,.29,.12,a,SHADE,116*(1-t));
                }
            }
        } else {
            for (int i=0;i<5;i++) {
                double lateral=(i-2)*.19;
                Vec3d origin=p.add(side.scale(lateral)).addVector(0,.27+i*.21,0);
                Vec3d tip=origin.add(ahead.scale(r));
                stroke(b,origin,tip,.033+.028*(1-t),a,i%2==0?MINT:JADE,204*(1-t));
            }
            fan(b,p.add(ahead.scale(r)),fx,t,.69,.8,JADE,MINT,11,false);
        }
    }

    private static void crownArc(BufferBuilder b,Vec3d p,Fx fx,double t) {
        double a=fx.angle, r=fx.size;
        if (fx.kind==CROWN_SAFE) {
            for (double d : new double[]{2.16,3.54,4.92,5.68}) {
                chevron(b,radial(p,a,d,.047),a,.28,MINT,164*(1-t*.58));
                plate(b,radial(p,a,d+.26,.035),.08,.12,a,JADE,160*(1-t*.58));
            }
            return;
        }
        double ar=Math.toRadians(37);
        boolean warn=fx.kind==CROWN_SEAL_TELL;
        for (int i=0;i<12;i++) {
            double lo=a-ar+2*ar*i/12, hi=a-ar+2*ar*(i+1)/12;
            if (warn) {
                band(b,p,lo,hi,1.28,r,.032,.032,0xAA5941,55+44*t);
                band(b,p,lo,hi,r-.060,r,.047,.047,0xFFC185,170);
                band(b,p,lo,hi,1.28,1.36,.051,.051,0xFFC185,120);
                if (i%2==0) stroke(b,radial(p,lo,1.30,.052),radial(p,hi,r,.052),.015,a,WARM,83+45*t);
            } else {
                double h=.20+1.11*Math.sin(Math.PI*t)*(1-i%3*.16);
                band(b,p,lo,hi,1.28,r,.055,h,JADE,164*Math.pow(1-t,1.2));
                Vec3d q=radial(p,(lo+hi)*.5,r-.15,h*.95);
                pixel(b,q,.08*(1-t),a,i%2==0?MINT:BONE,214*(1-t));
            }
        }
    }

    private static void crownOrbs(BufferBuilder b,Vec3d p,Fx fx,double t) {
        Vec3d p0=p.add(direction(fx.angle).scale(.76));
        for (int i=0;i<3;i++) {
            double a=fx.angle+(i-1)*.86+t*.62;
            Vec3d m=radial(p0,a,.74+t*.38,.44*Math.sin(Math.PI*t)+.21*i);
            pixel(b,m,.095+.035*Math.sin(Math.PI*t),a,BONE,220*(1-t*.6));
            ring(b,m,.32,.034,.03,a,6,.83,MINT,151*(1-t*.6));
        }
    }


    private static void seal(BufferBuilder b, Vec3d p, Fx fx, double t, boolean bolt) {
        double s = fx.size, y = .042, build = .82 + .18 * Math.min(1, t * 6);
        int secondary = bolt ? WARM : ROYAL, core = bolt ? BONE : JADE;
        double pulse = .67 + .33 * Math.sin(t * Math.PI * 2.5) * Math.sin(t * Math.PI * 2.5);
        double end = Math.min(1, (1 - t) * 13 + .24);
        ring(b, p, s * build, .045 + .06 * t, y, bolt ? Math.PI / 8 : 0,
                bolt ? 8 : 12, bolt ? .89 : .78, core, end * (130 + 70 * pulse));
        ring(b, p, s * .81, .024, y + .002, t * .5, 8, .51, secondary, 111 * pulse * end);
        for (int i = 0; i < 8; i++) {
            double a = i * TAU / 8;
            Vec3d n = radial(p, a, s * .91, y + .004), tooth = radial(p, a, s * .73, y + .004);
            stroke(b, n, tooth, .025 + .023 * t, a + Math.PI * .5, core, 175 * end);
            Vec3d m = radial(p, a + .2, s * .55, y + .005);
            plate(b, m, .043, .067 + .042 * t, a, secondary, 150 * pulse * end);
        }
        double center = (.16 + .14 * t) * s;
        ring(b, p, center, .032, y + .006, Math.PI / 4, 4, .99, core, 185 * end);
        if (bolt) {
            Vec3d m = p.addVector(0, .17 + .53 * t, 0);
            pixel(b, m, .08 + .08 * t, t, BONE, 132 * end);
            stroke(b, p.addVector(0, .06, 0), m, .021, 0, WARM, 130 * end);
        }
    }

    /** The cleave leaves a narrow vertical crescent, not the whirlwind's horizontal sweep. */
    private static void downcut(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double fade = Math.min(1, .32 + t * 7) * Math.pow(1 - t, 1.45);
        double reach = Math.min(3.42, fx.size * .73) + .12 * t;
        Vec3d front = direction(fx.angle), side = direction(fx.angle + Math.PI * .5);
        Vec3d center = p.addVector(0, .66, 0).add(side.scale(.43));
        double end = 1.75 + .47 * Math.min(1, t * 6);
        for (int i = 0; i < 13; i++) {
            double q0 = i / 13.0, q1 = (i + 1) / 13.0;
            double a0 = .31 + end * q0, a1 = .31 + end * q1;
            double w0 = .025 + .19 * Math.sin(Math.PI * q0);
            double w1 = .025 + .19 * Math.sin(Math.PI * q1);
            Vec3d v0 = front.scale(reach * Math.sin(a0)).add(UP.scale(1.40 * Math.cos(a0))).add(side.scale(-.20 * q0));
            Vec3d v1 = front.scale(reach * Math.sin(a1)).add(UP.scale(1.40 * Math.cos(a1))).add(side.scale(-.20 * q1));
            Vec3d x0 = center.add(v0), x1 = center.add(v1);
            quad(b, x0, x1, center.add(v1.scale(1 - w1)), center.add(v0.scale(1 - w0)), JADE, 128 * fade);
            // Give edge-on views a bright narrow core as well.
            stroke(b, x0, x1, .024, fx.angle, MINT, 205 * fade);
            if (i % 4 == 2) {
                Vec3d mote = x0.add(front.scale(.12 + .22 * t)).add(UP.scale(-.25 * t));
                pixel(b, mote, .032 + .024 * fade, fx.angle, MINT, 142 * fade);
            }
        }
    }

    private static void blade(BufferBuilder b, Vec3d p, Fx fx, double t, double half, boolean spin) {
        double s = fx.size, f = Math.sin(Math.PI * Math.pow(t, .7)) * Math.pow(1 - t, .55);
        double r = s * (.48 + .49 * Math.min(1, t * 3.6));
        double lead = Math.min(1, .32 + t * 2.3), sweep = spin ? Math.min(TAU, .95 + t * 14) : 2 * half * lead;
        // First cut and return cut shear different ways, and the clipped tip leaves a shallow fading ribbon.
        double side = spin || s < 5 ? 1 : -1;
        double a0 = fx.angle - side * half + (spin ? t * 2.5 : 0);
        int segments = spin ? 24 : 14;
        for (int i = 0; i < segments; i++) {
            double k0 = (double) i / segments, k1 = (i + 1.0) / segments;
            double a = a0 + side * k0 * sweep, z = a0 + side * k1 * sweep;
            double width = .045 + (spin ? .25 : .42) * Math.sin(Math.PI * (i + .5) / segments);
            double h = -.11 + .21 * Math.sin((i + .6) * Math.PI / segments) + t * .15;
            double outer = r + .02;
            double alpha = (90 + 115 * k1) * f;
            if (i % 6 != 5 || !spin)
                band(b, p, a, z, outer - width, outer, h, h + .045, spin ? ROYAL : JADE, alpha);
            band(b, p, a, z, outer, outer + .035, h + .046, h + .061, spin ? PALE : MINT, (alpha + 25) * f);
            if (i % 3 == 0) {
                Vec3d mote = radial(p, a, r + .04 + t * .28, h + (i % 2 == 0 ? .12 : -.13) * t);
                pixel(b, mote, .028 + .036 * f, a, spin ? PALE : JADE, 190 * f);
            }
        }
        if (spin) ring(b, p, r * 1.02, .036, -.86, fx.angle + t * 1.4, 18, .7, ROYAL, 104 * f);
    }

    private static void beamCharge(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double s = Math.min(1.05, fx.size), f = Math.min(1, (1 - t) * 4);
        Vec3d center = p.addVector(0, .015, 0);
        double a = fx.angle;
        orbit(b, center, fx, t, s * .9, ROYAL, JADE, 8);
        Vec3d direction = direction(a), right = direction(a + Math.PI * .5);
        for (int i = 0; i < 8; i++) {
            double angle = i * TAU / 8 + t * .92;
            double r = (.43 + .19 * t) * s;
            Vec3d pos = center.add(right.scale(Math.cos(angle) * r)).add(UP.scale(Math.sin(angle) * r));
            Vec3d q = pos.add(direction.scale(.13));
            pixel(b, q, (.046 + .031 * t) * s, angle, i % 2 == 0 ? MINT : ROYAL, 199 * f);
            if (i % 2 == 0) stroke(b, pos, center, .012 * s, angle, JADE, 73 * f);
        }
        // Locked direction is traced by a series of small copper-green brackets, not a second beam.
        for (int i = 0; i < 10; i++) {
            double dist = fx.size * (i + 1.0) / 11.0;
            Vec3d m = center.add(direction.scale(dist));
            double r = .1 + .21 * t;
            for (int side : new int[]{-1, 1}) {
                Vec3d corner = m.add(right.scale(r * side));
                stroke(b, corner.addVector(0, -.09, 0), corner.addVector(0, .09, 0),
                        .014, a, i % 3 == 0 ? ROYAL : JADE, 138 * f);
            }
        }
    }

    private static void beam(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double f = Math.pow(1 - t, 1.05), reach = fx.size * Math.min(1, .55 + t * 5.2);
        Vec3d forward = direction(fx.angle), right = direction(fx.angle + Math.PI * .5);
        int n = Math.min(26, Math.max(2, (int) Math.ceil(reach * .88)));
        for (int i = 0; i < n; i++) {
            double d0 = reach * i / n, d1 = reach * (i + 1) / n;
            double shape = 1 - .34 * (double) i / n;
            double wave = Math.sin(i * 1.79 + fx.seedy) * .045 * f;
            Vec3d a = p.add(forward.scale(d0)).add(right.scale(wave));
            Vec3d z = p.add(forward.scale(d1)).add(right.scale(-wave));
            double radius = (.07 + .22 * f) * shape;
            quad(b, a.subtract(right.scale(radius)), z.subtract(right.scale(radius)),
                    z.add(right.scale(radius)), a.add(right.scale(radius)), MINT, 200 * f);
            quad(b, a.subtract(UP.scale(radius)), z.subtract(UP.scale(radius)),
                    z.add(UP.scale(radius)), a.add(UP.scale(radius)), i % 4 == 0 ? PALE : JADE, 164 * f);
            double width = .64 * shape + .2 * t;
            if (i % 3 != 2) {
                for (int s : new int[]{-1, 1}) {
                    Vec3d c = a.add(right.scale(s * width)).addVector(0, i % 2 == 0 ? .10 : -.14, 0);
                    Vec3d d = z.add(right.scale(s * (width - .12))).addVector(0, i % 2 == 0 ? -.14 : .10, 0);
                    stroke(b, c, d, .05 + .03 * f, fx.angle, s > 0 ? ROYAL : JADE, 133 * f);
                }
            }
            if (i % 3 == 1) {
                Vec3d spark = z.addVector(0, Math.sin(i * 4.0) * (.36 + t), 0);
                pixel(b, spark, .07 + .04 * f, i + t, JADE, 188 * f);
            }
        }
    }

    private static void bolt(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double f = 1 - t, height = fx.size > 2.5 ? fx.size : 9.0;
        Vec3d a = p.addVector(0, .045, 0);
        for (int i = 1; i <= 10; i++) {
            double frac = i * .1, jitter = i == 10 ? 0 : .18 + .57 * frac;
            double angle = fx.seedy + i * 2.2;
            Vec3d z = radial(p, angle, jitter, height * frac);
            stroke(b, a, z, .045 + .105 * f, angle, JADE, 188 * f);
            stroke(b, a, z, .025 + .029 * f, angle + .2, BONE, 225 * f);
            if (i % 3 == 2) {
                Vec3d side = radial(z, angle + 1.15, .55 + i * .05, -.21);
                stroke(b, z, side, .032, angle + .35, WARM, 146 * f);
                pixel(b, side, .05, angle, BONE, 157 * f);
            }
            a = z;
        }
        wave(b, p, fx, t, 2.05, .082, WARM, BONE, 9, 150);
        fan(b, p, fx, t, 1.48, .78, BONE, JADE, 11, false);
    }

    private static void collapse(BufferBuilder b, Vec3d p, Fx fx, double t, boolean entry) {
        double scale = fx.size, q = entry ? 1 - t : t, f = Math.pow(1 - t, .68);
        double width = .25 + .95 * (1 - q);
        for (int i = 0; i < 12; i++) {
            double a = fx.angle + i * TAU / 12 + q * (entry ? -.6 : .88);
            double y = .18 + (i % 4) * .37 + q * .83;
            Vec3d m = radial(p, a, width * scale, y * scale);
            double len = (.2 + (i % 3) * .10) * scale * f;
            stroke(b, m, radial(m, a + .25, len * .24, len), .05 * scale, a, i % 4 == 0 ? ROYAL : VOID, 178 * f);
            pixel(b, m, .048 * scale, a, i % 2 == 0 ? ROYAL : JADE, 165 * f);
        }
        ring(b, p, width * .88 * scale, .052, .045, fx.angle - q, 8, .77, entry ? JADE : ROYAL, 167 * f);
    }

    private static void summon(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double s = fx.size, f = Math.pow(1 - t, .9), rise = Math.min(t * 3.1, 1);
        for (int i = 0; i < 4; i++) {
            double a = fx.angle + i * TAU / 4 + .3;
            Vec3d foot = radial(p, a, .65 * s, .07), joint = radial(foot, a + .47, .2 * s, .27 * s * rise),
                    top = radial(joint, a + Math.PI, .31 * s, (.31 + .3 * t) * s * rise);
            stroke(b, foot, joint, .073 * s * f, a, WARM, 174 * f);
            stroke(b, joint, top, .056 * s * f, a, BONE, 190 * f);
            pixel(b, top, .08 * s, a + t, BONE, 148 * f);
        }
        ring(b, p, (.42 + .52 * rise) * s, .053, .055, fx.angle - t, 8, .82, JADE, 205 * f);
        fan(b, p, fx, t, .82 * s, 1.25, JADE, BONE, 10, true);
    }

    private static void ritual(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double s = fx.size, f = Math.min(1, (1 - t) * 4), inner = (.8 + .17 * Math.sin(t * TAU)) * s;
        ring(b, p, s, .068, .048, fx.angle, 8, .94, ROYAL, 205 * f);
        ring(b, p, inner, .030, .056, fx.angle + t, 12, .53, JADE, 176 * f);
        ring(b, p, .8 * s, .025, .24 + (t % .33) * .7, fx.angle - t, 8, .72, ROYAL, 92 * f);
        for (int i = 0; i < 8; i++) {
            double a = fx.angle + i * TAU / 8;
            double h = .46 + Math.min(t * 1.7, 1) * (.46 + (i % 2) * .83);
            Vec3d foot = radial(p, a, s * .94, .08);
            Vec3d top = radial(p, a, s * (.91 - .13 * t), h);
            stroke(b, foot, top, .029, a, SHADE, 125 * f);
            pixel(b, top, .06, a + t, i % 2 == 0 ? ROYAL : JADE, 193 * f);
            Vec3d rune = radial(p, a + .1, s * .89, h * .65);
            pixel(b, rune, .044, a, PALE, 146 * f);
        }
    }

    private static void ward(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double s = fx.size, f = Math.sin(Math.PI * Math.pow(t, .5)), a = fx.angle;
        Vec3d right = direction(a + Math.PI * .5), front = direction(a);
        for (int i = 0; i < 8; i++) {
            double aa = i * TAU / 8, zz = (i + 1) * TAU / 8;
            Vec3d x = p.add(right.scale(Math.sin(aa) * s)).add(UP.scale(Math.cos(aa) * s));
            Vec3d y = p.add(right.scale(Math.sin(zz) * s)).add(UP.scale(Math.cos(zz) * s));
            stroke(b, x, y, .06 * s * f, a, i % 2 == 0 ? ROYAL : JADE, 207 * f);
            Vec3d dent = p.add(right.scale(Math.sin(aa) * s * .72)).add(UP.scale(Math.cos(aa) * s * .72));
            stroke(b, x, dent.add(front.scale(.05 + .32 * t)), .026 * s, a, PALE, 151 * f);
        }
    }

    private static void apparition(BufferBuilder b, Vec3d p, Fx fx, double t) {
        double f = (1 - t) * .90, s = fx.size, a = fx.angle;
        Vec3d r = direction(a + Math.PI * .5), front = direction(a);
        Vec3d chest = p.addVector(0, 1.06 * s, 0), top = p.addVector(0, 1.76 * s, 0);
        quad(b, chest.subtract(r.scale(.34 * s)), chest.add(r.scale(.34 * s)), top.add(r.scale(.23 * s)),
                top.subtract(r.scale(.23 * s)), SHADE, 133 * f);
        for (int i = 0; i < 5; i++) {
            double off = (i - 2) * .13 * s;
            Vec3d shoulder = chest.add(r.scale(off)), end = p.add(r.scale(off * 1.25)).addVector(0, (.24 + .12 * (i % 3)) * s, 0);
            quad(b, shoulder.subtract(r.scale(.052 * s)), shoulder.add(r.scale(.052 * s)), end.add(r.scale(.037 * s)),
                    end.subtract(r.scale(.037 * s)), i % 2 == 0 ? DEEP : SHADE, 148 * f);
        }
        for (int side : new int[]{-1, 1}) {
            Vec3d eye = p.addVector(0, 1.58 * s, 0).add(r.scale(side * .10 * s)).add(front.scale(.035));
            pixel(b, eye, .052 * s, a, MINT, 151 * f);
        }
    }

    private static void orbit(BufferBuilder b, Vec3d p, Fx fx, double t, double s, int low, int high, int n) {
        double f = Math.min(1, (1 - t) * 4);
        for (int i = 0; i < n; i++) {
            double a = fx.angle + i * TAU / n + t * 1.5, r = (.31 + (1 - t) * .46) * s;
            Vec3d v = radial(p, a, r, (.06 + Math.sin(a * 2.4 + fx.seedy) * .32) * s);
            pixel(b, v, (.042 + (i % 3) * .015) * s, a, i % 3 == 0 ? high : low, 167 * f);
        }
        pixel(b, p, (.09 + .08 * t) * s, t * 2, high, 176 * f);
    }

    private static void wave(BufferBuilder b, Vec3d p, Fx fx, double t, double reach, double width, int outside,
                             int inside, int segments, double alpha) {
        double f = Math.pow(1 - t, .85), r = .1 + (reach - .1) * (1 - (1 - t) * (1 - t));
        double y = .049 + .15 * Math.sin(Math.PI * t);
        ring(b, p, r, width + .13 * f, y, fx.angle, segments, .75, outside, alpha * f);
        ring(b, p, r * .93, width * .43, .047, fx.angle + .15, segments, .57, inside, alpha * .7 * f);
    }

    private static void fan(BufferBuilder b, Vec3d p, Fx fx, double t, double reach, double rise, int primary, int accent,
                            int n, boolean tall) {
        double e = 1 - (1 - t) * (1 - t), f = Math.pow(1 - t, .92);
        for (int i = 0; i < n; i++) {
            double a = i * 2.39996323 + fx.seedy, r = reach * e * (.43 + .56 * unit(fx.seed, i));
            double h = tall ? t * (2 - t) * (.22 + rise * unit(fx.seed, i + n)) :
                    Math.sin(Math.PI * t) * (.06 + rise * unit(fx.seed, i + n));
            Vec3d m = radial(p, a + t * .26, r, h + .06);
            double s = (.04 + .075 * unit(fx.seed ^ 55, i)) * (.45 + f);
            if (i % 4 == 1) s *= 1.3;
            pixel(b, m, s, a + t, i % 3 == 0 ? accent : primary, 200 * f);
            if (i % 3 == 0) {
                Vec3d trail = radial(m, a, -s * (2.1 + t), -s * (tall ? 2 : .8));
                stroke(b, trail, m, s * .35, a, primary, 128 * f);
            }
        }
    }

    private static void ring(BufferBuilder b, Vec3d center, double radius, double width, double y,
                             double start, int count, double fill, int color, double alpha) {
        if (radius < .015 || alpha < 1) return;
        for (int i = 0; i < count; i++) {
            double a = start + i * TAU / count, z = a + TAU / count * fill;
            band(b, center, a, z, Math.max(0, radius - width), radius, y, y, color, alpha);
        }
    }

    private static void band(BufferBuilder b, Vec3d center, double a, double z, double inner, double outer,
                             double y0, double y1, int color, double alpha) {
        quad(b, radial(center, a, inner, y0), radial(center, z, inner, y0),
                radial(center, z, outer, y1), radial(center, a, outer, y1), color, alpha);
    }

    private static void plate(BufferBuilder b, Vec3d p, double width, double length,
                              double angle, int color, double alpha) {
        Vec3d span = direction(angle).scale(length), side = direction(angle + Math.PI * .5).scale(width);
        quad(b, p.subtract(span).subtract(side), p.add(span).subtract(side), p.add(span).add(side),
                p.subtract(span).add(side), color, alpha);
    }

    /** Three facets with a square crown; deliberately voxel-like instead of texture-mapped sprites. */
    private static void pixel(BufferBuilder b, Vec3d p, double s, double angle, int color, double alpha) {
        if (s < .009 || alpha < 1) return;
        Vec3d r = direction(angle).scale(s), d = direction(angle + Math.PI * .5).scale(s);
        Vec3d p0 = p.subtract(r).subtract(d).addVector(0, -s, 0), p1 = p.add(r).subtract(d).addVector(0, -s, 0);
        Vec3d p2 = p.add(r).add(d).addVector(0, -s, 0), p3 = p.subtract(r).add(d).addVector(0, -s, 0);
        Vec3d q0 = p0.addVector(0, 2 * s, 0), q1 = p1.addVector(0, 2 * s, 0);
        Vec3d q2 = p2.addVector(0, 2 * s, 0), q3 = p3.addVector(0, 2 * s, 0);
        quad(b, q0, q1, q2, q3, color, alpha);
        quad(b, p0, p1, q1, q0, dim(color, .66), alpha);
        quad(b, p2, p3, q3, q2, dim(color, .66), alpha);
        quad(b, p1, p2, q2, q1, dim(color, .81), alpha);
        quad(b, p3, p0, q0, q3, dim(color, .81), alpha);
    }

    private static void stroke(BufferBuilder b, Vec3d a, Vec3d z, double width, double angle, int color, double alpha) {
        if (width < .006 || alpha < 1) return;
        Vec3d axis = z.subtract(a);
        if (axis.lengthSquared() < 1.0e-7) return;
        Vec3d side = axis.crossProduct(UP);
        if (side.lengthSquared() < .00004) side = direction(angle + Math.PI * .5);
        side = side.normalize();
        Vec3d normal = axis.crossProduct(side).normalize();
        Vec3d u = side.scale(width), w = normal.scale(width);
        quad(b, a.subtract(u), z.subtract(u), z.add(u), a.add(u), color, alpha);
        quad(b, a.subtract(w), z.subtract(w), z.add(w), a.add(w), dim(color, .82), alpha);
    }

    private static Vec3d radial(Vec3d p, double angle, double radius, double dy) {
        return p.addVector(Math.sin(angle) * radius, dy, Math.cos(angle) * radius);
    }
    private static Vec3d direction(double angle) { return new Vec3d(Math.sin(angle), 0, Math.cos(angle)); }
    private static int dim(int color, double factor) {
        return (int)((color >> 16 & 255) * factor) << 16 | (int)((color >> 8 & 255) * factor) << 8
                | (int)((color & 255) * factor);
    }
    private static void quad(BufferBuilder b, Vec3d a, Vec3d c, Vec3d d, Vec3d e, int color, double alpha) {
        int f = (int) Math.min(255, alpha);
        if (f < 1) return;
        int r = color >> 16 & 255, g = color >> 8 & 255, z = color & 255;
        b.pos(a.x, a.y, a.z).color(r, g, z, f).endVertex();
        b.pos(c.x, c.y, c.z).color(r, g, z, f).endVertex();
        b.pos(d.x, d.y, d.z).color(r, g, z, f).endVertex();
        b.pos(e.x, e.y, e.z).color(r, g, z, f).endVertex();
    }
    private static double unit(long seed, int index) {
        long a = seed + index * 0x9E3779B97F4A7C15L;
        a = (a ^ (a >>> 30)) * 0xBF58476D1CE4E5B9L;
        a = (a ^ (a >>> 27)) * 0x94D049BB133111EBL;
        return ((a ^ (a >>> 31)) >>> 11) * 0x1.0p-53;
    }

    private static final class Fx {
        final int kind, life;
        final Vec3d at;
        final double angle, size, seedy;
        final long start, seed;
        Fx(int kind, Vec3d at, float yaw, float size, long start, int life, long seed) {
            this.kind = kind; this.at = at; this.angle = Math.toRadians(-yaw);
            this.size = size; this.start = start; this.life = life; this.seed = seed;
            this.seedy = unit(seed, 0) * TAU;
        }
    }
}
