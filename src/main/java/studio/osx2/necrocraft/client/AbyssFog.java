package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.AbyssDarkness;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class AbyssFog {
    private AbyssFog() {}

    @SubscribeEvent public static void density(EntityViewRenderEvent.FogDensity event) {
        int range=range(event.getEntity());
        if (range==0) return;
        GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
        GlStateManager.setFogStart(range==3 ? 1F : range==15 ? 8F : 5F);
        GlStateManager.setFogEnd(range);
        event.setDensity(1F);
        event.setCanceled(true);
    }

    @SubscribeEvent public static void color(EntityViewRenderEvent.FogColors event) {
        if (range(event.getEntity())==0) return;
        event.setRed(0);
        event.setGreen(0);
        event.setBlue(0);
    }

    private static int range(Entity entity) {
        if (!(entity instanceof EntityPlayer)) return 0;
        PotionEffect effect=((EntityPlayer)entity).getActivePotionEffect(MobEffects.BLINDNESS);
        if (effect==null) return 0;
        int strength=effect.getAmplifier();
        return strength==AbyssDarkness.PLACED_TORCH_AMPLIFIER ? 15
                : strength==AbyssDarkness.TORCH_AMPLIFIER ? 10 : strength==AbyssDarkness.AMPLIFIER ? 3 : 0;
    }
}
