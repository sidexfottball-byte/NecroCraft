package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.SystemShop;

/** The shop window of the System: every ware on its own card, with its price and the rank it asks for. */
public final class ShopScreen extends GuiScreen {
    private static final int W = 408, H = 250, COLS = 3, CARD_W = 130, CARD_H = 48;
    private final GuiScreen back;
    private final long openedAt = System.nanoTime();
    private float scale, left, top;
    /** Rows of cards that fit, and the first one shown: the wheel moves it. */
    private static final int ROWS = 4;
    private int first;

    ShopScreen(GuiScreen back) { this.back = back; }

    @Override public void setWorldAndResolution(net.minecraft.client.Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    @Override public void initGui() {
        scale = Math.max(.5F, Math.min(1.6F, Math.min((width - 16F) / W, (height - 40F) / H)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        SystemShop.ask(-1);
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    private static int cardX(int i) { return 6 + i % COLS * (CARD_W + 3); }

    private int cardY(int i) { return 30 + (i / COLS - first) * (CARD_H + 3); }

    private boolean shown(int i) { return i / COLS >= first && i / COLS < first + ROWS; }

    private static int lastRow() { return Math.max(0, (SystemShop.wares().size() + COLS - 1) / COLS - ROWS); }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel != 0) first = Math.max(0, Math.min(lastRow(), first + (wheel < 0 ? 1 : -1)));
    }

    private void frame(int x, int y, int w, int h, int fill, int edge) {
        drawRect(x, y, x + w, y + h, fill);
        drawRect(x, y, x + w, y + 1, edge);
        drawRect(x, y + h - 1, x + w, y + h, edge);
        drawRect(x, y, x + 1, y + h, edge);
        drawRect(x + w - 1, y, x + w, y + h, edge);
    }

    private void fitted(String value, int x, int y, int width, int color) {
        float fit = Math.min(1F, width / (float) Math.max(1, fontRenderer.getStringWidth(value)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(fit, fit, 1);
        fontRenderer.drawStringWithShadow(value, 0, 0, color);
        GlStateManager.popMatrix();
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        float open = SystemScreen.ease((System.nanoTime() - openedAt) * 1e-9F / .3F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left + W * scale / 2, top + H * scale / 2, 0);
        GlStateManager.scale(scale * (.7F + .3F * open), scale * Math.max(.04F, open), 1);
        GlStateManager.translate(-W / 2F, -H / 2F, 0);
        frame(0, 0, W, H, 0xf0091426, 0xff4fc3ff);
        fontRenderer.drawStringWithShadow(I18n.format("necrocraft.shop.title"), 10, 10, SystemScreen.CYAN);
        String purse = I18n.format("necrocraft.shop.coins", SystemShop.shownCoins);
        fontRenderer.drawStringWithShadow(purse, W - 10 - fontRenderer.getStringWidth(purse), 10, 0xffffd86a);
        drawRect(1, 25, W - 1, 26, SystemScreen.LINE);
        List<SystemShop.Ware> wares = SystemShop.wares();
        ItemStack tip = ItemStack.EMPTY;
        for (int i = 0; i < wares.size(); i++) {
            if (!shown(i)) continue;
            SystemShop.Ware ware = wares.get(i);
            int x = cardX(i), y = cardY(i);
            boolean over = mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H;
            boolean rich = SystemShop.shownCoins >= ware.price, ranked = SystemShop.shownRank >= ware.rank;
            frame(x, y, CARD_W, CARD_H, over ? 0xff143052 : 0xff0d1d36, over ? 0xff8fe0ff : SystemScreen.LINE);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 5, y + 12, 0);
            GlStateManager.scale(1.5F, 1.5F, 1);
            RenderHelper.enableGUIStandardItemLighting();
            itemRender.renderItemAndEffectIntoGUI(ware.stack, 0, 0);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.popMatrix();
            String name = ware.stack.getDisplayName() + (ware.stack.getCount() > 1 ? " x" + ware.stack.getCount() : "");
            fitted(name, x + 33, y + 6, CARD_W - 37, SystemScreen.WHITE);
            fitted(I18n.format("necrocraft.shop.price", ware.price), x + 33, y + 20, CARD_W - 37, rich ? 0xffffd86a : 0xff9a6a6a);
            if (ware.crafted() && ranked) {
                int have = 0;
                for (ItemStack held : mc.player.inventory.mainInventory) if (held.getItem() == ware.material.getItem()) have += held.getCount();
                fitted(I18n.format("necrocraft.shop.material", ware.material.getCount(), ware.material.getDisplayName()), x + 33, y + 33, CARD_W - 37,
                        have >= ware.material.getCount() ? 0xff8fe8a0 : 0xffff7a7a);
            } else if (ware.rank > 0) fitted(I18n.format("necrocraft.shop.rank", I18n.format("necrocraft.system.rank." + ware.rank)),
                    x + 33, y + 33, CARD_W - 37, ranked ? 0xff8fe8a0 : 0xffff7a7a);
            if (over) tip = ware.stack;
        }
        // The scroll bar at the right edge.
        if (lastRow() > 0) {
            int length = ROWS * (CARD_H + 3) - 3, thumb = length * ROWS / (lastRow() + ROWS);
            drawRect(W - 5, 30, W - 2, 30 + length, 0xff16304e);
            drawRect(W - 5, 30 + (length - thumb) * first / lastRow(), W - 2, 30 + (length - thumb) * first / lastRow() + thumb, 0xff8fe0ff);
        }
        fitted(I18n.format("necrocraft.shop.hint"), 8, H - 12, W - 16, SystemScreen.MUTED);
        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (!tip.isEmpty()) renderToolTip(tip, mouseX, mouseY);
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        for (int i = 0; i < SystemShop.wares().size() && button == 0; i++) {
            if (!shown(i) || mx < cardX(i) || mx >= cardX(i) + CARD_W || my < cardY(i) || my >= cardY(i) + CARD_H) continue;
            mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.2F));
            SystemShop.ask(i);
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override protected void keyTyped(char typed, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(back);
        else super.keyTyped(typed, key);
    }
}
