package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

final class HealingCocoonMesh {
    private static final int SIDES = 32;
    private static final int ROWS = 24;
    private static final float[] EGG = {.18F, .36F, .49F, .58F, .61F, .57F, .48F, .35F, .20F, .09F};
    private static final float[] HEALING = {.40F, .77F, .94F, 1, .97F, .87F, .74F, .56F, .37F, .17F};

    private HealingCocoonMesh() {}

    static void render(boolean healing, int hits, float opening, float anchor, float light, int seed) {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        try {
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            float[] profile = healing ? HEALING : EGG;
            for (int side = 0; side < SIDES; side++) {
                int petal = side / (SIDES / 4);
                double angle = Math.PI * 2 * side / SIDES;
                double next = Math.PI * 2 * (side + 1) / SIDES;
                double center = (petal + .5) * Math.PI / 2;
                for (int row = 0; row < ROWS; row++) {
                    float radius = profile[row * profile.length / ROWS];
                    float lower = row / (float) ROWS;
                    float upper = (row + 1F) / ROWS;
                    int twist = (side + row * 2 + seed) & 15;
                    boolean fiber = twist < 3 || (side - row * 2 + seed) % 19 == 0;
                    boolean torn = hits > 0 && petal < hits && side % 8 < 2
                            && (row + (side % 3)) % 8 < 5;
                    float face = .85F + .12F * (float) Math.cos((angle + next) * .5 - .65);
                    float pixel = ((side * 19 + row * 37 + seed * 11) ^ (side * row * 7)) & 7;
                    float shade = light * face * (torn ? .43F : fiber ? .94F + pixel * .009F : .60F + pixel * .033F);
                    vertex(buffer, angle, radius, lower, center, opening, shade);
                    vertex(buffer, next, radius, lower, center, opening, shade);
                    vertex(buffer, next, radius, upper, center, opening, shade);
                    vertex(buffer, angle, radius, upper, center, opening, shade);
                    float cap = row == ROWS - 1 ? 0 : profile[(row + 1) * profile.length / ROWS];
                    if (radius != cap) {
                        float rim = shade * (radius > cap ? 1.06F : .85F);
                        vertex(buffer, angle, radius, upper, center, opening, rim);
                        vertex(buffer, next, radius, upper, center, opening, rim);
                        vertex(buffer, next, cap, upper, center, opening, rim);
                        vertex(buffer, angle, cap, upper, center, opening, rim);
                    }
                    if (row == 0) {
                        vertex(buffer, angle, radius, lower, center, opening, shade);
                        vertex(buffer, next, radius, lower, center, opening, shade);
                        vertex(buffer, next, 0, lower, center, opening, shade);
                        vertex(buffer, angle, 0, lower, center, opening, shade);
                    }
                    if (opening > 0 && (side % 8 == 0 || side % 8 == 7)) {
                        double edge = side % 8 == 0 ? angle : next;
                        vertex(buffer, edge, radius, lower, center, opening, shade * .65F);
                        vertex(buffer, edge, radius, upper, center, opening, shade * .65F);
                        vertex(buffer, edge, radius * .55, upper, center, opening, shade * .58F);
                        vertex(buffer, edge, radius * .55, lower, center, opening, shade * .58F);
                    }
                }
            }
            if (anchor > 1) {
                for (int i = -1; i <= 1; i++) {
                    double offset = i * .020;
                    float shade = light * (.82F + i * .055F);
                    point(buffer, offset - .015, 1, 0, shade);
                    point(buffer, offset + .015, 1, 0, shade);
                    point(buffer, offset * 1.5 + .015, anchor, .018 * i, shade);
                    point(buffer, offset * 1.5 - .015, anchor, .018 * i, shade);
                    point(buffer, 0, 1, offset - .015, shade);
                    point(buffer, 0, 1, offset + .015, shade);
                    point(buffer, .018 * i, anchor, offset * 1.5 + .015, shade);
                    point(buffer, .018 * i, anchor, offset * 1.5 - .015, shade);
                }
            }
            tessellator.draw();
        } finally {
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
    }

    private static void vertex(BufferBuilder buffer, double angle, double radius, float y, double center,
                               float opening, float shade) {
        double x = Math.cos(angle);
        double z = Math.sin(angle);
        double edge = radius / Math.max(Math.max(Math.abs(x), Math.abs(z)), (Math.abs(x) + Math.abs(z)) * .83);
        double spread = opening * y * y * .55;
        point(buffer, x * edge + Math.cos(center) * spread, y - .26 * opening * y * y,
                z * edge + Math.sin(center) * spread, shade);
    }

    private static void point(BufferBuilder buffer, double x, double y, double z, float shade) {
        buffer.pos(x, y, z).color(Math.min(1, shade * 1.08F), Math.min(1, shade * 1.015F),
                Math.min(1, shade * .96F), 1F).endVertex();
    }
}
