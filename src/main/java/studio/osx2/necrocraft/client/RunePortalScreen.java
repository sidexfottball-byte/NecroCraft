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
import studio.osx2.necrocraft.RunePortals;

/** The rune stone's list of portals for sale: every gate and lair on a card with its price in rune amethyst. */
public final class RunePortalScreen extends GuiScreen {
    private static final int W = 372, H = 252, COLS = 2, CARD_W = 178, CARD_H = 31;
    private final int stone;
    private float scale, left, top;

    private RunePortalScreen(int stone) { this.stone = stone; }

    /** A successful purchase closes only the buyer's matching rune menu; nearby players just see the effect. */
    private static void playRitual(RunePortals.Ritual ritual) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.world == null || client.player == null || client.world.provider.getDimension() != ritual.dimension) return;
        if (client.player.getEntityId() == ritual.buyer && client.currentScreen instanceof RunePortalScreen
                && ((RunePortalScreen) client.currentScreen).stone == ritual.stone) client.displayGuiScreen(null);
        RunePortalRitualFx.begin(ritual.dimension, ritual.rune, ritual.portal, ritual.rank, ritual.facing);
    }

    /** Opens the window when the server says a stone was touched. */
    @Mod.EventBusSubscriber(modid = "necrocraft", value = Side.CLIENT)
    public static final class Opener {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            RunePortals.Ritual ritual;
            while ((ritual = RunePortals.pollRitual()) != null) playRitual(ritual);
            if (RunePortals.openFor < 0) return;
            int stone = RunePortals.openFor;
            RunePortals.openFor = -1;
            Minecraft.getMinecraft().displayGuiScreen(new RunePortalScreen(stone));
        }
    }

    @Override public void setWorldAndResolution(Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    @Override public void initGui() {
        scale = Math.max(.5F, Math.min(1.6F, Math.min((width - 16F) / W, (height - 40F) / H)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        RunePortals.ask(stone, -1);
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    private static int cardX(int i) { return 6 + i % COLS * (CARD_W + 4); }

    private static int cardY(int i) { return 30 + i / COLS * (CARD_H + 3); }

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
        frame(0, 0, W, H, 0xf0150a24, 0xffb05cf0);
        fontRenderer.drawStringWithShadow(I18n.format("necrocraft.rune_portal.title"), 10, 10, 0xffd9a8ff);
        String purse = I18n.format("necrocraft.rune_portal.purse", RunePortals.shownAmethyst);
        fontRenderer.drawStringWithShadow(purse, W - 10 - fontRenderer.getStringWidth(purse), 10, 0xffe9c8ff);
        drawRect(1, 25, W - 1, 26, 0xff6a3a9a);
        for (int i = 0; i < RunePortals.COUNT; i++) {
            int x = cardX(i), y = cardY(i), price = RunePortals.price(i);
            boolean over = mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H, rich = RunePortals.shownAmethyst >= price;
            frame(x, y, CARD_W, CARD_H, over ? 0xff30184f : 0xff22123a, over ? 0xffe0b8ff : 0xff6a3a9a);
            boolean gate = RunePortals.isGate(i);
            int color = gate ? RunePortals.gateColor(i) : RunePortals.lairColor(i);
            drawRect(x + 3, y + 3, x + 7, y + CARD_H - 3, 0xff000000 | color);
            String rank = RunePortals.letter(i);
            String name = gate ? I18n.format("necrocraft.rune_portal.gate", rank) : I18n.format(RunePortals.lairKey(i));
            String cost = Integer.toString(price);
            int tx = x + CARD_W - 26 - fontRenderer.getStringWidth(cost);
            int titleX = x + 12;
            int titleRoom = tx - titleX - 6;
            if (gate) {
                drawFitted(name, titleX, y + 5, titleRoom);
            } else {
                int badgeWidth = Math.max(12, fontRenderer.getStringWidth(rank) + 6);
                int maxName = titleRoom - badgeWidth - 5;
                int nameWidth = drawFitted(name, titleX, y + 5, maxName);
                int badgeX = titleX + nameWidth + 5;
                frame(badgeX, y + 3, badgeWidth, 12, 0xff362248, 0xff000000 | color);
                fontRenderer.drawStringWithShadow(rank, badgeX + (badgeWidth - fontRenderer.getStringWidth(rank)) / 2,
                        y + 5, 0xff000000 | color);
            }
            String sub = I18n.format("necrocraft.rune_portal.level", RunePortals.level(i));
            fontRenderer.drawStringWithShadow(sub, titleX, y + 18, 0xff9d8ab8);
            fontRenderer.drawStringWithShadow(cost, tx, y + 11, rich ? 0xffe9c8ff : 0xffff7a7a);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + CARD_W - 21, y + 7, 0);
            GlStateManager.scale(1.1F, 1.1F, 1);
            RenderHelper.enableGUIStandardItemLighting();
            itemRender.renderItemAndEffectIntoGUI(new ItemStack(RuneAmethyst.ITEM), 0, 0);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.popMatrix();
        }
        String hint = I18n.format("necrocraft.rune_portal.hint");
        float fit = Math.min(1F, (W - 16F) / Math.max(1, fontRenderer.getStringWidth(hint)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(8, H - 12, 0);
        GlStateManager.scale(fit, fit, 1);
        fontRenderer.drawStringWithShadow(hint, 0, 0, 0xff9d8ab8);
        GlStateManager.popMatrix();
        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /** Fits localized titles without hiding either the rank or the price. */
    private int drawFitted(String text, int x, int y, int width) {
        int natural = fontRenderer.getStringWidth(text);
        if (natural <= width) {
            fontRenderer.drawStringWithShadow(text, x, y, 0xffffffff);
            return natural;
        }
        float fit = width / (float) Math.max(1, natural);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + (1 - fit) * 4, 0);
        GlStateManager.scale(fit, fit, 1);
        fontRenderer.drawStringWithShadow(text, 0, 0, 0xffffffff);
        GlStateManager.popMatrix();
        return width;
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        for (int i = 0; i < RunePortals.COUNT && button == 0; i++) {
            if (mx < cardX(i) || mx >= cardX(i) + CARD_W || my < cardY(i) || my >= cardY(i) + CARD_H) continue;
            mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.2F));
            RunePortals.ask(stone, i);
            mc.displayGuiScreen(null); // Show server feedback and prevent repeat clicks.
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override protected void keyTyped(char typed, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(null);
        else super.keyTyped(typed, key);
    }
}