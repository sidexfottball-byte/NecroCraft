package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntitySpiderQueen;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.QueenPose;

@SideOnly(Side.CLIENT)
final class SpiderQueenRenderer extends RenderLiving<EntitySpiderQueen> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/spider_queen.png");
    private static final ResourceLocation WOUNDS = new ResourceLocation(NecroCraft.ID, "textures/entity/spider_queen_wounds.png");
    private static final ResourceLocation EYES = new ResourceLocation(NecroCraft.ID, "textures/entity/spider_queen_eyes.png");

    SpiderQueenRenderer(RenderManager manager) {
        super(manager, new SpiderQueenModel(), 1.8F);
        addLayer(new LayerRenderer<EntitySpiderQueen>() {
            @Override
            public void doRenderLayer(EntitySpiderQueen queen, float stride, float locomotion, float partial,
                                      float age, float yaw, float pitch, float scale) {
                if (queen.isInvisible() || queen.deathTime >= 18) return;
                drawWounds(queen, stride, locomotion, age, yaw, pitch, scale);
                bindTexture(EYES);
                float x = OpenGlHelper.lastBrightnessX, y = OpenGlHelper.lastBrightnessY;
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                GlStateManager.depthMask(false);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
                try {
                    float fade = 1 - queen.deathTime / 18F;
                    float pulse = queen.getHealth() <= queen.getMaxHealth() * .25F
                            ? .72F + .28F * (float) Math.sin(age * .31F) : .2F;
                    SpiderQueenModel model = (SpiderQueenModel) getMainModel();
                    GlStateManager.color(1, 1, 1, fade * pulse);
                    model.abdomenGlow(scale);
                    GlStateManager.color(1, 1, 1, fade);
                    model.eyes(scale);
                } finally {
                    GlStateManager.color(1, 1, 1, 1);
                    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, x, y);
                    GlStateManager.depthMask(true);
                    GlStateManager.disableBlend();
                }
                if (queen.pose() == QueenPose.ACID_CHARGE && queen.poseDuration() > 0) {
                    ((SpiderQueenModel) getMainModel()).chargingAcid(scale, queen.poseAge(partial) / queen.poseDuration(), age);
                }
            }

            @Override public boolean shouldCombineTextures() { return false; }
        });
    }

    private void drawWounds(EntitySpiderQueen queen, float stride, float locomotion, float age, float yaw, float pitch, float scale) {
        if (queen.isSummonedQueen()) return;
        float missing = 1F - queen.getHealth() / queen.getMaxHealth();
        float opacity = MathHelper.clamp((missing - .12F) / .83F, 0, 1);
        if (opacity <= .12F) return;
        bindTexture(WOUNDS);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_EQUAL);
        try {
            GlStateManager.color(1, 1, 1, opacity);
            getMainModel().render(queen, stride, locomotion, age, yaw, pitch, scale);
        } finally {
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    @Override
    public void doRender(EntitySpiderQueen queen, double x, double y, double z, float yaw, float partial) {
        if (queen.pose() != QueenPose.COCOON && !queen.isInvisible()) super.doRender(queen, x, y, z, yaw, partial);
    }

    @Override
    protected void preRenderCallback(EntitySpiderQueen queen, float partial) {
        float scale = queen.squeezed() ? .57F : 2.25F;
        GlStateManager.scale(scale, scale, scale);
    }

    @Override protected float getDeathMaxRotation(EntitySpiderQueen queen) { return 0; }

    @Override protected ResourceLocation getEntityTexture(EntitySpiderQueen entity) { return TEXTURE; }
}
