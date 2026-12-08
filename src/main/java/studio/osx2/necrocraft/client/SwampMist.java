package studio.osx2.necrocraft.client;

import java.util.Random;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

final class SwampMist {
    private static final int SIZE = 128;
    private static final int SEGMENTS = 32;
    private static final double[] RADIUS = {56, 38, 27, 20, 15, 11, 8, 5.5, 3.5};
    private static final float[] OPACITY = {.93F, .93F, .93F, .89F, .81F, .72F, .60F, .33F, .14F};
    private static final double[] HEIGHT = {-2, -.8, -.3, .25, .95, 1.8, 3.1, 5, 8, 14, 25, 50};
    private static final float[] DENSITY = {0, .38F, .93F, 1, .95F, .79F, .63F, .53F, .49F, .46F, .40F, .29F};
    private static final double[] WISP_HEIGHT = {.18, .62, 1.15};
    private static final double[] RING_X = new double[SEGMENTS + 1];
    private static final double[] RING_Z = new double[SEGMENTS + 1];
    private static DynamicTexture texture;

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = (i % SEGMENTS) * Math.PI * 2 / SEGMENTS;
            RING_X[i] = Math.cos(angle);
            RING_Z[i] = Math.sin(angle);
        }
    }

    private SwampMist() {}

    static void render(Entity viewer, float partial, int sea, float strength) {
        double x = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partial;
        double y = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partial;
        double z = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partial;
        double time = (viewer.world.getTotalWorldTime() + partial) % 32000;
        if (texture == null) texture = createTexture();

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.getGlTextureId());
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            // Draw the far banks first. Terrain depth hides each layer behind roofs, roots and the deck.
            for (int ring = 0; ring < RADIUS.length; ring++) {
                double radius = RADIUS[ring];
                double u = (x + .42 * z) / 37 + time / 3200 + ring * .113;
                double v = (z - .27 * x) / 29 - time / 4000 + ring * .217;
                // Far banks are hidden in haze anyway: half the segments are enough there.
                int stride = radius >= 20 ? 2 : 1;
                for (int i = 0; i < SEGMENTS; i += stride) {
                    double ax = RING_X[i] * radius, az = RING_Z[i] * radius;
                    double bx = RING_X[i + stride] * radius, bz = RING_Z[i + stride] * radius;
                    for (int band = 0; band < HEIGHT.length - 1; band++) {
                        vertex(buffer, ax, az, sea - y, u, v, band, ring, strength);
                        vertex(buffer, bx, bz, sea - y, u, v, band, ring, strength);
                        vertex(buffer, bx, bz, sea - y, u, v, band + 1, ring, strength);
                        vertex(buffer, ax, az, sea - y, u, v, band + 1, ring, strength);
                    }
                }
            }
            wisps(buffer, x, sea - y, z, time, strength);
            tessellator.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void vertex(BufferBuilder buffer, double x, double z, double baseY, double u, double v,
                               int band, int ring, float strength) {
        double height = HEIGHT[band];
        float upper = RADIUS[ring] < 12 ? MathHelper.clamp(1.2F - (float) height * .16F, .35F, 1) : 1;
        float density = strength * OPACITY[ring] * DENSITY[band] * upper;
        buffer.pos(x, baseY + height, z)
                .tex(u + (x + .42 * z) / 37, v + (z - .27 * x) / 29 + height * .28)
                .color(.32F, .33F, .34F, density).endVertex();
    }

    private static void wisps(BufferBuilder buffer, double x, double sea, double z, double time, float strength) {
        int reach = 20;
        int step = 4;
        for (int layer = WISP_HEIGHT.length - 1; layer >= 0; layer--) {
            double y = sea + WISP_HEIGHT[layer];
            double u = (x + .35 * z) / 23 + time / 3200 + .23 * layer;
            double v = (z - .18 * x) / 8 - time / 4000 + .37 * layer;
            float opacity = strength * (layer == 0 ? .50F : .36F);
            for (int dx = -reach; dx < reach; dx += step) {
                for (int dz = -reach; dz < reach; dz += step) {
                    wispVertex(buffer, dx, y, dz, u, v, opacity);
                    wispVertex(buffer, dx + step, y, dz, u, v, opacity);
                    wispVertex(buffer, dx + step, y, dz + step, u, v, opacity);
                    wispVertex(buffer, dx, y, dz + step, u, v, opacity);
                }
            }
        }
    }

    private static void wispVertex(BufferBuilder buffer, int x, double y, int z, double u, double v, float opacity) {
        float distance = MathHelper.sqrt(x * x + z * z);
        float fade = MathHelper.clamp((20 - distance) / 7, 0, 1) * MathHelper.clamp(distance / 5, 0, 1);
        buffer.pos(x, y, z).tex(u + (x + .35 * z) / 23, v + (z - .18 * x) / 8)
                .color(.43F, .44F, .45F, opacity * fade).endVertex();
    }

    private static DynamicTexture createTexture() {
        DynamicTexture result = new DynamicTexture(SIZE, SIZE);
        int[] pixels = result.getTextureData();
        Random random = new Random(41023L);
        float[][] octaves = {noiseGrid(random, 4), noiseGrid(random, 8), noiseGrid(random, 16)};
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double u = x / (double) SIZE, v = y / (double) SIZE;
                float noise = sample(octaves[0], 4, u, v) * .52F
                        + sample(octaves[1], 8, u, v) * .32F + sample(octaves[2], 16, u, v) * .16F;
                float cloud = MathHelper.clamp((noise - .29F) * 2.45F, 0, 1);
                int alpha = Math.round((.10F + .9F * cloud) * 255);
                pixels[y * SIZE + x] = alpha << 24 | 0xFFFFFF;
            }
        }
        result.updateDynamicTexture();
        result.setBlurMipmap(true, false);
        return result;
    }

    private static float[] noiseGrid(Random random, int size) {
        float[] grid = new float[size * size];
        for (int i = 0; i < grid.length; i++) grid[i] = random.nextFloat();
        return grid;
    }

    private static float sample(float[] grid, int size, double u, double v) {
        int x = (int) (u * size), y = (int) (v * size);
        float dx = smooth((float) (u * size - x)), dy = smooth((float) (v * size - y));
        int nextX = (x + 1) % size, nextY = (y + 1) % size;
        return (float) MathHelper.clampedLerp(
                MathHelper.clampedLerp(grid[y * size + x], grid[y * size + nextX], dx),
                MathHelper.clampedLerp(grid[nextY * size + x], grid[nextY * size + nextX], dx), dy);
    }

    private static float smooth(float fraction) { return fraction * fraction * (3 - 2 * fraction); }
}
