package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityShadowDouble;

final class ShadowDoubleRenderer extends RenderLiving<EntityShadowDouble> {
    private static final ResourceLocation SKIN = new ResourceLocation("textures/entity/steve.png");
    ShadowDoubleRenderer(RenderManager manager) { super(manager, new ModelPlayer(0, false), 0); }
    @Override protected ResourceLocation getEntityTexture(EntityShadowDouble entity) { return SKIN; }
    @Override protected void renderModel(EntityShadowDouble entity,float limb,float amount,float age,float yaw,float pitch,float scale) {
        bindEntityTexture(entity);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770,771,1,0);
        float wear = 1 - entity.getHealth()/entity.getMaxHealth();
        GlStateManager.color(.19F + .19F*wear,.11F,.39F + .25F*wear,(float)(.8*RuneGeometry.smooth(age/9)));
        mainModel.render(entity,limb,amount,age,yaw,pitch,scale);
        GlStateManager.color(1,1,1,1);
        GlStateManager.disableBlend();
    }
    @Override protected void preRenderCallback(EntityShadowDouble entity,float partial) {
        double rise=RuneGeometry.smooth((entity.ticksExisted+partial)/11);
        GlStateManager.scale(.83+.17*rise,.13+.87*rise,.83+.17*rise);
    }
}
