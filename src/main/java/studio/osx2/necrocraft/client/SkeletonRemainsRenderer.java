package studio.osx2.necrocraft.client;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.LairDecor;
import studio.osx2.necrocraft.NecroCraft;

import java.util.Random;

final class SkeletonRemainsRenderer extends TileEntitySpecialRenderer<LairDecor.Remains> {
    static final ResourceLocation SKELETON = new ResourceLocation("textures/entity/skeleton/skeleton.png");
    private static final ResourceLocation FIXTURES = new ResourceLocation(NecroCraft.ID, "textures/blocks/lair_fixtures.png");
    private static final float UNIT = .0625F;
    private static final float[] RADIUS = {1.07F, 1.00F, .90F, .80F, .72F, .63F, .51F, .41F, .27F};
    private static final int[] SKULLS = {8, 8, 7, 7, 6, 6, 5, 4, 3};
    private final ModelSkeleton fragments = new ModelSkeleton();
    private final ModelSkeleton captive = new ModelSkeleton();
    private final ModelRenderer shackles;

    SkeletonRemainsRenderer() {
        fragments.bipedRightLeg.setRotationPoint(0, 0, 0);
        captive.bipedHead.rotateAngleZ = -.28F;
        captive.bipedHead.rotateAngleX = .23F;
        captive.bipedRightArm.rotateAngleZ = 2.57F;
        captive.bipedLeftArm.rotateAngleZ = -2.57F;
        captive.bipedRightArm.rotateAngleX = -.18F;
        captive.bipedLeftArm.rotateAngleX = -.18F;
        captive.bipedRightLeg.rotateAngleZ = .13F;
        captive.bipedLeftLeg.rotateAngleZ = -.20F;
        captive.bipedRightLeg.rotateAngleX = -.22F;

        ModelBase metal = new ModelBase() {};
        metal.textureWidth = metal.textureHeight = 64;
        shackles = new ModelRenderer(metal, 32, 0);
        for (int side : new int[]{-1, 1}) {
            float cuff = side * 9.7F;
            shackles.addBox(cuff - 1.4F, -7.45F, .02F, 3, 2, 3);
            shackles.addBox(cuff - .43F, -11.05F, .95F, 1, 4, 1);
            shackles.addBox(cuff - 1.0F, -12.3F, 1.9F, 2, 2, 2);
            shackles.addBox(cuff - .4F, -10.74F, 2.18F, 1, 3, 1);
        }
    }

    @Override
    public void render(LairDecor.Remains tile, double x, double y, double z, float partial, int destroyStage, float alpha) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + .5, y, z + .5);
            GlStateManager.color(1, 1, 1, 1);
            bindTexture(SKELETON);
            if (tile.heap()) heap(tile.getPos().toLong(), tile.heapSize());
            else {
                EnumFacing face = tile.getWorld().getBlockState(tile.getPos()).getValue(BlockHorizontal.FACING);
                captive(face);
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void heap(long seed, int size) {
        Random random = new Random(seed);
        int layers = size == 1 ? 5 : size == 3 ? 12 : RADIUS.length;
        float width = size == 1 ? .70F : size == 2 ? 1.10F : size == 3 ? 1.37F : .91F;
        float spacing = size == 1 ? .31F : size == 3 ? .49F : size == 2 ? .47F : .37F;
        for (int layer = 0; layer < layers; layer++) {
            int template = Math.round(layer * (RADIUS.length - 1F) / (layers - 1F));
            float radius = RADIUS[template] * width;
            for (int i = 0; i < SKULLS[template]; i++) {
                float angle = i * 360F / SKULLS[template] + 21F * layer;
                double rad = Math.toRadians(angle);
                float x = (float) Math.cos(rad) * radius;
                float z = (float) Math.sin(rad) * radius;
                float y = layer * spacing + (random.nextFloat() - .5F) * .20F;
                float tilt = random.nextFloat() * 56 - 28;
                drawFragment(fragments.bipedHead, x, Math.max(.04F, y), z, (random.nextInt(4) == 0 ? 90 : 270) - angle + tilt, tilt,
                        .85F + random.nextFloat() * .31F);
                drawFragment(fragments.bipedRightLeg, x * .74F, y + .14F, z * .74F, angle, 68 + tilt, 1.17F);
                if ((i & 1) == 0) {
                    drawFragment(fragments.bipedBody, x * .47F, y + .23F, z * .47F, angle + 36, 51 + tilt, 1.09F);
                }
            }
        }
    }

    static void drawFragment(ModelRenderer bone, double x, double y, double z, float yaw, float roll, float scale) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(yaw, 0, 1, 0);
            GlStateManager.rotate(roll, 0, 0, 1);
            GlStateManager.scale(-scale, -scale, scale);
            bone.render(UNIT);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void captive(EnumFacing face) {
        GlStateManager.rotate(180F - face.getHorizontalAngle(), 0, 1, 0);
        GlStateManager.translate(0, 1.48, .27);
        GlStateManager.scale(-.91F, -.91F, .91F);
        captive.bipedHead.render(UNIT);
        captive.bipedBody.render(UNIT);
        captive.bipedRightArm.render(UNIT);
        captive.bipedLeftArm.render(UNIT);
        captive.bipedRightLeg.render(UNIT);
        captive.bipedLeftLeg.render(UNIT);
        bindTexture(FIXTURES);
        shackles.render(UNIT);
    }
}
