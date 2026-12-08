package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.init.MobEffects;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import studio.osx2.necrocraft.InfectedSwamp;
import studio.osx2.necrocraft.NecroCraft;

/**
 * Green light of the swamp lanterns. Vanilla light levels cannot be coloured, so every lantern tints the surfaces it can see
 * (the surface is multiplied by a green factor, which keeps the texture) and adds a soft haze in the air. The surface
 * mesh of a lantern is computed once in a while; per frame only the flicker and the fade change.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SwampLanternLight {
    private static final ResourceLocation LANTERN = new ResourceLocation(NecroCraft.ID, "plague_lantern");
    private static final int SCAN_RADIUS = 20;
    private static final float LIGHT_RADIUS = 7.5F;
    private static final int MAX_DRAWN = 6;
    private static final int REFRESH = 120;
    private static final int GRID = 2;
    private static final int MAX_FACES = 150;
    private static final float HALO_RADIUS = 2.6F;
    private static final int HALO_SEGMENTS = 18;
    private static final Map<BlockPos, Light> LAMPS = new HashMap<>();
    private static final List<Light> NEAREST = new ArrayList<>();
    private static WorldClient world;
    private static BlockPos scanOrigin;
    private static int scanX;
    private static int ticks;

    private SwampLanternLight() {}

    private static void forgetAll() {
        for (Light light : LAMPS.values()) light.release();
        LAMPS.clear();
        NEAREST.clear();
        scanOrigin = null;
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != world) {
            forgetAll();
            world = mc.world;
        }
        Entity camera = mc.getRenderViewEntity();
        if (world == null || camera == null || world.provider.getDimension() != 0 || mc.isGamePaused()) return;
        BlockPos eye = new BlockPos(camera.posX, camera.posY + camera.getEyeHeight(), camera.posZ);
        if (!SwampFog.hasSwampAir()) {
            if (!LAMPS.isEmpty()) forgetAll();
            return;
        }

        Block lantern = Block.REGISTRY.getObject(LANTERN);
        LAMPS.values().removeIf(light -> {
            boolean gone = light.pos.distanceSq(eye) > 30 * 30 || !world.isBlockLoaded(light.pos, false)
                    || world.getBlockState(light.pos).getBlock() != lantern;
            if (gone) light.release();
            return gone;
        });
        // Spread the loaded-block scan across ticks, including on first entry into the swamp.
        if (scanOrigin == null || scanX > SCAN_RADIUS || scanOrigin.distanceSq(eye) > 100) {
            scanOrigin = eye;
            scanX = -SCAN_RADIUS;
        }
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
        for (int slices = 0; slices < 3 && scanX <= SCAN_RADIUS; slices++, scanX++) {
            int x = scanOrigin.getX() + scanX;
            for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                int z = scanOrigin.getZ() + dz;
                if (!world.isBlockLoaded(sample.setPos(x, eye.getY(), z), false)) continue;
                for (int y = Math.max(0, scanOrigin.getY() - 12); y <= Math.min(255, scanOrigin.getY() + 12); y++) {
                    sample.setPos(x, y, z);
                    if (world.getBlockState(sample).getBlock() == lantern && !LAMPS.containsKey(sample)
                            && world.getBiome(sample) instanceof InfectedSwamp) {
                        BlockPos source = sample.toImmutable();
                        LAMPS.put(source, new Light(source));
                    }
                }
            }
        }
        NEAREST.clear();
        NEAREST.addAll(LAMPS.values());
        NEAREST.sort(Comparator.comparingDouble(light -> light.pos.distanceSq(eye)));
        if (NEAREST.size() > MAX_DRAWN) NEAREST.subList(MAX_DRAWN, NEAREST.size()).clear();
        ticks++;
        for (Light light : LAMPS.values()) {
            light.before = light.level;
            light.level += MathHelper.clamp((NEAREST.contains(light) ? 1F : 0F) - light.level, -.07F, .07F);
        }
        // Rebuild at most one lantern's surfaces per tick: first the nearest without any, then the oldest.
        Light stale = null;
        for (Light light : NEAREST) {
            if (light.verts == null && ticks - light.updated > 2) {
                stale = light;
                break;
            }
            if (ticks - light.updated >= REFRESH && (stale == null || light.updated < stale.updated)) stale = light;
        }
        if (stale != null) stale.rebuild();
    }

    private static List<float[]> collectFaces(BlockPos source) {
        List<float[]> faces = new ArrayList<>();
        Vec3d origin = new Vec3d(source).addVector(.5, .50, .5);
        int reach = MathHelper.ceil(LIGHT_RADIUS);
        BlockPos extent = new BlockPos(reach, reach, reach);
        for (BlockPos.MutableBlockPos pos : BlockPos.getAllInBoxMutable(source.subtract(extent), source.add(extent))) {
            if (pos.distanceSq(source) > LIGHT_RADIUS * LIGHT_RADIUS || !world.isBlockLoaded(pos, false)) continue;
            IBlockState state = world.getBlockState(pos);
            if (!state.isFullCube() || !state.isOpaqueCube()) continue;
            Vec3d blockCenter = new Vec3d(pos).addVector(.5, .5, .5);
            for (EnumFacing side : EnumFacing.values()) {
                Vec3d normal = new Vec3d(side.getDirectionVec());
                Vec3d center = blockCenter.add(normal.scale(.503));
                if (center.squareDistanceTo(origin) >= LIGHT_RADIUS * LIGHT_RADIUS
                        || origin.subtract(center).dotProduct(normal) <= 0
                        || world.getBlockState(pos.offset(side)).isOpaqueCube()
                        || world.rayTraceBlocks(origin, center, false, true, false) != null) continue;
                faces.add(new float[] {(float) center.x, (float) center.y, (float) center.z, side.ordinal()});
            }
        }
        return faces;
    }

    /**
     * Surfaces of one lantern as plain vertex data (x, y, z relative to the lantern, then the light strength). Each face
     * is cut into a small grid so the falloff stays round; the nearest faces come first and their number is capped.
     */
    private static float[] build(BlockPos source, List<float[]> faces) {
        Vec3d origin = new Vec3d(source).addVector(.5, .50, .5);
        faces.sort(Comparator.comparingDouble(face -> sq(face[0] - origin.x, face[1] - origin.y, face[2] - origin.z)));
        if (faces.size() > MAX_FACES) faces.subList(MAX_FACES, faces.size()).clear();
        float[] out = new float[faces.size() * GRID * GRID * 16];
        int n = 0;
        for (float[] face : faces) {
            EnumFacing side = EnumFacing.values()[(int) face[3]];
            boolean x = side.getAxis() == EnumFacing.Axis.X, y = side.getAxis() == EnumFacing.Axis.Y;
            for (int i = 0; i < GRID; i++) for (int j = 0; j < GRID; j++) {
                for (int corner = 0; corner < 4; corner++) {
                    // a and b run across the face in -.5..+.5; X faces span z and y, Y faces x and z, Z faces x and y.
                    float a = (i + (corner == 1 || corner == 2 ? 1 : 0)) / (float) GRID - .5F;
                    float b = (j + (corner >= 2 ? 1 : 0)) / (float) GRID - .5F;
                    double px = face[0] + (x ? 0 : a), py = face[1] + (y ? 0 : b), pz = face[2] + (x ? a : y ? b : 0);
                    float fall = MathHelper.clamp(1 - (float) Math.sqrt(sq(px - origin.x, py - origin.y, pz - origin.z)) / LIGHT_RADIUS, 0, 1);
                    out[n++] = (float) (px - origin.x);
                    out[n++] = (float) (py - origin.y);
                    out[n++] = (float) (pz - origin.z);
                    out[n++] = fall * fall * (3 - 2 * fall);
                }
            }
        }
        return out;
    }

    private static double sq(double x, double y, double z) { return x * x + y * y + z * z; }

    @SubscribeEvent public static void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity camera = mc.getRenderViewEntity();
        if (world == null || mc.world != world || camera == null || LAMPS.isEmpty()
                || mc.player == null || mc.player.isPotionActive(MobEffects.BLINDNESS)) return;
        float partial = event.getPartialTicks();
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partial;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partial;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partial;
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            // The swamp fog covers the terrain, while lantern light stays visible through it.
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            // Surfaces: result = surface * (1 + tint). Green light changes the colour of the texture instead of
            // painting a flat veil over it, so dark wood stays wood and only warms up near the lantern.
            GL11.glBlendFunc(GL11.GL_DST_COLOR, GL11.GL_ONE);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (Light light : LAMPS.values()) {
                float level = light.before + (light.level - light.before) * partial;
                if (level <= .01F || light.verts == null) continue;
                float power = level * level * flicker(light, partial);
                double dx = light.pos.getX() + .5 - x, dy = light.pos.getY() + .5 - y, dz = light.pos.getZ() + .5 - z;
                float[] v = light.verts;
                for (int i = 0; i < v.length; i += 4) {
                    float s = v[i + 3] * power;
                    buffer.pos(dx + v[i], dy + v[i + 1], dz + v[i + 2])
                            .color(.06F * s, .70F * s, .18F * s, 1F).endVertex();
                }
            }
            tess.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static float flicker(Light light, float partial) {
        double phase = (ticks + partial) * .21 + light.pos.getX() * .8 + light.pos.getZ() * .4;
        return .92F + .045F * (float) Math.sin(phase) + .03F * (float) Math.sin(phase * 2.7 + 1);
    }

    /** A soft sphere of green haze around the lantern: rings turned towards the viewer, smooth from core to rim. */
    private static void halo(double dx, double dy, double dz, float opacity) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < .6) return;
        double fx = dx / length, fy = dy / length, fz = dz / length;
        double rx = fz, rz = -fx;
        double rl = Math.sqrt(rx * rx + rz * rz);
        if (rl < 1e-4) { rx = 1; rz = 0; rl = 1; }
        rx /= rl; rz /= rl;
        double ux = fy * rz, uy = fz * rx - fx * rz, uz = -fy * rx;
        // Hide the haze as the viewer comes close, so it never covers the screen.
        float near = MathHelper.clamp((float) (length - .6) / 1.8F, 0, 1);
        float[] radius = {0, .35F, .7F, 1F};
        float[] alpha = {1F, .55F, .16F, 0F};
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        for (int ring = 0; ring < radius.length - 1; ring++) {
            buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i <= HALO_SEGMENTS; i++) {
                double angle = i * Math.PI * 2 / HALO_SEGMENTS, c = Math.cos(angle), s = Math.sin(angle);
                for (int edge = 0; edge < 2; edge++) {
                    double r = radius[ring + edge] * HALO_RADIUS;
                    buffer.pos(dx + (rx * c + ux * s) * r, dy + (uy * s) * r, dz + (rz * c + uz * s) * r)
                            .color(.22F, .95F, .38F, alpha[ring + edge] * opacity * near).endVertex();
                }
            }
            tess.draw();
        }
    }

    private static final class Light {
        final BlockPos pos;
        float[] verts;
        int updated;
        float level, before;

        Light(BlockPos pos) { this.pos = pos; }

        void rebuild() {
            verts = build(pos, collectFaces(pos));
            updated = ticks;
        }

        void release() {
            verts = null;
        }
    }
}
