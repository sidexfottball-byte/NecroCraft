package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumHandSide;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PersonalSkill;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class ManaOverlay {
    private static final int MAX_WIDTH = 104;
    private static final int HEIGHT = 7;
    private static final int MARGIN = 8;

    private ManaOverlay() {}

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        Minecraft client = Minecraft.getMinecraft();
        if (client.world == null || client.player == null || client.currentScreen != null
                || client.gameSettings.hideGUI || client.player.isSpectator()) {
            return;
        }
        int mana = BestiaryClient.hudMana(client.player);
        if (mana < 0) {
            return;
        }

        ScaledResolution resolution = event.getResolution();
        int screenWidth = resolution.getScaledWidth();
        int right = screenWidth - MARGIN;
        int hotbarRight = screenWidth / 2 + 91;
        if (client.player.getPrimaryHand() == EnumHandSide.LEFT && !client.player.getHeldItemOffhand().isEmpty()) {
            hotbarRight += 30;
        }
        int width = Math.min(MAX_WIDTH, right - hotbarRight - MARGIN);
        int y = resolution.getScaledHeight() - MARGIN - HEIGHT;
        if (width < 48) {
            width = Math.min(MAX_WIDTH, screenWidth - 2 * MARGIN);
            int vanillaHeight = Math.max(GuiIngameForge.left_height, GuiIngameForge.right_height);
            y = resolution.getScaledHeight() - Math.max(56, vanillaHeight + HEIGHT + 3);
        }
        int x = right - width;

        int maxMana = BestiaryClient.hudMaxMana();
        BestiaryClient.MANA_GAUGE.draw(x, y, width, HEIGHT, false);
        String label = I18n.format("necrocraft.hud.mana", mana, maxMana);
        int labelWidth = client.fontRenderer.getStringWidth(label);
        float labelScale = Math.min(1.0F, (float) width / Math.max(1, labelWidth));
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + width / 2.0F, y - 10, 0);
            GlStateManager.scale(labelScale, labelScale, 1);
            client.fontRenderer.drawStringWithShadow(label, -labelWidth / 2.0F, 0, 0xffc8e9ff);
        } finally {
            GlStateManager.popMatrix();
        }
        PersonalSkill skill = RitualWheel.hudSelection();
        if (skill != null && !ParrotScoutCamera.isViewing() && y >= 46) {
            RitualStatus.draw(client, skill, right - 17, y - 28, 24, mana, event.getPartialTicks(), false);
        }
    }
}
