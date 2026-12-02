package studio.osx2.necrocraft.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.OverflowPendulum;

final class OverflowPendulumRenderer extends Render<OverflowPendulum> {
    OverflowPendulumRenderer(RenderManager manager) {super(manager);}

    @Override public void doRender(OverflowPendulum trap,double x,double y,double z,float yaw,float partial) {
        bindEntityTexture(trap);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x,y+OverflowPendulum.LIFT,z);
            GlStateManager.rotate(-trap.forward().getHorizontalAngle(),0,1,0);
            IBlockState iron=Blocks.IRON_BLOCK.getDefaultState(), stone=Blocks.OBSIDIAN.getDefaultState();
            cuboid(-.21,0,-.21,.42,4+trap.lane(),.42,stone);
            cuboid(-.32,-.13,-.32,.64,.26,.64,iron);
            GlStateManager.rotate(-(float)Math.toDegrees(trap.angle(trap.world.getTotalWorldTime()+partial)),0,0,1);
            cuboid(-.095,-OverflowPendulum.LENGTH,-.095,.19,OverflowPendulum.LENGTH,.19,iron);
            GlStateManager.translate(0,-OverflowPendulum.LENGTH,0);
            cuboid(-.50,-.50,-.50,1,1,1,stone);
            cuboid(-.55,-.37,-.55,1.10,.17,1.10,iron);
            cuboid(-.55,.20,-.55,1.10,.17,1.10,iron);
            for (int angle=0;angle<360;angle+=90) {
                GlStateManager.rotate(90,0,1,0);
                for (double offset:new double[]{-.26,.26}) {
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(offset,-.12,.51);
                    GlStateManager.rotate(45,1,0,0);
                    cuboid(-.13,-.13,-.02,.26,.26,.42,iron);
                    GlStateManager.popMatrix();
                }
            }
        } finally {GlStateManager.popMatrix();}
    }

    private static void cuboid(double x,double y,double z,double w,double h,double d,IBlockState state) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,y,z);
        GlStateManager.scale(w,h,d);
        Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(state,.75F);
        GlStateManager.popMatrix();
    }

    @Override protected ResourceLocation getEntityTexture(OverflowPendulum trap) {return TextureMap.LOCATION_BLOCKS_TEXTURE;}
}
