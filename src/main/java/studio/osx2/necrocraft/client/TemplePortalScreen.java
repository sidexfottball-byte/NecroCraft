package studio.osx2.necrocraft.client;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.RuneAmethyst;
import studio.osx2.necrocraft.RuneItem;
import studio.osx2.necrocraft.RunePortals;

/** The list a rune temple map shows at a rune stone: one temple per rune, its distance, and the price of the way. */
public final class TemplePortalScreen extends GuiScreen {
    private static final int W = 300, ROW_H = 32, TOP = 34, PRICE = 3, FARE = 2;
    private final int stone;
    private final int[][] rows;
    private float scale, left, top;
    private int height2;

    private TemplePortalScreen(int stone, int[][] rows) { this.stone = stone; this.rows = rows; }

    @Mod.EventBusSubscriber(modid = "necrocraft", value = Side.CLIENT)
    public static final class Opener {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END || RunePortals.templeOpenFor < 0) return;
            int stone = RunePortals.templeOpenFor;
            RunePortals.templeOpenFor = -1;
            Minecraft.getMinecraft().displayGuiScreen(new TemplePortalScreen(stone, RunePortals.templeRows));
        }
    }

    @Override public void setWorldAndResolution(Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    @Override public void initGui() {
        height2 = TOP + rows.length * (ROW_H + 3) + 22;
        scale = Math.max(.5F, Math.min(1.6F, Math.min((width - 16F) / W, (height - 40F) / height2)));
        left = (width - W * scale) / 2;
        top = (height - height2 * scale) / 2;
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    private static int color(int meta) {
        switch (meta) {
            case 4: return 0xff4a4a;
            case 6: return 0xf2e45a;
            case 7: return 0x7fd8ff;
            case 8: return 0xff9a3c;
            case 9: return 0x6fcf5a;
            default: return 0xa57cff;
        }
    }

    private int rowY(int i) { return TOP + i * (ROW_H + 3); }

    private void frame(int x, int y, int w, int h, int fill, int edge) {
        drawRect(x, y, x + w, y + h, fill);
        drawRect(x, y, x + w, y + 1, edge);
        drawRect(x, y + h - 1, x + w, y + h, edge);
        drawRect(x, y, x + 1, y + h, edge);
        drawRect(x + w - 1, y, x + w, y + h, edge);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left, top, 0);
        GlStateManager.scale(scale, scale, 1);
        frame(0, 0, W, height2, 0xf0150a24, 0xffb05cf0);
        fontRenderer.drawStringWithShadow(I18n.format("necrocraft.rune_portal.temple_title"), 10, 10, 0xffd9a8ff);
        String purse = I18n.format("necrocraft.rune_portal.purse", RunePortals.shownAmethyst);
        fontRenderer.drawStringWithShadow(purse, W - 10 - fontRenderer.getStringWidth(purse), 10, 0xffe9c8ff);
        drawRect(1, 25, W - 1, 26, 0xff6a3a9a);
        boolean rich = RunePortals.shownAmethyst >= PRICE;
        for (int i = 0; i < rows.length; i++) {
            int[] r = rows[i];
            int y = rowY(i), tint = color(r[1]);
            boolean over = mx >= 6 && mx < W - 6 && my >= y && my < y + ROW_H;
            frame(6, y, W - 12, ROW_H, over ? 0xff30184f : 0xff22123a, over ? 0xffe0b8ff : 0xff6a3a9a);
            drawRect(9, y + 3, 13, y + ROW_H - 3, 0xff000000 | tint);
            fontRenderer.drawStringWithShadow(I18n.format("item.necrocraft.rune_" + RuneItem.KINDS[r[1]] + ".name"), 20, y + 5, 0xffffffff);
            String sub = I18n.format("necrocraft.rune_portal.temple_row", r[3]);
            fontRenderer.drawStringWithShadow(sub, 20, y + 18, 0xff9d8ab8);
            String cost = Integer.toString(PRICE);
            int tx = W - 36 - fontRenderer.getStringWidth(cost);
            fontRenderer.drawStringWithShadow(cost, tx, y + 12, rich ? 0xffe9c8ff : 0xffff7a7a);
            GlStateManager.pushMatrix();
            GlStateManager.translate(W - 30, y + 8, 0);
            GlStateManager.scale(1.1F, 1.1F, 1);
            RenderHelper.enableGUIStandardItemLighting();
            itemRender.renderItemAndEffectIntoGUI(new ItemStack(RuneAmethyst.ITEM), 0, 0);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.popMatrix();
        }
        String hint = I18n.format("necrocraft.rune_portal.temple_hint", PRICE, FARE);
        float fit = Math.min(1F, (W - 16F) / Math.max(1, fontRenderer.getStringWidth(hint)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(8, height2 - 12, 0);
        GlStateManager.scale(fit, fit, 1);
        fontRenderer.drawStringWithShadow(hint, 0, 0, 0xff9d8ab8);
        GlStateManager.popMatrix();
        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        for (int i = 0; i < rows.length && button == 0; i++) {
            if (mx < 6 || mx >= W - 6 || my < rowY(i) || my >= rowY(i) + ROW_H) continue;
            mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.2F));
            RunePortals.askTemple(stone, rows[i][0]);
            mc.displayGuiScreen(null);
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override protected void keyTyped(char typed, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(null);
        else super.keyTyped(typed, key);
    }
}