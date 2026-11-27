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

import javax.annotation.Nullable;

@SideOnly(Side.CLIENT)
final class LairPortalRenderer extends Render<EntityLairPortal> {
    private static final int SEGMENTS = 72;
    private static final double TURN = Math.PI * 2;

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
            halo(1.12, 1.01, time, 0x6d50cb, 0x353287, 68);
            disk(time);
            halo(1.005, .948, time, 0x8271fa, 0x9e7cff, 212);
            halo(.956, .932, time, 0xa6dcff, 0x777af7, 205);
            arcs(time);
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

    private static void vertex(BufferBuilder buffer, double x, double y, int color, int alpha) {
        buffer.pos(x, y, 0).color((color >> 16) & 255, (color >> 8) & 255, color & 255, alpha).endVertex();
    }

    @Override
    @Nullable
    protected ResourceLocation getEntityTexture(EntityLairPortal portal) { return null; }
}
