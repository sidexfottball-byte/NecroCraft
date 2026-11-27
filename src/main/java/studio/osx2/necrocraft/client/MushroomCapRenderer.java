package studio.osx2.necrocraft.client;

import net.minecraft.block.BlockHugeMushroom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntityMushroomCap;

@SideOnly(Side.CLIENT)
final class MushroomCapRenderer extends Render<EntityMushroomCap> {
    MushroomCapRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(EntityMushroomCap cap, double x, double y, double z, float yaw, float partialTicks) {
        bindEntityTexture(cap);
        GlStateManager.pushMatrix();
        try {
            float width = cap.radius() * 2;
            GlStateManager.translate(x - width / 2, y + .01, z - width / 2);
            GlStateManager.scale(width, .14F, width);
            Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(
                    Blocks.RED_MUSHROOM_BLOCK.getDefaultState().withProperty(BlockHugeMushroom.VARIANT,
                            BlockHugeMushroom.EnumType.ALL_OUTSIDE), 1);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityMushroomCap cap) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
}
