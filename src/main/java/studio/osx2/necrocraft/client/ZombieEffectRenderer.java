package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntityZombieEffect;

@SideOnly(Side.CLIENT)
final class ZombieEffectRenderer extends Render<EntityZombieEffect> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/zombie/zombie.png");
    private final ModelZombie model = new ModelZombie();

    ZombieEffectRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(EntityZombieEffect effect, double x, double y, double z, float yaw, float partialTicks) {
        bindEntityTexture(effect);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(180 - yaw, 0, 1, 0);
            if (effect.kind() == EntityZombieEffect.CORPSE) {
                GlStateManager.translate(0, .22, 0);
                GlStateManager.rotate(90, 1, 0, 0);
                GlStateManager.scale(-1, -1, 1);
                model.render(effect, 0, 0, 0, 0, 0, .0625F);
            } else {
                boolean fromGround = effect.kind() == EntityZombieEffect.GRAVE_HAND;
                GlStateManager.translate(.30, fromGround ? -.20 : 0, 0);
                GlStateManager.rotate(fromGround ? 180 : 90, 1, 0, 0);
                model.bipedRightArm.rotateAngleX = 0;
                model.bipedRightArm.rotateAngleY = 0;
                model.bipedRightArm.rotateAngleZ = 0;
                model.bipedRightArm.render(.0625F);
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityZombieEffect effect) { return TEXTURE; }
}
