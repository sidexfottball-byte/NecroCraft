package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelPig;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntityPigRollVisual;

@SideOnly(Side.CLIENT)
final class PigRollRenderer extends Render<EntityPigRollVisual> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/pig/pig.png");
    private final ModelPig model = new ModelPig();

    PigRollRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(EntityPigRollVisual pig, double x, double y, double z, float yaw, float partialTicks) {
        bindEntityTexture(pig);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y + .47, z);
            GlStateManager.rotate(180 - yaw, 0, 1, 0);
            GlStateManager.rotate((pig.ticksExisted + partialTicks) * -58, 1, 0, 0);
            GlStateManager.translate(0, 1.03, 0);
            GlStateManager.scale(-1, -1, 1);
            model.render(pig, 0, 0, 0, 0, 0, .0625F);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityPigRollVisual pig) { return TEXTURE; }
}
