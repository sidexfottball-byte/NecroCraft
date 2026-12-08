package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/**
 * What Fang has that its body does not: two great curved fangs and a ridge of shadow crystals. Each group rides one
 * triangle of the animated mesh, so it follows the head and the back through every move without keyframes of its own.
 */
final class FangParts {
    private static final class Horn {
        final Vec3d[] path;
        final double width;
        final int base, tip;

        Horn(double width, int base, int tip, Vec3d... path) {
            this.width = width;
            this.base = base;
            this.tip = tip;
            this.path = path;
        }
    }

    private final int head, back;
    private final Frame headRest, backRest;
    private final List<Horn> fangs = new ArrayList<>(), spikes = new ArrayList<>();

    FangParts(AnimatedSpiderMesh mesh) {
        float[] rest = mesh.movement[0][0];
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE, front = Float.MAX_VALUE;
        for (int p = 0; p < rest.length; p += 3) {
            minX = Math.min(minX, rest[p]);
            maxX = Math.max(maxX, rest[p]);
            minZ = Math.min(minZ, rest[p + 2]);
            maxZ = Math.max(maxZ, rest[p + 2]);
        }
        // The eyes mark the head: the glowing triangles that stand furthest forward.
        for (int i = 0; i < mesh.uv.length; i += 9) if (mesh.uv[i + 2] > 0) front = Math.min(front, centre(rest, i)[2]);
        double eyeX = 0, eyeY = 0, eyeZ = 0, unit = (maxX - minX) / 40D, best = -1, count = 0;
        int anchor = 0;
        for (int i = 0; i < mesh.uv.length; i += 9) {
            float[] c = centre(rest, i);
            if (mesh.uv[i + 2] <= 0 || c[2] > front + unit * 5) continue;
            eyeX += c[0];
            eyeY += c[1];
            eyeZ += c[2];
            count++;
            double area = area(rest, i);
            if (area > best) {
                best = area;
                anchor = i;
            }
        }
        head = anchor;
        eyeX /= Math.max(1, count);
        eyeY /= Math.max(1, count);
        eyeZ /= Math.max(1, count);
        headRest = new Frame(rest, head);
        // The back: the highest sizeable body triangle behind the head, near the middle line.
        double top = -Double.MAX_VALUE;
        int ridge = 0;
        for (int i = 0; i < mesh.uv.length; i += 9) {
            float[] c = centre(rest, i);
            if (mesh.uv[i + 2] > 0 || Math.abs(c[0]) > unit * 6 || c[2] < eyeZ + unit * 6 || area(rest, i) < unit * unit * .5) continue;
            if (c[1] > top) {
                top = c[1];
                ridge = i;
            }
        }
        back = ridge;
        backRest = new Frame(rest, back);
        float[] spine = centre(rest, back);

        for (int side = -1; side <= 1; side += 2)
            fangs.add(new Horn(unit * 1.5, 0xff6a4a9c, 0xfff4ecff,
                    new Vec3d(eyeX + side * unit * 3.2, eyeY - unit * 2.5, eyeZ + unit),
                    new Vec3d(eyeX + side * unit * 5.2, eyeY - unit * 5.5, eyeZ - unit * 3.2),
                    new Vec3d(eyeX + side * unit * 3.6, eyeY - unit * 10, eyeZ - unit * 3.8),
                    new Vec3d(eyeX + side * unit * 1.4, eyeY - unit * 12.5, eyeZ - unit * 2.2)));
        double[][] ridgeSpikes = {{0, -5, 8}, {0, 0, 11}, {0, 5, 8}, {-3.5, -1, 6.5}, {3.5, -1, 6.5}};
        for (double[] spike : ridgeSpikes) {
            Vec3d root = new Vec3d(spine[0] + spike[0] * unit, spine[1] - unit * 1.5, spine[2] + spike[1] * unit);
            spikes.add(new Horn(unit * 1.4, 0xff2b1650, 0xffc08cff, root,
                    root.addVector(spike[0] * unit * .45, spike[2] * unit * .7, unit * 1.5),
                    root.addVector(spike[0] * unit * .9, spike[2] * unit, unit * 4)));
        }
    }

