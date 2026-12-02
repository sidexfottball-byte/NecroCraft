package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntityScorpionSpider;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class ScorpionVenomOverlay extends Gui {
    private static final ScorpionVenomOverlay OVERLAY=new ScorpionVenomOverlay();

    private static float strength(float partial) {
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.player==null || !mc.player.isEntityAlive()) return 0;
        PotionEffect effect=mc.player.getActivePotionEffect(MobEffects.NAUSEA);
        if(effect==null || effect.getAmplifier()!=EntityScorpionSpider.VENOM_AMPLIFIER) return 0;
        float remaining=effect.getDuration()-partial;
        return MathHelper.clamp(Math.min((80-remaining)/5F,remaining/13F),0,1);
    }

    @SubscribeEvent
    public static void camera(EntityViewRenderEvent.CameraSetup event) {
        if(event.getEntity()!=Minecraft.getMinecraft().player) return;
        float partial=(float)event.getRenderPartialTicks(),power=strength(partial);
        if(power==0) return;
        float clock=event.getEntity().ticksExisted+partial;
        event.setRoll(event.getRoll()+power*(10*MathHelper.sin(clock*.34F)+4*MathHelper.sin(clock*.16F)));
        event.setPitch(event.getPitch()+power*3*MathHelper.sin(clock*.28F));
        event.setYaw(event.getYaw()+power*4*MathHelper.sin(clock*.22F));
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Pre event) {
        if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL) return;
        float power=strength(event.getPartialTicks());
        if(power==0) return;
        int w=event.getResolution().getScaledWidth(),h=event.getResolution().getScaledHeight();
        int edge=(int)(power*174)<<24,shade=(int)(power*82)<<24;
        drawRect(0,0,w,h,shade);
        OVERLAY.drawGradientRect(0,0,w,h/3,edge,0);
        OVERLAY.drawGradientRect(0,h*2/3,w,h,0,edge);
    }
}
