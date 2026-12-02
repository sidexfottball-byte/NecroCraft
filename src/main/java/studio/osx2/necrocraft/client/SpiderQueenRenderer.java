package studio.osx2.necrocraft.client;

import net.minecraft.entity.Entity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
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
import studio.osx2.necrocraft.QueenVariant;

@SideOnly(Side.CLIENT)
final class SpiderQueenRenderer extends RenderLiving<EntitySpiderQueen> {
    private static final Skin[] SKINS = createSkins();
    private static final ResourceLocation SHELL_WOUNDS =
            new ResourceLocation(NecroCraft.ID, "textures/entity/spider_queen_shell_wounds.png");
    private static final IBlockState DORMANT_STONE=Blocks.GRAVEL.getDefaultState();

    private static Skin[] createSkins() {
        QueenVariant[] variants = QueenVariant.values();
        Skin[] skins = new Skin[variants.length];
        for (QueenVariant variant : variants) {
            skins[variant.ordinal()] = new Skin(variant == QueenVariant.CRIMSON ? "" : "_" + variant.id);
        }
        return skins;
    }

    private static final class Skin {
        final ResourceLocation body, emissive, wounds, shell, shellEmissive;

        Skin(String suffix) {
            String path = "textures/entity/spider_queen" + suffix;
            body = new ResourceLocation(NecroCraft.ID, path + ".png");
            emissive = new ResourceLocation(NecroCraft.ID, path + "_eyes.png");
            wounds = new ResourceLocation(NecroCraft.ID, path + "_wounds.png");
            shell = new ResourceLocation(NecroCraft.ID, path + "_shell.png");
            shellEmissive = new ResourceLocation(NecroCraft.ID, path + "_shell_emissive.png");
        }
    }

    SpiderQueenRenderer(RenderManager manager) {
        super(manager, new SpiderQueenModel(), 1.8F);
        addLayer(new LayerRenderer<EntitySpiderQueen>() {
            @Override
            public void doRenderLayer(EntitySpiderQueen queen, float stride, float locomotion, float partial,
                                      float age, float yaw, float pitch, float scale) {
                if (renderOutlines) return;
                SpiderQueenModel model = (SpiderQueenModel) getMainModel();
                QueenVariant variant = queen.variant();
                Skin skin = SKINS[variant.ordinal()];
                boolean eyesOnly = queen.isInvisible();
                if (!eyesOnly) drawWounds(queen, model, scale, skin);
                drawGlow(queen, model, variant, skin, scale, age, eyesOnly);
                if (!eyesOnly && queen.pose() == QueenPose.ACID_CHARGE && queen.poseDuration() > 0) {
                    model.chargingAcid(scale, queen.poseAge(partial) / queen.poseDuration(), age);
                }
                if (!eyesOnly && queen.pose() == QueenPose.WALL_SPIT && queen.poseAge(partial)<16) {
                    model.chargingAcid(scale, queen.poseAge(partial) / 16, age);
                }
            }

            @Override public boolean shouldCombineTextures() { return false; }
        });
    }

