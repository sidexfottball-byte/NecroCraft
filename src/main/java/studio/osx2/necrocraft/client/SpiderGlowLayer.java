package studio.osx2.necrocraft.client;

import java.util.function.IntPredicate;
import java.util.function.ToIntFunction;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

final class SpiderGlowLayer<T extends EntityLivingBase> implements LayerRenderer<T> {
    interface EmissiveModel {
        void renderEmissive(EntityLivingBase mob,float step,float speed,float age,float yaw,float pitch,float scale);
    }

    private final ModelBase model;
    private final ResourceLocation texture;
    private final ToIntFunction<T> pose;
    private final IntPredicate charging;
    private final WeakHashMap<T, Pulse> pulses=new WeakHashMap<>();

    private static final class Pulse {
        float at,charge;
    }

    SpiderGlowLayer(ModelBase model,String atlas,ToIntFunction<T> pose,IntPredicate charging) {
        this.model=model;
        this.texture=new ResourceLocation("necrocraft","textures/entity/"+atlas+"_pulse.png");
        this.pose=pose;
        this.charging=charging;
    }

    @Override public void doRenderLayer(T mob,float step,float speed,float partial,float age,float yaw,float pitch,float scale) {
        if(mob.isInvisible() || mob.deathTime>12) return;
        int state=pose.applyAsInt(mob);
        Pulse pulse=pulses.computeIfAbsent(mob,entity->new Pulse());
        float dt=MathHelper.clamp(age-pulse.at,0,4);
        pulse.at=age;
        float goal=charging.test(state>>>8)?1:0;
        pulse.charge+=(goal-pulse.charge)*(1-(float)Math.exp(-.47F*dt));
        float offset=mob.getEntityId()*.87F;
        float slow=.5F+.5F*MathHelper.sin(age*.14F+offset);
        float fast=.5F+.5F*MathHelper.sin(age*.34F+offset);
        float calm=.16F+.30F*slow;
        float power=calm+(.49F+.43F*fast-calm)*pulse.charge;
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        float oldX=OpenGlHelper.lastBrightnessX,oldY=OpenGlHelper.lastBrightnessY;
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        try {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
            GlStateManager.color(.83F,1F,.76F,power);
            if(model instanceof EmissiveModel)
                ((EmissiveModel)model).renderEmissive(mob,step,speed,age,yaw,pitch,scale);
            else model.render(mob,step,speed,age,yaw,pitch,scale);
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,oldX,oldY);
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.color(1,1,1,1);
        }
    }

    @Override public boolean shouldCombineTextures() {return false;}
}
