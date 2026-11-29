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
import studio.osx2.necrocraft.QueenVariant;

import java.util.EnumMap;

public final class QueenChestModel extends ModelBiped {
    private final ResourceLocation base;
    private final ResourceLocation emissive;
    private final String armorTexture;
    private final QueenChestModel glow;
    private final ModelRenderer rightGuard, leftGuard;
    private final int motif;

    public static ModelBiped wornModel(QueenVariant variant) { return Holder.model(variant); }

    public static String armorTexture(QueenVariant variant) { return Holder.model(variant).armorTexture; }

    private static final class Holder {
        private static final EnumMap<QueenVariant, QueenChestModel> WORN = new EnumMap<>(QueenVariant.class);

        static QueenChestModel model(QueenVariant variant) {
            return WORN.computeIfAbsent(variant, QueenChestModel::new);
        }
    }

    private QueenChestModel(QueenVariant variant) {
        this("textures/models/armor/queen_" + (variant == QueenVariant.CRIMSON ? "" : variant.id + "_") + "chitin", variant.ordinal());
    }

    private QueenChestModel(String path, int motif) {
        this(new ResourceLocation(NecroCraft.ID, path + "_layer_1.png"),
                new ResourceLocation(NecroCraft.ID, path + "_emissive.png"), false, motif);
    }

    private QueenChestModel(ResourceLocation base, ResourceLocation emissive, boolean glowPass, int motif) {
        super(0, 0, 64, 64);
        for (ModelRenderer part : new ModelRenderer[]{bipedBody, bipedRightArm, bipedLeftArm}) part.cubeList.clear();
        this.base = base;
        this.emissive = emissive;
        this.armorTexture = base.toString();
        this.motif = motif;
        this.rightGuard = new ModelRenderer(this, "Right guard hinge");
        this.leftGuard = new ModelRenderer(this, "Left guard hinge");
        bipedRightArm.addChild(rightGuard);
        bipedLeftArm.addChild(leftGuard);
        QueenChestGeometry.addTo(this, glowPass);
        glow = glowPass ? null : new QueenChestModel(base, emissive, true, motif);
    }

    ModelRenderer guard(int side) { return side < 0 ? rightGuard : leftGuard; }

    @Override
    public void setRotationAngles(float stride, float speed, float age, float yaw, float pitch, float scale, Entity entity) {
        super.setRotationAngles(stride,speed,age,yaw,pitch,scale,entity);
        float time = age + (entity.getEntityId() & 15);
        rightGuard.rotateAngleZ = QueenGearMotion.guardOut(bipedRightArm.rotateAngleX,time);
        leftGuard.rotateAngleZ = -QueenGearMotion.guardOut(bipedLeftArm.rotateAngleX,time);
    }

    void plate(ModelRenderer root, String name, float px, float py, float pz,
               float width, float height, float depth, float foot, float rotation, int palette) {
        ModelRenderer cuboid = new ModelRenderer(this, name);
        cuboid.setRotationPoint(px, py, pz);
        cuboid.rotateAngleZ = (float) Math.toRadians(rotation);
        cuboid.cubeList.add(new PaletteBox(cuboid, width, height, depth, foot, palette));
        root.addChild(cuboid);
    }

    @Override
    public void render(Entity entity, float stride, float speed, float age, float yaw, float pitch, float scale) {
        super.render(entity, stride, speed, age, yaw, pitch, scale);
        if (glow == null) return;

        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        ITextureObject bound = textures.getTexture(base);
        // Vanilla calls this model again for the enchantment pass. Emit light only over the actual armor texture.
        if (bound == null || GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D) != bound.getGlTextureId()) return;
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        boolean wasLit = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean wroteDepth = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        glow.setModelAttributes(this);
        glow.bipedHead.showModel = glow.bipedHeadwear.showModel = false;
        glow.bipedRightLeg.showModel = glow.bipedLeftLeg.showModel = false;
        glow.bipedBody.showModel = bipedBody.showModel;
        glow.bipedRightArm.showModel = bipedRightArm.showModel;
        glow.bipedLeftArm.showModel = bipedLeftArm.showModel;
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT);
        try {
            textures.bindTexture(emissive);
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            float pulse = QueenGearMotion.chestGlow(age + (entity.getEntityId() & 15), motif);
            GL11.glColor4f(pulse,pulse,pulse,1);
            glow.render(entity, stride, speed, age, yaw, pitch, scale);
        } finally {
            GL11.glPopAttrib();
            textures.bindTexture(base);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GlStateManager.depthMask(wroteDepth);
            if (wasLit) GlStateManager.enableLighting();
        }
    }

    private static final class PaletteBox extends ModelBox {
        private final TexturedQuad[] faces;

        PaletteBox(ModelRenderer part, float width, float height, float depth, float foot, int palette) {
            super(part, 0, 0, 0, 0, 0, 0, 0, 0, 0);
            float x = width * .5F, y = height * .5F, z = depth * .5F;
            float tip = x * foot;
            PositionTextureVertex a = vertex(-x, -y, -z), b = vertex(x, -y, -z);
            PositionTextureVertex c = vertex(tip, y, -z), d = vertex(-tip, y, -z);
            PositionTextureVertex e = vertex(-x, -y, z), f = vertex(x, -y, z);
            PositionTextureVertex g = vertex(tip, y, z), h = vertex(-tip, y, z);
            int crown = palette == 0 ? 9 : palette == 4 ? 0 : palette;
            int hem = palette == 1 || palette == 9 ? 0 : palette == 2 ? 3 : palette;
            faces = new TexturedQuad[]{
                    quad(hem, f, b, c, g), quad(hem, a, e, h, d),
                    quad(crown, f, e, a, b), quad(hem, c, d, h, g),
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
