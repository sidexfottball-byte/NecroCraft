package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelSpider;
import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.QueenMarker;

final class QueenMarkerRenderer extends Render<QueenMarker> {
    static final float LOOT_HEIGHT = 2.04F, LOOT_WIDTH = 1.32F;
    static final float BROOD_HEIGHT = 1.13F, BROOD_WIDTH = .66F;
    private static final ResourceLocation HATCHLING_TEXTURE = new ResourceLocation("textures/entity/spider/cave_spider.png");
    private static final ResourceLocation SPIDER_TEXTURE = new ResourceLocation("textures/entity/spider/spider.png");
    private static final ModelSkeleton REMAINS = new ModelSkeleton();
    private final ModelSpider hatchling = new ModelSpider();

    QueenMarkerRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(QueenMarker marker, double x, double y, double z, float yaw, float partial) {
        if (!marker.isThread()) {
            renderCocoon(marker, x, y, z, partial);
            return;
        }
        if (marker.origin() == null || marker.end() == null) return;
        bindEntityTexture(marker);
        GlStateManager.pushMatrix();
        try {
            float size = .54F;
            float height = .52F;
            GlStateManager.translate(x, y + .35F - height / 2, z);
            GlStateManager.rotate(45, 0, 1, 0);
            GlStateManager.translate(-size / 2, 0, -size / 2);
            GlStateManager.scale(size, height, size);
            Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(Blocks.WEB.getDefaultState(), .92F);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void renderCocoon(QueenMarker marker, double x, double y, double z, float partial) {
        boolean healing = marker.isHealing();
        boolean loot = marker.isLootCocoon();
        float progress = healing ? 0 : marker.hatchProgress(partial);
        float split = MathHelper.clamp((progress - .23F) / .65F, 0, 1);
        float emergence = MathHelper.clamp((progress - .50F) / .50F, 0, 1);
        float age = marker.ticksExisted + partial;
        float tremor = progress * (1 - split) * MathHelper.sin(age * 2.1F);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate((marker.getEntityId() & 15) * 22.5F, 0, 1, 0);
            if (!healing && marker.canHatch() && emergence > 0) renderHatchling(marker, age, emergence);
            if (loot) drawBones();
            GlStateManager.translate(tremor * .06F, 0, 0);
            float height = healing ? 5.28F : loot ? LOOT_HEIGHT : BROOD_HEIGHT;
            float width = healing ? 3.04F : loot ? LOOT_WIDTH : BROOD_WIDTH;
            GlStateManager.scale(width, height, width);
            float light = .63F + .37F * marker.getBrightness();
            HealingCocoonMesh.render(healing, marker.hitsTaken(), split, marker.anchorHeight() / height,
                    light, marker.getEntityId() & 15);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    static void drawBones() {
        Minecraft.getMinecraft().getTextureManager().bindTexture(SkeletonRemainsRenderer.SKELETON);
        SkeletonRemainsRenderer.drawFragment(REMAINS.bipedHead, .41, .50, -.58, 26, 32, .86F);
        SkeletonRemainsRenderer.drawFragment(REMAINS.bipedRightArm, -.50, .39, .05, -34, 54, .82F);
    }

    private void renderHatchling(QueenMarker marker, float age, float emergence) {
        boolean cave = marker.caveHatchling();
        bindTexture(cave ? HATCHLING_TEXTURE : SPIDER_TEXTURE);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0, .68F + emergence * (cave ? .93F : 1.09F), .1F * emergence);
            GlStateManager.rotate(35F - emergence * 55F, 1, 0, 0);
            float scale = cave ? .66F : .66F + .26F * emergence;
            GlStateManager.scale(-scale, -scale, scale);
            hatchling.render(marker, age * 2.25F, .85F, age, 0, -22F, .0625F);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    @Override protected ResourceLocation getEntityTexture(QueenMarker marker) {
        return TextureMap.LOCATION_BLOCKS_TEXTURE;
    }
}
