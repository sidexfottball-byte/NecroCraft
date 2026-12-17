package studio.osx2.necrocraft.client;

import javax.annotation.Nullable;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityGate;
import studio.osx2.necrocraft.GateRules;

/** A gate: a turning oval of its rank's colour with spiral arms, sparks around the rim and the rank letter above. */
final class GateRenderer extends Render<EntityGate> {
    private static final int SEGMENTS = 64;

    GateRenderer(RenderManager manager) { super(manager); }

    @Override public void doRender(EntityGate gate, double x, double y, double z, float yaw, float partialTicks) {
        if (gate.penalty()) paint(renderManager, x, y, z, gate.ticksExisted + partialTicks, GateRules.COLORS[GateRules.COUNT - 1], 1.35F, null);
        else paint(renderManager, x, y, z, gate.ticksExisted + partialTicks, gate.red() ? 0xff1414 : gate.exit() ? 0xd8f4ff : GateRules.COLORS[gate.rank()],
                gate.exit() ? .8F : 1 + gate.rank() * .09F, gate.exit() ? null : GateRules.LETTERS[gate.rank()],
                gate.exit() ? 1F : RunePortalRitualFx.openingScale(gate, partialTicks));
    }

    /** One look for every gate of the mod: the gates of the System, the portals of the Queens and the way out of the penalty zone. */
    static void paint(RenderManager renderManager, double x, double y, double z, double age, int color, float size, @Nullable String letter) {
        paint(renderManager, x, y, z, age, color, size, letter, 1F);
    }

    static void paint(RenderManager renderManager, double x, double y, double z, double age, int color, float size,
                      @Nullable String letter, float ritualOpening) {
        if (ritualOpening <= .001F) return;
        double time = age / 20.0;
        float open = (float) Math.min(1, age / 20F) * ritualOpening;
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 1.6 * size, z);
        GlStateManager.rotate(-renderManager.playerViewY, 0, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.depthMask(false);
        GlStateManager.pushMatrix();
        GlStateManager.scale(1.05 * size * open * open, 1.55 * size * open, 1);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        fan(1, 0x05020c, 250, color, 200, time);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        for (int arm = 0; arm < 5; arm++) arm(time * (1.1 + arm * .12) + arm * 1.26, color);
        ring(1, 1.22 + .05 * Math.sin(time * 3), color, 190, time);
        ring(.93, 1.0, 0xffffff, 150, -time);
        for (int i = 0; i < 18; i++) {
            double life = (time * .5 + i * .137) % 1, angle = i * 2.4 + time * .6, radius = 1.05 + life * .5;
            spark(Math.cos(angle) * radius, Math.sin(angle) * radius, .035 * (1 - life), color, (int) (230 * (1 - life)));
        }
        GlStateManager.popMatrix();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        if (letter != null && ritualOpening >= .75F) {
            FontRenderer font = SmoothFont.get();
            GlStateManager.translate(0, 1.95 * size + .08 * Math.sin(time * 2), 0);
            GlStateManager.scale(-.08, -.08, .08);
            font.drawString(letter, -font.getStringWidth(letter) / 2, -4, 0xff000000 | color);
        }
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
    }

    private static double wave(double angle, double time) {
        return 1 + .035 * Math.sin(angle * 5 - time * 3) + .018 * Math.cos(angle * 11 + time * 4);
    }

    private static void fan(double radius, int core, int coreAlpha, int edge, int edgeAlpha, double time) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        vertex(buffer, 0, 0, core, coreAlpha);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * Math.PI * 2 / SEGMENTS, reach = radius * wave(angle, time);
            vertex(buffer, Math.cos(angle) * reach, Math.sin(angle) * reach, edge, edgeAlpha);
        }
        Tessellator.getInstance().draw();
    }

    private static void ring(double inner, double outer, int color, int alpha, double time) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * Math.PI * 2 / SEGMENTS, bend = wave(angle, time);
            vertex(buffer, Math.cos(angle) * outer * bend, Math.sin(angle) * outer * bend, color, 0);
            vertex(buffer, Math.cos(angle) * inner * bend, Math.sin(angle) * inner * bend, color, alpha);
        }
        Tessellator.getInstance().draw();
    }

    private static void arm(double start, int color) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 20; i++) {
            double step = i / 20.0, angle = start + step * 3.4, radius = .96 - step * .88;
            int alpha = (int) (150 * Math.sin(step * Math.PI));
            vertex(buffer, Math.cos(angle) * radius, Math.sin(angle) * radius, color, alpha);
            vertex(buffer, Math.cos(angle) * (radius - .09), Math.sin(angle) * (radius - .09), color, 0);
        }
        Tessellator.getInstance().draw();
    }

    private static void spark(double x, double y, double half, int color, int alpha) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        vertex(buffer, x - half, y, color, alpha);
        vertex(buffer, x, y - half, color, alpha);
        vertex(buffer, x + half, y, color, alpha);
        vertex(buffer, x, y + half, color, alpha);
        Tessellator.getInstance().draw();
    }

    private static void vertex(BufferBuilder buffer, double x, double y, int color, int alpha) {
        buffer.pos(x, y, 0).color((color >> 16) & 255, (color >> 8) & 255, color & 255, alpha).endVertex();
    }

    @Override @Nullable protected ResourceLocation getEntityTexture(EntityGate gate) { return null; }
}
