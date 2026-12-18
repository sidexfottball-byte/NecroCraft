package studio.osx2.necrocraft.client;

import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.ServantTags;

/**
 * Signs over servants. Your own show a small word for the order they hold, only while it is not the usual following. In
 * company every servant also says whose it is: green over your own, red with the master's name over another's.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class ServantOwnerTags {
    private ServantOwnerTags() {}

    /** Small, only near by and hidden by walls, so that it does not get in the way. */
    @SubscribeEvent
    public static void orders(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || mc.gameSettings.hideGUI) return;
        RenderManager manager = mc.getRenderManager();
        if (manager.options == null) return;
        Map<java.util.UUID, Integer> held = new java.util.HashMap<>();
        for (SquadClient.Row row : SquadClient.rows())
            if (row.data.order > 0 && row.data.loaded()) held.put(row.data.id, row.data.order);
        if (held.isEmpty()) return;
        float partial = event.getPartialTicks();
        for (Entity pet : mc.world.loadedEntityList) {
            Integer order = held.get(pet.getUniqueID());
            if (order == null || pet.isDead || pet.isInvisible() || mc.player.getDistanceSq(pet) > 16 * 16
                    || mc.player.getRidingEntity() == pet) continue;
            String word = I18n.format("necrocraft.order_tag." + order);
            GlStateManager.pushMatrix();
            GlStateManager.translate(pet.lastTickPosX + (pet.posX - pet.lastTickPosX) * partial - manager.viewerPosX,
                    pet.lastTickPosY + (pet.posY - pet.lastTickPosY) * partial - manager.viewerPosY + pet.height + .22,
                    pet.lastTickPosZ + (pet.posZ - pet.lastTickPosZ) * partial - manager.viewerPosZ);
            GlStateManager.rotate(-manager.playerViewY, 0, 1, 0);
            GlStateManager.rotate((mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * manager.playerViewX, 1, 0, 0);
            GlStateManager.scale(-.0167F, -.0167F, .0167F);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            mc.fontRenderer.drawStringWithShadow(word, -mc.fontRenderer.getStringWidth(word) / 2F, -4,
                    0xd0000000 | SquadClient.COLORS[order] & 0xffffff);
            GlStateManager.disableBlend();
            GlStateManager.enableLighting();
            GlStateManager.popMatrix();
        }
        GlStateManager.disableLighting();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    @SubscribeEvent
    public static void draw(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.gameSettings.hideGUI || !ServantTags.company || ServantTags.SHOWN.isEmpty()) return;
        RenderManager manager = mc.getRenderManager();
        if (manager.options == null) return;
        float partial = event.getPartialTicks();
        long now = System.currentTimeMillis();
        for (Map.Entry<Integer, ServantTags.Tag> entry : ServantTags.SHOWN.entrySet()) {
            ServantTags.Tag tag = entry.getValue();
            Entity pet = mc.world.getEntityByID(entry.getKey());
            if (pet == null || tag.until < now || pet.isDead || pet.isInvisible() || mc.player.getDistanceSq(pet) > 32 * 32) continue;
            double x = pet.lastTickPosX + (pet.posX - pet.lastTickPosX) * partial - manager.viewerPosX;
            double y = pet.lastTickPosY + (pet.posY - pet.lastTickPosY) * partial - manager.viewerPosY;
            double z = pet.lastTickPosZ + (pet.posZ - pet.lastTickPosZ) * partial - manager.viewerPosZ;
            // Higher when the creature already carries a name of its own.
            double rise = pet.height + (pet.getAlwaysRenderNameTag() ? .85 : .5);
            String text = tag.mine ? "§a▼ " + I18n.format("necrocraft.tag.mine") : "§c▼ " + tag.owner;
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
            EntityRenderer.drawNameplate(mc.fontRenderer, text, (float) x, (float) (y + rise), (float) z, 0,
                    manager.playerViewY, manager.playerViewX, mc.gameSettings.thirdPersonView == 2, false);
        }
        GlStateManager.disableLighting();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }
}
