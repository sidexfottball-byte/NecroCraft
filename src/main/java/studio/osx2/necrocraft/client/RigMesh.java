package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.SandWormRig;

/** Draws the bones of a {@link SandWormRig}: each bone is compiled once and then only moved. */
final class RigMesh {
    private final SandWormRig rig;
    private final int[] solid, glow;
    private final List<List<Integer>> children = new ArrayList<>();

    RigMesh(SandWormRig rig) {
        this.rig = rig;
        solid = new int[rig.bones.length];
        glow = new int[rig.bones.length];
        for (int i = 0; i < rig.bones.length; i++) children.add(new ArrayList<>());
        for (int i = 0; i < rig.bones.length; i++) {
            if (rig.bones[i].parent >= 0) children.get(rig.bones[i].parent).add(i);
            solid[i] = compile(rig.bones[i].quads);
            glow[i] = compile(rig.bones[i].glow);
        }
    }

    private static int compile(float[] v) {
        if (v.length == 0) return 0;
        int list = GLAllocation.generateDisplayLists(1);
        GlStateManager.glNewList(list, GL11.GL_COMPILE);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int q = 0; q + 20 <= v.length; q += 20) {
            float ax = v[q + 5] - v[q], ay = v[q + 6] - v[q + 1], az = v[q + 7] - v[q + 2];
            float bx = v[q + 15] - v[q], by = v[q + 16] - v[q + 1], bz = v[q + 17] - v[q + 2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            float length = (float) Math.max(1.0E-5, Math.sqrt(nx * nx + ny * ny + nz * nz));
            // The corners run clockwise as seen from outside, so they are written the other way round.
            for (int k = 3; k >= 0; k--) {
                int at = q + k * 5;
                buffer.pos(v[at], v[at + 1], v[at + 2]).tex(v[at + 3], v[at + 4]).normal(-nx / length, -ny / length, -nz / length).endVertex();
            }
        }
        tessellator.draw();
        GlStateManager.glEndList();
        return list;
    }

    /** Whether the glowing faces keep their shading (the organs) or are flat light (the worm's seams). */
    boolean shadedGlow;

    /** Draws the bone and everything hanging from it, in model units. */
    void draw(int bone, float[][] pose) { draw(bone, pose, true); }

    void draw(int bone, float[][] pose, boolean emissive) {
        float[] p = pose[bone];
        if (Math.abs(p[6]) < .001F && Math.abs(p[7]) < .001F && Math.abs(p[8]) < .001F) return;
        SandWormRig.Bone b = rig.bones[bone];
        GlStateManager.pushMatrix();
        GlStateManager.translate(b.origin[0] + p[0], b.origin[1] + p[1], b.origin[2] + p[2]);
        if (b.rest[2] + p[5] != 0) GlStateManager.rotate(b.rest[2] + p[5], 0, 0, 1);
        if (b.rest[1] + p[4] != 0) GlStateManager.rotate(b.rest[1] + p[4], 0, 1, 0);
        if (b.rest[0] + p[3] != 0) GlStateManager.rotate(b.rest[0] + p[3], 1, 0, 0);
        GlStateManager.scale(p[6], p[7], p[8]);
        GlStateManager.translate(-b.origin[0], -b.origin[1], -b.origin[2]);
        if (solid[bone] != 0) GlStateManager.callList(solid[bone]);
        if (glow[bone] != 0 && !emissive) {
            GlStateManager.color(.26F, .24F, .22F, 1F);
            GlStateManager.callList(glow[bone]);
            GlStateManager.color(1F, 1F, 1F, 1F);
        } else if (glow[bone] != 0) {
            float x = OpenGlHelper.lastBrightnessX, y = OpenGlHelper.lastBrightnessY;
            if (!shadedGlow) GlStateManager.disableLighting();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            GlStateManager.callList(glow[bone]);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, x, y);
            GlStateManager.enableLighting();
        }
        for (int child : children.get(bone)) draw(child, pose, emissive);
        GlStateManager.popMatrix();
    }
}
