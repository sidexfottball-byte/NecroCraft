package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityLairPortal;
import studio.osx2.necrocraft.LairPortalKind;

import javax.annotation.Nullable;

@SideOnly(Side.CLIENT)
final class LairPortalRenderer extends Render<EntityLairPortal> {
    private static final int SEGMENTS = 72;
    private static final double TURN = Math.PI * 2;
    private static final Rift CRIMSON = new Rift(0x2e0916, 0x8a1329, 0xff4033, 0xffb18d, 6, .13, 1.7, 6);
    private static final Rift PLAGUE = new Rift(0x172809, 0x526b0e, 0x92d032, 0xd9fb8b, 5, .10, -.8, 10);
    private static final Rift VOID = new Rift(0x170d2c, 0x422272, 0x9952db, 0xe6bcff, 4, .18, 1.1, 4);
    private static final Rift ABYSS = new Rift(0x252933, 0x626d81, 0xc6d7f4, 0xffffff, 8, .07, -.6, 8);

    LairPortalRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(EntityLairPortal portal, double x, double y, double z, float yaw, float partialTicks) {
        double time = (portal.ticksExisted + partialTicks) / 20.0;
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);
        try {
            GlStateManager.translate(x, y + EntityLairPortal.HEIGHT / 2.0, z);
            GlStateManager.rotate(-yaw, 0, 1, 0);
            GlStateManager.scale(1.02, 1.51, 1);
            LairPortalKind kind = portal.kind();
            if (kind == LairPortalKind.STANDARD) {
                halo(1.12, 1.01, time, 0x6d50cb, 0x353287, 68);
                disk(time);
                halo(1.005, .948, time, 0x8271fa, 0x9e7cff, 212);
                halo(.956, .932, time, 0xa6dcff, 0x777af7, 205);
                arcs(time);
            } else {
                rift(time, profile(kind));
            }
        } finally {
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.popMatrix();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
        }
        // The mark of the System: what rank the gate is and whose lair it leads to.
        renderLivingLabel(portal, net.minecraft.client.resources.I18n.format("necrocraft.gate.lair_label",
                net.minecraft.client.resources.I18n.format(portal.kind().nameKey())), x, y - .2, z, 40);
    }

    private void disk(double time) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        vertex(buffer, 0, 0, 0x191d45, 246);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * TURN / SEGMENTS;
            int color = (int) Math.round(17 + 10 * Math.sin(angle * 3 - time * 2));
            point(buffer, angle, .961, time, (color << 16) | (38 << 8) | 88, 235);
        }
        Tessellator.getInstance().draw();
    }

    private void halo(double outer, double inner, double time, int outerColor, int innerColor, int alpha) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * TURN / SEGMENTS;
            point(buffer, angle, outer, time, outerColor, alpha);
            point(buffer, angle, inner, time, innerColor, alpha / 3);
        }
        Tessellator.getInstance().draw();
    }

    private void arcs(double time) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        for (int ribbon = 0; ribbon < 4; ribbon++) {
            double start = time * (.69 + ribbon * .08) + ribbon * 1.58;
            double radius = .32 + ribbon * .145;
            buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int segment = 0; segment <= 19; segment++) {
                double step = segment / 19.0;
                double angle = start + step * 2.45;
                int alpha = (int) (Math.sin(step * Math.PI) * (74 + ribbon * 12));
                point(buffer, angle, radius + step * .10 + .022, time, 0x6e83df, alpha);
                point(buffer, angle, radius + step * .10, time, 0x793ade, 0);
            }
            Tessellator.getInstance().draw();
        }
    }

    private static void point(BufferBuilder buffer, double angle, double radius, double time, int color, int alpha) {
        double wave = 1 + .018 * Math.sin(angle * 5 - time * 3) + .009 * Math.cos(angle * 9 + time * 2);
        vertex(buffer, Math.cos(angle) * radius * wave, Math.sin(angle) * radius * wave, color, alpha);
    }

    private static Rift profile(LairPortalKind kind) {
        switch (kind) {
            case CRIMSON: return CRIMSON;
            case PLAGUE: return PLAGUE;
            case VOID: return VOID;
            case ABYSS: return ABYSS;
            default: throw new IllegalArgumentException("Not a themed rift: " + kind);
        }
    }

    private static void rift(double time, Rift style) {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        double phase = time * style.speed;
        buffer.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        vertex(buffer, 0, 0, style.core, 248);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * TURN / SEGMENTS;
            double radius = style.radius(angle, phase);
            vertex(buffer, Math.cos(angle) * radius, Math.sin(angle) * radius, style.interior,
                    208 + (int) (30 * Math.sin(angle * 3 + phase * 2)));
        }
        tessellator.draw();

        buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * TURN / SEGMENTS;
            double radius = style.radius(angle, phase);
            double x = Math.cos(angle);
            double y = Math.sin(angle);
            vertex(buffer, x * (radius + .11), y * (radius + .11), style.rim, 0);
            vertex(buffer, x * radius, y * radius, style.rim, 235);
        }
        tessellator.draw();

        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < style.sigils; ++i) {
            double angle = i * TURN / style.sigils + phase * .4;
            double radius = style.radius(angle, phase) * .73;
            double x = Math.cos(angle);
            double y = Math.sin(angle);
            double width = .032 + .014 * Math.cos(i * 2 + phase);
            int alpha = 155 + (int) (73 * Math.sin(i * 1.8 - phase * 2));
            // Split diamond sigils, brightest along the radial seam.
            vertex(buffer, x * (radius + .10), y * (radius + .10), style.spark, alpha);
            vertex(buffer, x * radius - y * width, y * radius + x * width, style.rim, alpha / 2);
            vertex(buffer, x * (radius - .08), y * (radius - .08), style.spark, alpha);
            vertex(buffer, x * (radius + .10), y * (radius + .10), style.spark, alpha);
            vertex(buffer, x * (radius - .08), y * (radius - .08), style.spark, alpha);
            vertex(buffer, x * radius + y * width, y * radius - x * width, style.rim, alpha / 2);
        }
        tessellator.draw();
    }

    private static final class Rift {
        final int core, interior, rim, spark, lobes, sigils;
        final double depth, speed;

        Rift(int core, int interior, int rim, int spark, int lobes, double depth, double speed, int sigils) {
            this.core = core;
            this.interior = interior;
            this.rim = rim;
            this.spark = spark;
            this.lobes = lobes;
            this.depth = depth;
            this.speed = speed;
            this.sigils = sigils;
        }

        double radius(double angle, double phase) {
            return 1 - depth * Math.abs(Math.sin(angle * lobes / 2 + .23 * Math.sin(phase)))
                    + .019 * Math.sin(angle * 7 - phase * 2);
        }
    }

    private static void vertex(BufferBuilder buffer, double x, double y, int color, int alpha) {
        buffer.pos(x, y, 0).color((color >> 16) & 255, (color >> 8) & 255, color & 255, alpha).endVertex();
    }

    @Override
    @Nullable
    protected ResourceLocation getEntityTexture(EntityLairPortal portal) { return null; }
}
