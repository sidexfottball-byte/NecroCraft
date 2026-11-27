package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelCow;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntityCowPhantom;

@SideOnly(Side.CLIENT)
final class CowPhantomRenderer extends Render<EntityCowPhantom> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/cow/cow.png");
    private final ModelCow model = new ModelCow();

    CowPhantomRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(EntityCowPhantom cow, double x, double y, double z, float yaw, float partialTicks) {
        bindEntityTexture(cow);
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(.66F, .43F, .90F, .55F);
        try {
            GlStateManager.translate(x, y + 1.5, z);
            GlStateManager.rotate(180 - yaw, 0, 1, 0);
            GlStateManager.scale(-1, -1, 1);
            float age = cow.ticksExisted + partialTicks;
            model.render(cow, age * 1.3F, 1, age, 0, 0, .0625F);
        } finally {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCowPhantom cow) { return TEXTURE; }
}
