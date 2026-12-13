package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.CocoonVisibility;
import studio.osx2.necrocraft.NecroCraft;

/** Black fog with an actual fifteen-block cut-off, independent of the gamma setting. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class CrimsonCocoonFog {
    private CrimsonCocoonFog() {}

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void density(EntityViewRenderEvent.FogDensity event) {
        if (!CocoonVisibility.inside(event.getEntity())) return;
        boolean torch = CocoonVisibility.torch(event.getEntity());
        GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
        GlStateManager.setFogStart(torch ? 5F : 0F);
        GlStateManager.setFogEnd(torch ? 15F : .55F);
        event.setDensity(1F);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void color(EntityViewRenderEvent.FogColors event) {
        if (!CocoonVisibility.inside(event.getEntity())) return;
        event.setRed(0);
        event.setGreen(0);
        event.setBlue(0);
    }

    // No torch means no world view, even if a renderer ignores distance fog.
    // This runs before the HUD, leaving the inventory/hotbar usable.
    @SubscribeEvent
    public static void blackout(RenderGameOverlayEvent.Pre event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        net.minecraft.entity.Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        if (CocoonVisibility.inside(viewer) && !CocoonVisibility.torch(viewer))
            Gui.drawRect(0, 0, event.getResolution().getScaledWidth(), event.getResolution().getScaledHeight(), 0xff000000);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && Minecraft.getMinecraft().world == null)
            CocoonVisibility.clearClient();
    }
}
