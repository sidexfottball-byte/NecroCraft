package studio.osx2.necrocraft.client;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.LairDecor;
import studio.osx2.necrocraft.PumpValveTile;

final class PumpValveRenderer extends TileEntitySpecialRenderer<PumpValveTile> {
    private ItemStack wheel;

    @Override public void render(PumpValveTile tile, double x, double y, double z, float partial,
                                 int destroyStage, float alpha) {
        IBlockState state = tile.getWorld().getBlockState(tile.getPos());
        if (state.getBlock() != LairDecor.PLAGUE_VALVE) return;
        RenderItem items = Minecraft.getMinecraft().getRenderItem();
        ModelManager models = items.getItemModelMesher().getModelManager();
        IBakedModel model = models.getModel(LairDecor.Models.VALVE_WHEEL);
        if (model == models.getMissingModel()) return;
        if (wheel == null) wheel = new ItemStack(LairDecor.PLAGUE_VALVE);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + .5, y + .5, z + .5);
            switch (state.getValue(BlockHorizontal.FACING)) {
                case EAST: GlStateManager.rotate(-90, 0, 1, 0); break;
                case SOUTH: GlStateManager.rotate(180, 0, 1, 0); break;
                case WEST: GlStateManager.rotate(90, 0, 1, 0); break;
                default: break;
            }
            GlStateManager.rotate(tile.angle(partial), 0, 0, 1);
            GlStateManager.color(1, 1, 1, 1);
            items.renderItem(wheel, model);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.bindTexture(previousTexture);
        }
    }
}
