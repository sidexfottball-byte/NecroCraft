package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SpiderQueenHealthOverlay extends Gui {
    private static final String NAME = "entity.necrocraft.spider_queen.name";
    private static final SpiderQueenHealthOverlay OVERLAY = new SpiderQueenHealthOverlay();

    private SpiderQueenHealthOverlay() {}

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.BossInfo event) {
        ITextComponent title = event.getBossInfo().getName();
        if (!(title instanceof TextComponentTranslation) || !NAME.equals(((TextComponentTranslation) title).getKey())) {
            return;
        }
        event.setCanceled(true);
        event.setIncrement(Math.max(23, event.getIncrement()));
        int screenWidth = event.getResolution().getScaledWidth();
        int width = Math.min(208, screenWidth - 22);
        if (width < 32) return;
        OVERLAY.drawBar(title.getFormattedText(), (screenWidth - width) / 2, event.getY(), width,
                MathHelper.clamp(event.getBossInfo().getPercent(), 0, 1));
    }

    private void drawBar(String title, int x, int y, int width, float health) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        String label = title + "  " + MathHelper.ceil(health * 100) + "%";
        font.drawStringWithShadow(label, x + (width - font.getStringWidth(label)) / 2.0F, y - 9, 0xffffdac9);
        int right = x + width;

        drawRect(x - 2, y + 2, right + 2, y + 10, 0xff120c14);
        drawRect(x, y, right, y + 11, 0xff150e18);
        drawGradientRect(x + 2, y + 1, right - 2, y + 10, 0xff795551, 0xff4d333b);
        drawRect(x + 5, y + 3, right - 5, y + 8, 0xff2d1723);
        int fillEnd = x + 5 + Math.round((width - 10) * health);
        if (fillEnd > x + 5) {
            int top = health > .5F ? 0xffe4575a : health > .4F ? 0xfffd5654 : 0xffff8353;
            int bottom = health > .4F ? 0xff7a182c : 0xffa22529;
            drawGradientRect(x + 5, y + 3, fillEnd, y + 8, top, bottom);
            drawRect(fillEnd - 1, y + 3, fillEnd, y + 8, top);
        }

        int gold = 0xffca9271;
        drawRect(x - 4, y + 4, x + 3, y + 7, gold);
        drawRect(right - 3, y + 4, right + 4, y + 7, gold);
        drawRect(x - 1, y + 2, x + 1, y + 9, gold);
        drawRect(right - 1, y + 2, right + 1, y + 9, gold);
    }
}
