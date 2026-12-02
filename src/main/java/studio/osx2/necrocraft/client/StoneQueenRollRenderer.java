package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

final class StoneQueenRollRenderer {
    private static final int SIDES = 16, BELTS = 10;
    private static final double RADIUS = 2.34;
    private static final Vec3d SUN = new Vec3d(-.47, .83, -.28).normalize();
    private static final Vec3d[][] SHELL = shell();

    private StoneQueenRollRenderer() {}

    static void render(double x, double y, double z, float yaw, float rollAge, float closure) {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        TextureAtlasSprite stone = atlas.getAtlasSprite("minecraft:blocks/stone_andesite");
        TextureAtlasSprite seam = atlas.getAtlasSprite("minecraft:blocks/cobblestone");
        float radius = (float) (RADIUS * (.79 + .21 * closure));
        float compression = .77F + .23F * closure;
        double rising = Math.min(9, rollAge);
        double distance = .37 * rollAge + .0325 * rising * rising + .585 * Math.max(0, rollAge - 9);
        double spin = distance / RADIUS;
        double sin = Math.sin(spin), cos = Math.cos(spin);
        double heading = Math.toRadians(-yaw);
        double yawSin = Math.sin(heading), yawCos = Math.cos(heading);
        Tessellator tessellator = Tessellator.getInstance();
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        try {
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (int belt = 0; belt < BELTS; belt++) {
                for (int side = 0; side < SIDES; side++) {
                    int next = (side + 1) % SIDES;
                    Vec3d a = rotate(SHELL[belt][side], sin, cos, yawSin, yawCos);
                    Vec3d b = rotate(SHELL[belt][next], sin, cos, yawSin, yawCos);
                    Vec3d c = rotate(SHELL[belt + 1][next], sin, cos, yawSin, yawCos);
                    Vec3d d = rotate(SHELL[belt + 1][side], sin, cos, yawSin, yawCos);
                    boolean split = (side + belt * 3) % 7 == 0;
                    TextureAtlasSprite tile = split ? seam : stone;
                    int shade = 77 + (int) (94 * Math.max(0, a.add(b).add(c).add(d).normalize().dotProduct(SUN)));
                    shade += split ? -9 : (side * 7 + belt * 11) % 15;
                    double left = tile.getInterpolatedU(1), right = tile.getInterpolatedU(15);
                    double top = tile.getInterpolatedV(1), bottom = tile.getInterpolatedV(15);
                    if (belt > 0) {
                        vertex(buffer, a, x, y, z, radius, compression, left, bottom, shade);
                        vertex(buffer, b, x, y, z, radius, compression, right, bottom, shade);
                        vertex(buffer, c, x, y, z, radius, compression, right, top, shade);
                    }
                    if (belt < BELTS - 1) {
                        vertex(buffer, a, x, y, z, radius, compression, left, bottom, shade);
                        vertex(buffer, c, x, y, z, radius, compression, right, top, shade);
                        vertex(buffer, d, x, y, z, radius, compression, left, top, shade);
                    }
                }
            }
            tessellator.draw();
        } finally {
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
        }
    }

    private static Vec3d[][] shell() {
        Vec3d[][] points = new Vec3d[BELTS + 1][SIDES];
        for (int belt = 0; belt <= BELTS; belt++) {
            double latitude = Math.PI * (belt / (double) BELTS - .5);
            double width = Math.cos(latitude);
            for (int side = 0; side < SIDES; side++) {
                double angle = 2 * Math.PI * side / SIDES;
                double plate = belt == 0 || belt == BELTS ? 1 : .98 + ((belt * 29 + side * 11) % 7) * .006;
                points[belt][side] = new Vec3d(plate * width * Math.cos(angle), plate * Math.sin(latitude),
                        plate * width * Math.sin(angle));
            }
        }
        return points;
    }

    private static Vec3d rotate(Vec3d v, double sin, double cos, double yawSin, double yawCos) {
        double forward = v.y * sin + v.z * cos;
        return new Vec3d(v.x * yawCos + forward * yawSin, v.y * cos - v.z * sin, forward * yawCos - v.x * yawSin);
    }

    private static void vertex(BufferBuilder buffer, Vec3d v, double x, double y, double z, double radius,
                               double compression, double u, double t, int shade) {
        buffer.pos(x + v.x * radius, y + (1 + v.y) * radius * compression, z + v.z * radius)
                .tex(u, t).color(shade, shade, shade + 6, 255).endVertex();
    }
}
