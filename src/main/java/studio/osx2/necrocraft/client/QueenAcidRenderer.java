package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.QueenAcidShot;

import javax.annotation.Nullable;

final class QueenAcidRenderer extends Render<QueenAcidShot> {
    private static final double TO_DEGREES = 180 / Math.PI;
    private static final int FACETS = 6;

    QueenAcidRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(QueenAcidShot shot, double x, double y, double z, float yaw, float partial) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, z);
            float heading = (float) (MathHelper.atan2(shot.motionX, shot.motionZ) * TO_DEGREES);
            double horizontal = Math.sqrt(shot.motionX * shot.motionX + shot.motionZ * shot.motionZ);
            float pitch = (float) (MathHelper.atan2(shot.motionY, horizontal) * TO_DEGREES);
            GlStateManager.rotate(heading, 0, 1, 0);
            GlStateManager.rotate(-pitch, 1, 0, 0);
            GlStateManager.rotate((shot.ticksExisted + partial) * 21F, 0, 0, 1);
            float pulse = 1 + MathHelper.sin((shot.ticksExisted + partial) * .8F) * .08F;
            renderBlob(.29F * pulse, 1.75F);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    static void renderBlob(float radius, float length) {
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        Tessellator tessellator = Tessellator.getInstance();
        try {
            draw(tessellator, radius, length, false);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            draw(tessellator, radius * 1.57F, length, true);
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
        }
    }

    private static void draw(Tessellator tessellator, float radius, float length, boolean halo) {
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < FACETS; i++) {
            double a = i * Math.PI * 2 / FACETS, b = (i + 1) * Math.PI * 2 / FACETS;
            double ax = Math.cos(a) * radius, ay = Math.sin(a) * radius;
            double bx = Math.cos(b) * radius, by = Math.sin(b) * radius;
            float shade = .64F + .05F * i;
            float alpha = halo ? .17F : 1;
            colorVertex(buffer, 0, 0, radius * length, 1F, halo, alpha);
            colorVertex(buffer, ax, ay, 0, shade, halo, alpha);
            colorVertex(buffer, bx, by, 0, shade, halo, alpha);
            colorVertex(buffer, 0, 0, -radius * length * 1.6, .59F, halo, alpha);
            colorVertex(buffer, bx, by, 0, shade, halo, alpha);
            colorVertex(buffer, ax, ay, 0, shade, halo, alpha);
        }
        tessellator.draw();
    }

    private static void colorVertex(BufferBuilder buffer, double x, double y, double z, float shade,
                                    boolean halo, float alpha) {
        buffer.pos(x, y, z).color((halo ? .29F : .64F) * shade, shade,
                (halo ? .06F : .22F) * shade, alpha).endVertex();
    }

    @Nullable @Override protected ResourceLocation getEntityTexture(QueenAcidShot entity) { return null; }
}
