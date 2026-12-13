package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;

/**
 * The goblin king's stomp, drawn by hand: a dark ring of shaken earth running out over the ground, clods of that same earth
 * thrown up and falling back, and a sway of the view for whoever stands near, strong enough to feel the ground go.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class KingQuakeEffects {
    private static final float RING_SECONDS = .55F, RADIUS = 7.5F, SHAKE_SECONDS = 1.4F, REACH = 12;
    private static final Random RANDOM = new Random();

    private static final class Quake {
        final double x, y, z;
        final long born = System.nanoTime();
        final float r, g, b;
        final List<double[]> clods = new ArrayList<>();

        Quake(double x, double y, double z, int rgb) {
            this.x = x;
            this.y = y;
            this.z = z;
            r = (rgb >> 16 & 255) / 255F * .6F;
            g = (rgb >> 8 & 255) / 255F * .6F;
            b = (rgb & 255) / 255F * .6F;
            // {x, y, z, vx, vy, vz, size}: thrown out of the ring as it passes.
            for (int i = 0; i < 26; i++) {
                double a = RANDOM.nextDouble() * Math.PI * 2, d = 1.2 + RANDOM.nextDouble() * 5.5, up = .18 + RANDOM.nextDouble() * .2;
                clods.add(new double[]{x + Math.cos(a) * d, y + .05, z + Math.sin(a) * d, Math.cos(a) * .05, up, Math.sin(a) * .05,
                        .08 + RANDOM.nextDouble() * .12, d / RADIUS * RING_SECONDS});
            }
        }

        float age() { return (System.nanoTime() - born) * 1e-9F; }
    }

    private static final List<Quake> QUAKES = new ArrayList<>();

    private KingQuakeEffects() {}

    /** Called from the king's status update on this client. */
    public static void quake(Entity king) {
        BlockPos under = new BlockPos(king.posX, king.posY - .5, king.posZ);
        IBlockState ground = king.world.getBlockState(under);
        MapColor colour = ground.getMapColor(king.world, under);
        QUAKES.add(new Quake(king.posX, king.posY + .03, king.posZ, colour == MapColor.AIR ? 0x6b5236 : colour.colorValue));
    }

    @SubscribeEvent
    public static void draw(RenderWorldLastEvent event) {
        if (QUAKES.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity();
        if (view == null) return;
        float partial = event.getPartialTicks();
        double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * partial, cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * partial,
                cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partial;
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.depthMask(false);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        for (Iterator<Quake> it = QUAKES.iterator(); it.hasNext(); ) {
            Quake q = it.next();
            float age = q.age();
            if (age > 2.2F) {
                it.remove();
                continue;
            }
            // The ring: a band of darkened earth running outwards and fading.
            float t = Math.min(1, age / RING_SECONDS), outer = .6F + (RADIUS - .6F) * (1 - (1 - t) * (1 - t)), inner = Math.max(0, outer - 1.4F - t);
            float fade = Math.max(0, 1 - age / 1.1F);
            buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i <= 48; i++) {
                double a = i * Math.PI * 2 / 48, wob = 1 + .06 * Math.sin(i * 2.3 + age * 9);
                buffer.pos(q.x - cx + Math.cos(a) * outer * wob, q.y - cy, q.z - cz + Math.sin(a) * outer * wob).color(q.r, q.g, q.b, 0F).endVertex();
                buffer.pos(q.x - cx + Math.cos(a) * inner, q.y - cy, q.z - cz + Math.sin(a) * inner).color(q.r * .7F, q.g * .7F, q.b * .7F, .62F * fade).endVertex();
            }
            tess.draw();
            // Cracks: dark spokes from the foot.
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < 9; i++) {
                double a = i * 2.39 + q.x, len = Math.min(outer, 2 + (i * 37 % 5)), w = .09;
                double dx = Math.cos(a), dz = Math.sin(a);
                double px = -dz * w, pz = dx * w;
                buffer.pos(q.x - cx + px * 2, q.y - cy + .01, q.z - cz + pz * 2).color(.08F, .06F, .05F, .7F * fade).endVertex();
                buffer.pos(q.x - cx - px * 2, q.y - cy + .01, q.z - cz - pz * 2).color(.08F, .06F, .05F, .7F * fade).endVertex();
                buffer.pos(q.x - cx + dx * len - px, q.y - cy + .01, q.z - cz + dz * len - pz).color(.08F, .06F, .05F, 0F).endVertex();
                buffer.pos(q.x - cx + dx * len + px, q.y - cy + .01, q.z - cz + dz * len + pz).color(.08F, .06F, .05F, 0F).endVertex();
            }
            tess.draw();
            // Clods: little cubes of the ground, thrown up as the ring reaches them.
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (double[] c : q.clods) {
                float since = age - (float) c[7];
                if (since < 0 || since > 1.1F) continue;
                double ticks = since * 20, x = c[0] + c[3] * ticks, z = c[2] + c[5] * ticks, y = c[1] + c[4] * ticks - .02 * ticks * ticks;
                if (y < q.y) continue;
                cube(buffer, x - cx, y - cy, z - cz, c[6], q.r * 1.2F, q.g * 1.2F, q.b * 1.2F, Math.min(1F, 1.6F - since * 1.4F));
            }
            tess.draw();
        }
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static void cube(BufferBuilder b, double x, double y, double z, double s, float r, float g, float bl, float a) {
        double[][] f = {{-1, 1, -1, 1, 1, -1, 1, 1, 1, -1, 1, 1}, {-1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1},
                {-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1}, {-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1},
                {1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1}};
        float[] shade = {1F, .7F, .7F, .82F, .82F};
        for (int i = 0; i < f.length; i++)
            for (int k = 0; k < 4; k++)
                b.pos(x + f[i][k * 3] * s, y + f[i][k * 3 + 1] * s, z + f[i][k * 3 + 2] * s).color(r * shade[i], g * shade[i], bl * shade[i], a).endVertex();
    }

    /** The view sways hard and rolls for whoever stands near: the ground goes out from under the feet. */
    @SubscribeEvent
    public static void camera(EntityViewRenderEvent.CameraSetup event) {
        Entity viewer = event.getEntity();
        if (viewer == null || QUAKES.isEmpty()) return;
        float pitch = 0, roll = 0, yaw = 0;
        for (Quake q : QUAKES) {
            float age = q.age();
            if (age > SHAKE_SECONDS) continue;
            double d = Math.sqrt(viewer.getDistanceSq(q.x, q.y, q.z));
            if (d > REACH) continue;
            float force = (1 - age / SHAKE_SECONDS) * (float) (1 - d / REACH);
            force *= force;
            pitch += Math.sin(age * 38) * 3.2F * force;
            yaw += Math.sin(age * 27 + 1) * 2.0F * force;
            // The slow lean that comes after the jolt, as if the balance were lost.
            roll += (Math.sin(age * 31) * 2.4F + Math.sin(age * 5.5F) * 7F) * force;
        }
        event.setPitch(event.getPitch() + pitch);
        event.setYaw(event.getYaw() + yaw);
        event.setRoll(event.getRoll() + roll);
    }
}
