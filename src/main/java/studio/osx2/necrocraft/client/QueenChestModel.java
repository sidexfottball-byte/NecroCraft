package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;

public final class QueenChestModel extends ModelBiped {
    private static final ResourceLocation BASE = new ResourceLocation(NecroCraft.ID, "textures/models/armor/queen_chitin_layer_1.png");
    private static final ResourceLocation EMISSIVE = new ResourceLocation(NecroCraft.ID, "textures/models/armor/queen_chitin_emissive.png");

    private final QueenChestModel glow;

    public static ModelBiped wornModel() { return Holder.WORN; }

    private static final class Holder {
        static final QueenChestModel WORN = new QueenChestModel(false);
    }

    private QueenChestModel(boolean emissive) {
        super(0, 0, 64, 64);
        for (ModelRenderer part : new ModelRenderer[]{bipedBody, bipedRightArm, bipedLeftArm}) part.cubeList.clear();
        QueenChestGeometry.addTo(this, emissive);
        glow = emissive ? null : new QueenChestModel(true);
    }

    void plate(ModelRenderer root, String name, float px, float py, float pz, float x0, float y0, float z0,
               float x1, float y1, float z1, float rotation, int palette) {
        ModelRenderer cuboid = new ModelRenderer(this, name);
        cuboid.setRotationPoint(px, py, pz);
        cuboid.rotateAngleZ = (float) Math.toRadians(rotation);
        cuboid.cubeList.add(new PaletteBox(cuboid, x0, y0, z0, x1, y1, z1, palette));
        root.addChild(cuboid);
    }

    @Override
    public void render(Entity entity, float stride, float speed, float age, float yaw, float pitch, float scale) {
        super.render(entity, stride, speed, age, yaw, pitch, scale);
        if (glow == null) return;

        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        ITextureObject base = textures.getTexture(BASE);
        // Vanilla calls this model again for the enchantment pass. Emit light only over the actual armor texture.
        if (base == null || GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D) != base.getGlTextureId()) return;
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        boolean wasLit = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean wroteDepth = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        glow.setModelAttributes(this);
        glow.bipedHead.showModel = glow.bipedHeadwear.showModel = false;
        glow.bipedRightLeg.showModel = glow.bipedLeftLeg.showModel = false;
        glow.bipedBody.showModel = bipedBody.showModel;
        glow.bipedRightArm.showModel = bipedRightArm.showModel;
        glow.bipedLeftArm.showModel = bipedLeftArm.showModel;
        try {
            textures.bindTexture(EMISSIVE);
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            glow.render(entity, stride, speed, age, yaw, pitch, scale);
        } finally {
            textures.bindTexture(BASE);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GlStateManager.depthMask(wroteDepth);
            if (wasLit) GlStateManager.enableLighting();
        }
    }

    private static final class PaletteBox extends ModelBox {
        private final TexturedQuad[] faces;

        PaletteBox(ModelRenderer part, float x0, float y0, float z0, float x1, float y1, float z1, int palette) {
            super(part, 0, 0, x0, y0, z0, 0, 0, 0, 0);
            PositionTextureVertex a = vertex(x0, y0, z0), b = vertex(x1, y0, z0);
            PositionTextureVertex c = vertex(x1, y1, z0), d = vertex(x0, y1, z0);
            PositionTextureVertex e = vertex(x0, y0, z1), f = vertex(x1, y0, z1);
            PositionTextureVertex g = vertex(x1, y1, z1), h = vertex(x0, y1, z1);
            int eastOrUp = palette == 0 ? 9 : palette;
            int westOrDown = palette == 1 ? 0 : palette == 2 ? 4 : palette;
            faces = new TexturedQuad[]{
                    quad(eastOrUp, f, b, c, g), quad(westOrDown, a, e, h, d),
                    quad(eastOrUp, f, e, a, b), quad(westOrDown, c, d, h, g),
                    quad(palette, b, a, d, c), quad(palette, e, f, g, h)
            };
        }

        private static PositionTextureVertex vertex(float x, float y, float z) {
            return new PositionTextureVertex(x, y, z, 0, 0);
        }

        private static TexturedQuad quad(int palette, PositionTextureVertex... corners) {
            float u = (palette % 8) * 8 + .25F;
            float v = (palette / 8) * 8 + .25F;
            float u1 = u + 7.50F, v1 = v + 7.50F;
            return new TexturedQuad(new PositionTextureVertex[]{
                    corners[0].setTexturePosition(u1 / 64, v / 64),
                    corners[1].setTexturePosition(u / 64, v / 64),
                    corners[2].setTexturePosition(u / 64, v1 / 64),
                    corners[3].setTexturePosition(u1 / 64, v1 / 64)
            });
        }

        @Override public void render(BufferBuilder buffer, float scale) {
            for (TexturedQuad face : faces) face.draw(buffer, scale);
        }
    }
}
