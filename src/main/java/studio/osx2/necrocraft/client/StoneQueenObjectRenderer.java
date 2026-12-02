package studio.osx2.necrocraft.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.StoneQueenObject;

final class StoneQueenObjectRenderer extends Render<StoneQueenObject> {
    StoneQueenObjectRenderer(RenderManager manager) { super(manager); }

    @Override public void doRender(StoneQueenObject object, double x, double y, double z, float yaw, float partial) {
        int kind = object.kind();
        if (kind == StoneQueenObject.THREAD) return;
        if (kind == StoneQueenObject.ROCK) {
            Entity queen = object.queen();
            if (queen != null) {
                double dx = interpolated(queen.lastTickPosX, queen.posX, partial)
                        - interpolated(object.lastTickPosX, object.posX, partial);
                double dy = interpolated(queen.lastTickPosY, queen.posY, partial) + 1.7
                        - interpolated(object.lastTickPosY, object.posY, partial) - object.height / 2;
                double dz = interpolated(queen.lastTickPosZ, queen.posZ, partial)
                        - interpolated(object.lastTickPosZ, object.posZ, partial);
                thread(x, y + object.height / 2, z, dx, dy, dz);
            }
        }
        bindEntityTexture(object);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y + object.height / 2, z);
            if (kind != StoneQueenObject.JOINT) {
                float tick = object.ticksExisted + partial;
                GlStateManager.rotate(tick * 15, .55F, .70F, .40F);
                stone(-.47F, -.38F, -.40F, .94F, .76F, .80F, Blocks.COBBLESTONE.getDefaultState());
                stone(-.33F, -.46F, -.30F, .62F, .93F, .56F, Blocks.STONE.getDefaultState());
            } else {
                GlStateManager.rotate(45, 0, 0, 1);
                stone(-.23F, -.23F, -.23F, .46F, .46F, .46F, Blocks.SEA_LANTERN.getDefaultState());
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static double interpolated(double previous, double current, float partial) {
        return previous + (current - previous) * partial;
    }

    private static void stone(float x, float y, float z, float w, float h, float d, IBlockState state) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.scale(w, h, d);
        Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(state, .95F);
        GlStateManager.popMatrix();
    }

    private static void thread(double x, double y, double z, double dx, double dy, double dz) {
        double width = .057, length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate((float) Math.toDegrees(Math.atan2(dx, dz)), 0, 1, 0);
            GlStateManager.rotate((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), 1, 0, 0);
            BufferBuilder points = Tessellator.getInstance().getBuffer();
            points.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            threadSection(points, width, 0, length, 0);
            for (double at = .14; at + .07 < length; at += .31) {
                threadSection(points, width + .011, at, at + .067, 18);
            }
            Tessellator.getInstance().draw();
        } finally {
            GlStateManager.enableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.popMatrix();
        }
    }

    private static void threadSection(BufferBuilder points, double width, double start, double end, int band) {
        double[][] corners = {{-width,-width},{width,-width},{width,width},{-width,width}};
        for (int i = 0; i < corners.length; i++) {
            double[] a = corners[i], b = corners[(i+1)%corners.length];
            int shade = (i == 2 ? 218 : i == 0 ? 138 : 179) + band;
            points.pos(a[0], a[1], start).color(shade, shade-9, shade-19, 255).endVertex();
            points.pos(a[0], a[1], end).color(shade, shade-9, shade-19, 255).endVertex();
            points.pos(b[0], b[1], end).color(shade, shade-9, shade-19, 255).endVertex();
            points.pos(b[0], b[1], start).color(shade, shade-9, shade-19, 255).endVertex();
        }
    }

    @Override protected ResourceLocation getEntityTexture(StoneQueenObject object) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
}