    void draw(AnimatedSpiderMesh mesh, float[] pose, float scale, float base) {
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        Frame headNow = new Frame(pose, head), backNow = new Frame(pose, back);
        for (Horn horn : fangs) horn(buffer, horn, headRest, headNow, scale, base);
        for (Horn horn : spikes) horn(buffer, horn, backRest, backNow, scale, base);
        Tessellator.getInstance().draw();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
    }

    /** A four-sided curved cone along the path, shaded by face and paling towards its point. */
    private static void horn(BufferBuilder buffer, Horn horn, Frame rest, Frame now, float scale, float base) {
        int last = horn.path.length - 1;
        Vec3d[][] rings = new Vec3d[horn.path.length][4];
        for (int i = 0; i <= last; i++) {
            Vec3d along = horn.path[Math.min(i + 1, last)].subtract(horn.path[Math.max(i - 1, 0)]).normalize();
            Vec3d side = along.crossProduct(new Vec3d(1, 0, 0)).normalize(), up = along.crossProduct(side).normalize();
            double r = horn.width * (1 - i / (double) last * .94);
            Vec3d at = horn.path[i];
            rings[i] = new Vec3d[]{at.add(side.scale(r)), at.add(up.scale(r)), at.subtract(side.scale(r)), at.subtract(up.scale(r))};
        }
        float[] shade = {1F, .82F, .62F, .74F};
        for (int i = 0; i < last; i++)
            for (int face = 0; face < 4; face++) {
                int next = (face + 1) % 4;
                vertex(buffer, now.place(rest, rings[i][face]), mix(horn, i / (float) last), shade[face], scale, base);
                vertex(buffer, now.place(rest, rings[i][next]), mix(horn, i / (float) last), shade[face], scale, base);
                vertex(buffer, now.place(rest, rings[i + 1][next]), mix(horn, (i + 1) / (float) last), shade[face], scale, base);
                vertex(buffer, now.place(rest, rings[i + 1][face]), mix(horn, (i + 1) / (float) last), shade[face], scale, base);
            }
    }

    private static int mix(Horn horn, float part) {
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            int a = horn.base >> shift & 255, b = horn.tip >> shift & 255;
            result |= (int) (a + (b - a) * part) << shift;
        }
        return result;
    }

    private static void vertex(BufferBuilder buffer, Vec3d p, int color, float shade, float scale, float base) {
        buffer.pos(p.x * scale, (base - p.y) * scale, p.z * scale)
                .color((color >> 16 & 255) * shade / 255F, (color >> 8 & 255) * shade / 255F, (color & 255) * shade / 255F, 1F).endVertex();
    }

    private static float[] centre(float[] p, int i) {
        return new float[]{(p[i] + p[i + 3] + p[i + 6]) / 3, (p[i + 1] + p[i + 4] + p[i + 7]) / 3, (p[i + 2] + p[i + 5] + p[i + 8]) / 3};
    }

    private static double area(float[] p, int i) {
        return new Vec3d(p[i + 3] - p[i], p[i + 4] - p[i + 1], p[i + 5] - p[i + 2])
                .crossProduct(new Vec3d(p[i + 6] - p[i], p[i + 7] - p[i + 1], p[i + 8] - p[i + 2])).lengthVector() / 2;
    }

    /** The position and attitude of one triangle. */
    private static final class Frame {
        final Vec3d at, x, y, z;

        Frame(float[] p, int i) {
            float[] c = centre(p, i);
            at = new Vec3d(c[0], c[1], c[2]);
            x = new Vec3d(p[i + 3] - p[i], p[i + 4] - p[i + 1], p[i + 5] - p[i + 2]).normalize();
            z = x.crossProduct(new Vec3d(p[i + 6] - p[i], p[i + 7] - p[i + 1], p[i + 8] - p[i + 2])).normalize();
            y = z.crossProduct(x);
        }

        /** Where a point fixed to the triangle at rest is now. */
        Vec3d place(Frame rest, Vec3d point) {
            Vec3d d = point.subtract(rest.at);
            return at.add(x.scale(d.dotProduct(rest.x))).add(y.scale(d.dotProduct(rest.y))).add(z.scale(d.dotProduct(rest.z)));
        }
    }
}
