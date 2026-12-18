package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.ServantTags;

/**
 * Every servant is a shadow: dark, glowing a little in the dark, and breathing slowly. Violet for your own; in company
 * the servants of another player are dim red, so that the two can be told apart without reading the sign.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class ServantTint {
    private static boolean on;

    private ServantTint() {}

    @SubscribeEvent
    public static void before(RenderLivingEvent.Pre<?> event) {
        EntityLivingBase pet = event.getEntity();
        ServantTags.Tag tag = ServantTags.SHOWN.get(pet.getEntityId());
        if (tag == null || tag.until < System.currentTimeMillis() || pet.isInvisible()) return;
        float breath = (float) Math.sin((pet.ticksExisted + Minecraft.getMinecraft().getRenderPartialTicks()) * .11 + pet.getEntityId());
        boolean mine = tag.mine || !ServantTags.company;
        if (mine) GlStateManager.color(.52F + breath * .05F, .38F + breath * .04F, .96F, 1F);
        else GlStateManager.color(.97F, .34F + breath * .04F, .34F, 1F);
        // never fully dark: a shadow of yours can be seen in a cave
        int light = pet.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(light & 65535, 150 + (int) (breath * 18)), light >> 16);
        on = true;
    }

    @SubscribeEvent
    public static void after(RenderLivingEvent.Post<?> event) {
        if (!on) return;
        on = false;
        GlStateManager.color(1F, 1F, 1F, 1F);
    }
}
