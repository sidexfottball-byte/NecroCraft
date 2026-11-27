package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntityCreeperMineVisual;

@SideOnly(Side.CLIENT)
final class CreeperMineRenderer extends Render<EntityCreeperMineVisual> {
    CreeperMineRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(EntityCreeperMineVisual bush, double x, double y, double z, float yaw, float partialTicks) {
        bindEntityTexture(bush);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x - .46, y, z - .46);
            GlStateManager.scale(.92F, .78F, .92F);
            Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(Blocks.LEAVES.getDefaultState(), 1);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCreeperMineVisual bush) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
}
