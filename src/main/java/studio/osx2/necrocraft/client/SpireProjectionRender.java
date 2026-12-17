package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import studio.osx2.necrocraft.SpireProjection;
import studio.osx2.necrocraft.NecroCraft;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

public final class SpireProjectionRender extends Render<SpireProjection> {
    private final ModelBiped model=new ModelBiped();
    private static final ResourceLocation SKIN=new ResourceLocation(NecroCraft.ID,"textures/entity/spire_projection.png");
    public SpireProjectionRender(RenderManager manager) {super(manager);}
    @Override protected ResourceLocation getEntityTexture(SpireProjection e) {return SKIN;}
    @Override public void doRender(SpireProjection e,double x,double y,double z,float yaw,float dt) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,y+1.50,z);
        GlStateManager.rotate(180-yaw,0,1,0);GlStateManager.scale(-1,-1,1);
        bindEntityTexture(e);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);GlStateManager.disableLighting();
        GlStateManager.color(.26f,.96f,.80f,.58f);
        model.isSneak=e.isSneaking();
        double dx=e.posX-e.prevPosX,dz=e.posZ-e.prevPosZ;
        float stride=(float)Math.min(1,Math.sqrt(dx*dx+dz*dz)*6);
        model.render(e,(e.ticksExisted+dt)*.67f,stride,e.ticksExisted+dt,0,e.rotationPitch,.0625f);
        GlStateManager.color(1,1,1,1);GlStateManager.enableLighting();GlStateManager.depthMask(true);GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