    private void drawGlow(EntitySpiderQueen queen, SpiderQueenModel model, QueenVariant variant,
                          Skin skin, float scale, float age, boolean eyesOnly) {
        bindTexture(skin.emissive);
        float x = OpenGlHelper.lastBrightnessX, y = OpenGlHelper.lastBrightnessY;
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        if (eyesOnly) GlStateManager.enableCull();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        try {
            float fade = 1F - (float) queen.deathTime / SpiderQueenModel.COLLAPSE_TICKS;
            float pulse = 1F;
            if (variant != QueenVariant.ABYSS) {
                pulse = queen.getHealth() <= queen.getMaxHealth() * .25F
                        ? .72F + .28F * MathHelper.sin(age * .31F)
                        : variant == QueenVariant.CRIMSON ? .2F : .46F + .14F * MathHelper.sin(age * .17F);
                GlStateManager.color(1, 1, 1, fade * pulse);
                model.abdomenGlow(scale);
            }
            GlStateManager.color(1, 1, 1, fade);
            model.eyes(scale);
            if (!eyesOnly) {
                bindTexture(skin.shellEmissive);
                GlStateManager.color(1, 1, 1, fade * (variant == QueenVariant.ABYSS ? .52F : .64F + pulse * .36F));
                model.renderSilhouette(variant, scale, true);
            }
        } finally {
            GlStateManager.color(1, 1, 1, 1);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, x, y);
            if (eyesOnly) GlStateManager.disableCull();
            GlStateManager.enableLighting();
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
        }
    }

    private void drawWounds(EntitySpiderQueen queen, SpiderQueenModel model, float scale, Skin skin) {
        if (queen.isSummonedQueen()) return;
        float missing = 1F - queen.getHealth() / queen.getMaxHealth();
        float opacity = MathHelper.clamp((missing - .12F) / .83F, 0, 1);
        if (opacity <= .12F) return;
        bindTexture(skin.wounds);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_EQUAL);
        try {
            GlStateManager.color(1, 1, 1, opacity);
            model.renderBody(queen, scale);
            bindTexture(SHELL_WOUNDS);
            model.renderSilhouette(queen.variant(), scale, false);
        } finally {
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    @Override
    public void doRender(EntitySpiderQueen queen, double x, double y, double z, float yaw, float partial) {
        if (queen.blackoutHidden()) return;
        QueenPose pose = queen.pose();
        if (pose == QueenPose.COCOON || pose == QueenPose.STONE_HIDDEN || pose == QueenPose.STONE_VEIL
                || queen.deathTime >= SpiderQueenModel.COLLAPSE_TICKS) return;
        float progress = MathHelper.clamp(queen.poseAge(partial) / (float) Math.max(1, queen.poseDuration()), 0, 1);
        if (pose == QueenPose.STONE_ROLL || pose == QueenPose.STONE_CURL && progress >= .83F) {
            float age = pose == QueenPose.STONE_ROLL ? queen.poseAge(partial) : 0;
            float closure = pose == QueenPose.STONE_ROLL ? 1 : smooth((progress - .83F) / .17F);
            StoneQueenRollRenderer.render(x, y, z, yaw, age, closure);
            return;
        }
        if (pose == QueenPose.STONE_DORMANT) {
            renderStoneFloor(x, y, z);
            return;
        }
        if (pose == QueenPose.STONE_WAKE) {
            float rise = QueenPose.stoneRise(queen.poseAge(partial), QueenPose.STONE_WAKE_THROW - 3);
            if (rise < .82F) renderStoneFloor(x, y - .38F * rise, z);
            y -= 2.80 * (1 - rise);
        }
        if (pose == QueenPose.STONE_DIG) y -= 2.75 * smooth(progress);
        if (pose == QueenPose.STONE_EMERGE)
            y -= 2.75 * (1 - QueenPose.stoneRise(queen.poseAge(partial), QueenPose.STONE_EMERGE_HIT + 1));
        if (queen.isInvisible() && (queen.variant() != QueenVariant.ABYSS || renderOutlines)) return;
        super.doRender(queen, x, y, z, yaw, partial);
    }

    private void renderStoneFloor(double x, double y, double z) {
        bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x - 2.5, y - .12, z - 2.5);
            GlStateManager.scale(1, .128, 1);
            for (int row = 0; row < 5; row++) {
                for (int column = 0; column < 5; column++) {
                    if ((column == 0 || column == 4) && (row == 0 || row == 4)) continue;
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(column, 0, row);
                    Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(DORMANT_STONE, .80F);
                    GlStateManager.popMatrix();
                }
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static float smooth(float progress) {
        float t = MathHelper.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override
    protected void renderModel(EntitySpiderQueen queen, float stride, float speed, float age,
                               float yaw, float pitch, float scale) {
        // Vanilla can reveal a translucent body to teammates. Shadowed Abyss Queens only get the eye layer.
        if (queen.isInvisible()) return;
        super.renderModel(queen, stride, speed, age, yaw, pitch, scale);
        QueenVariant variant = queen.variant();
        bindTexture(SKINS[variant.ordinal()].shell);
        ((SpiderQueenModel) getMainModel()).renderSilhouette(variant, scale, false);
    }

    @Override
    public void doRenderShadowAndFire(Entity entity, double x, double y, double z, float yaw, float partial) {
        EntitySpiderQueen queen = (EntitySpiderQueen) entity;
        if (!queen.isInvisible() && queen.pose() != QueenPose.COCOON && queen.pose() != QueenPose.STONE_DORMANT
                && queen.deathTime < SpiderQueenModel.COLLAPSE_TICKS) {
            super.doRenderShadowAndFire(queen, x, y, z, yaw, partial);
        }
    }

    @Override protected boolean canRenderName(EntitySpiderQueen queen) {
        return !queen.isInvisible() && !queen.isDecoy() && super.canRenderName(queen);
    }

    @Override protected void renderLeash(EntitySpiderQueen queen, double x, double y, double z, float yaw, float partial) {
        if (!queen.isInvisible() && !queen.isDecoy()) super.renderLeash(queen, x, y, z, yaw, partial);
    }

    @Override
    protected void preRenderCallback(EntitySpiderQueen queen, float partial) {
        float scale = queen.squeezed() ? .57F : 2.25F;
        GlStateManager.scale(scale, scale, scale);
    }

    @Override protected float getDeathMaxRotation(EntitySpiderQueen queen) { return 0; }

    @Override protected ResourceLocation getEntityTexture(EntitySpiderQueen entity) {
        return SKINS[entity.variant().ordinal()].body;
    }
}
