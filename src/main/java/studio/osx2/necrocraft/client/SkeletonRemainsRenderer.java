package studio.osx2.necrocraft.client;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.LairDecor;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.InfectedSwamp;

import java.util.Random;

final class SkeletonRemainsRenderer extends TileEntitySpecialRenderer<LairDecor.Remains> {
    static final ResourceLocation SKELETON = new ResourceLocation("textures/entity/skeleton/skeleton.png");
    private static final ResourceLocation FIXTURES = new ResourceLocation(NecroCraft.ID, "textures/blocks/lair_fixtures.png");
    private static final ResourceLocation STEVE = new ResourceLocation("textures/entity/steve.png");
    private static final float UNIT = .0625F;
    private static final float[] RADIUS = {1.07F, 1.00F, .90F, .80F, .72F, .63F, .51F, .41F, .27F};
    private static final int[] SKULLS = {8, 8, 7, 7, 6, 6, 5, 4, 3};
    private final ModelSkeleton fragments = new ModelSkeleton();
    private final ModelSkeleton captive = new ModelSkeleton();
    private final ModelSkeleton webbound = new ModelSkeleton();
    private final ModelSkeleton slumped = new ModelSkeleton(), hanging = new ModelSkeleton(), seated = new ModelSkeleton();
    private final ModelPlayer trousers = new ModelPlayer(0,false);
    private final ModelRenderer shackles;
    private final ModelRenderer lowCuffs, raisedCuffs;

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
        webbound.bipedHead.rotateAngleX=.29F;
        webbound.bipedHead.rotateAngleZ=-.18F;
        webbound.bipedRightArm.rotateAngleX=-.36F;
        webbound.bipedRightArm.rotateAngleZ=.31F;
        webbound.bipedLeftArm.rotateAngleZ=-.48F;
        webbound.bipedLeftLeg.rotateAngleX=-.27F;
        webbound.bipedRightLeg.rotateAngleZ=.18F;
        slumped.bipedHead.rotateAngleX=.53F;
        slumped.bipedHead.rotateAngleZ=.26F;
        slumped.bipedRightArm.rotateAngleZ=.58F;
        slumped.bipedLeftArm.rotateAngleZ=-.43F;
        slumped.bipedLeftLeg.rotateAngleX=-.55F;
        slumped.bipedRightLeg.rotateAngleZ=.17F;
        hanging.bipedHead.rotateAngleX=.34F;
        hanging.bipedHead.rotateAngleZ=-.19F;
        hanging.bipedRightArm.rotateAngleZ=2.81F;
        hanging.bipedLeftArm.rotateAngleZ=-2.69F;
        hanging.bipedLeftLeg.rotateAngleX=-.27F;
        hanging.bipedRightLeg.rotateAngleZ=.24F;
        seated.bipedHead.rotateAngleX=.62F;
        seated.bipedHead.rotateAngleZ=-.28F;
        seated.bipedRightArm.rotateAngleX=-.77F;
        seated.bipedRightArm.rotateAngleZ=.17F;
        seated.bipedLeftArm.rotateAngleX=-.47F;
        seated.bipedLeftArm.rotateAngleZ=-.22F;
        trousers.bipedRightLeg.rotateAngleX=-1.44F;
        trousers.bipedLeftLeg.rotateAngleX=-1.40F;
        trousers.bipedRightLeg.rotateAngleY=.12F;
        trousers.bipedLeftLeg.rotateAngleY=-.18F;

        ModelBase metal = new ModelBase() {};
        metal.textureWidth = metal.textureHeight = 64;
        shackles = new ModelRenderer(metal, 32, 0);
        lowCuffs = new ModelRenderer(metal,32,0);
        raisedCuffs = new ModelRenderer(metal,32,0);
        for (int side : new int[]{-1, 1}) {
            float cuff = side * 9.7F;
            shackles.addBox(cuff - 1.4F, -7.45F, .02F, 3, 2, 3);
            shackles.addBox(cuff - .43F, -11.05F, .95F, 1, 4, 1);
            shackles.addBox(cuff - 1.0F, -12.3F, 1.9F, 2, 2, 2);
            shackles.addBox(cuff - .4F, -10.74F, 2.18F, 1, 3, 1);
            float low=side*(side<0 ? 9.4F : 10.2F);
            lowCuffs.addBox(low-1.5F,11,-1.4F,3,2,3);
            lowCuffs.addBox(low-.5F,11,1.4F,1,1,6);
            lowCuffs.addBox(low-1F,10.5F,7,2,2,1);
            float high=side*(side<0 ? 8.3F : 9.4F);
            raisedCuffs.addBox(high-1.5F,-8.4F,-1.4F,3,2,3);
            raisedCuffs.addBox(high-.5F,-13.2F,.2F,1,5,1);
            raisedCuffs.addBox(high-1F,-14.2F,.7F,2,2,5);
        }
    }

    @Override
    public void render(LairDecor.Remains tile, double x, double y, double z, float partial, int destroyStage, float alpha) {
        if(tile.getWorld()==null || tile.isInvalid()) return;
        net.minecraft.block.state.IBlockState state=tile.getWorld().getBlockState(tile.getPos());
        if(!state.getBlock().hasTileEntity(state) || !tile.heap() && !state.getPropertyKeys().contains(BlockHorizontal.FACING)) return;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + .5, y, z + .5);
            GlStateManager.color(1, 1, 1, 1);
            bindTexture(SKELETON);
            if (tile.heap()) heap(tile.getPos().toLong(), tile.heapSize());
            else {
                EnumFacing face = state.getValue(BlockHorizontal.FACING);
                boolean web=tile.pose()==0 && tile.getWorld().getBiome(tile.getPos()) instanceof InfectedSwamp;
                captive(face,tile.pose(),web);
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

    private static void torso(ModelSkeleton model) {
        model.bipedHead.render(UNIT);
        model.bipedBody.render(UNIT);
        model.bipedRightArm.render(UNIT);
        model.bipedLeftArm.render(UNIT);
    }

    private void captive(EnumFacing face,int pose,boolean web) {
        GlStateManager.rotate(180F - face.getHorizontalAngle(), 0, 1, 0);
        if (pose==3) {
            GlStateManager.translate(0,.90,.29);
            GlStateManager.scale(-.94F,-.94F,.94F);
            GlStateManager.color(.72F,.79F,.57F,1);
            torso(seated);
            GlStateManager.color(1,1,1,1);
            bindTexture(STEVE);
            trousers.bipedRightLeg.render(UNIT);
            trousers.bipedLeftLeg.render(UNIT);
            return;
        }
        GlStateManager.translate(0,pose==1 ? 1.23 : 1.48,pose==0 ? .27 : .19);
        GlStateManager.scale(-.91F, -.91F, .91F);
        ModelSkeleton model=web ? webbound : pose==1 ? slumped : pose==2 ? hanging : captive;
        torso(model);
        model.bipedRightLeg.render(UNIT);
        model.bipedLeftLeg.render(UNIT);
        if(web) return;
        bindTexture(FIXTURES);
        (pose==1 ? lowCuffs : pose==2 ? raisedCuffs : shackles).render(UNIT);
    }
}
