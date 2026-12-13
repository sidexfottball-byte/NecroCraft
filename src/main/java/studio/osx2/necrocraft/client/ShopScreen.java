package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.SystemShop;

/**
 * The shop window of the System: every ware on its own card, with its price and the rank it asks for. It moves like the
 * System window: unfolds, deals the cards out, scrolls softly, and a purchase answers on the card itself.
 */
public final class ShopScreen extends GuiScreen {
    private static final int W = 408, H = 250, COLS = 3, CARD_W = 130, CARD_H = 48, STEP = CARD_H + 3, TOP = 30, VIEW = 4 * STEP - 3;
    private static final int GOLD = 0xffffd86a;

    private static final class Spark {
        float x, y, vx, vy, life;
        int color;
    }

    private final GuiScreen back;
    private final long openedAt = System.nanoTime();
    private long frameAt = openedAt, answerAt;
    private float scale, left, top, delta;
    /** Where the list is, and where the wheel sent it, in pixels. */
    private float scroll, target;
    private float[] hover = new float[0];
    private float purse = -1;
    /** The card last pressed, and how the server answered. */
    private int asked = -1, askedCoins, askedReplies;
    private boolean bought, grabbed;
    private final List<Spark> sparks = new ArrayList<>();
    private final Random random = new Random();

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

    private float cardY(int i) { return TOP + i / COLS * STEP - scroll; }

    private static float furthest() { return Math.max(0, (SystemShop.wares().size() + COLS - 1) / COLS * STEP - 3 - VIEW); }

    private float toward(float value, float to, float speed) { return value + (to - value) * Math.min(1F, delta * speed); }

    private void sound(SoundEvent event, float pitch) {
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(event, pitch));
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) target = Math.max(0, Math.min(furthest(), target + (wheel < 0 ? STEP : -STEP)));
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

    private void burst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, speed = 30 + random.nextDouble() * 90;
            Spark spark = new Spark();
            spark.x = x;
            spark.y = y;
            spark.vx = (float) (Math.cos(angle) * speed);
            spark.vy = (float) (Math.sin(angle) * speed) - 30;
            spark.life = 1;
            spark.color = color;
            sparks.add(spark);
        }
    }

    /** The server has answered the last press: coins spent mean the ware is ours. */
    private void answer() {
        if (asked < 0 || SystemShop.replies == askedReplies) return;
        askedReplies = SystemShop.replies;
        if (answerAt != 0) return;
        answerAt = System.nanoTime();
        bought = SystemShop.shownCoins < askedCoins;
        if (bought) {
            burst(cardX(asked) + 17, cardY(asked) + CARD_H / 2F, 0xffd86a, 46);
            sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.8F);
        } else sound(SoundEvents.BLOCK_NOTE_BASS, .7F);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        delta = Math.min(.05F, (now - frameAt) * 1e-9F);
        frameAt = now;
        answer();
        drawDefaultBackground();
        float time = SystemScreen.since(openedAt);
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        float open = SystemScreen.ease(time / .35F);
        List<SystemShop.Ware> wares = SystemShop.wares();
        if (hover.length != wares.size()) hover = new float[wares.size()];
        scroll = toward(scroll, target, 14);
        purse = purse < 0 ? 0 : toward(purse, SystemShop.shownCoins, 8);

        GlStateManager.pushMatrix();
        GlStateManager.translate(left + W * scale / 2, top + H * scale / 2, 0);
        GlStateManager.scale(scale * (.7F + .3F * open), scale * Math.max(.04F, open), 1);
        GlStateManager.translate(-W / 2F, -H / 2F, 0);

        // The same breathing frame, drifting motes and scan line as the System window.
        float breath = .5F + .5F * (float) Math.sin(time * 2);
        for (int ring = 4; ring >= 1; ring--)
            frame(-ring, -ring, W + ring * 2, H + ring * 2, 0, (int) ((5 - ring) * (8 + 6 * breath)) << 24 | 0x4fc3ff);
        frame(0, 0, W, H, 0xf0091426, 0xff4fc3ff);
        for (int i = 0; i < 22; i++) {
            float x = i * 97 % W + (float) Math.sin(time + i) * 4;
            float y = H - (time * (6 + i % 5 * 3) + i * 41) % H;
            drawRect((int) x, (int) y, (int) x + 1, (int) y + 1, 0x66509fe0);
        }
        int scan = (int) (time * 45 % (H + 60)) - 40;
        for (int i = 0; i < 30; i++)
            if (scan + i > 0 && scan + i < H - 1) drawRect(1, scan + i, W - 1, scan + i + 1, (int) (14 * Math.sin(Math.PI * i / 30)) << 24 | 0x70c8ff);

        fontRenderer.drawStringWithShadow(I18n.format("necrocraft.shop.title"), 10, 10, SystemScreen.CYAN);
        String coins = I18n.format("necrocraft.shop.coins", Math.round(purse));
        fontRenderer.drawStringWithShadow(coins, W - 10 - fontRenderer.getStringWidth(coins), 10, GOLD);
        drawRect(1, 25, W - 1, 26, SystemScreen.LINE);

        // The cards are cut off at the edges of the list, not popped in and out.
        ScaledResolution screen = new ScaledResolution(mc);
        float pixel = screen.getScaleFactor() * scale;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor((int) (left * screen.getScaleFactor()), (int) (mc.displayHeight - (top + (TOP + VIEW + 2) * scale) * screen.getScaleFactor()),
                (int) (W * pixel), (int) ((VIEW + 4) * pixel));
        ItemStack tip = ItemStack.EMPTY;
        for (int i = 0; i < wares.size(); i++) {
            float y = cardY(i);
            if (y + CARD_H < TOP - 4 || y > TOP + VIEW + 4) continue;
            SystemShop.Ware ware = wares.get(i);
            int x = cardX(i);
            boolean over = mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H && my >= TOP && my < TOP + VIEW;
            if (over && hover[i] == 0) sound(SoundEvents.BLOCK_NOTE_HAT, 1.9F);
            hover[i] = toward(hover[i], over ? 1 : 0, 12);
            if (!over && hover[i] < .01F) hover[i] = 0;
            boolean rich = SystemShop.shownCoins >= ware.price, ranked = SystemShop.shownRank >= ware.rank;
            float enter = SystemScreen.ease((time - .08F - (i % 12) * .03F) / .3F);
            float since = i == asked && answerAt != 0 ? SystemScreen.since(answerAt) : 9;
            float shake = !bought && since < .4F ? (float) Math.sin(since * 60) * 4 * (1 - since / .4F) : 0;

            GlStateManager.pushMatrix();
            GlStateManager.translate(x + shake + (1 - enter) * 50, y - hover[i] * 2, 0);
            if (hover[i] > .02F) frame(-2, -2, CARD_W + 4, CARD_H + 4, 0, (int) (hover[i] * 160) << 24 | (rich && ranked ? 0x5ab4ff : 0xb06a7a));
            frame(0, 0, CARD_W, CARD_H, blend(0xff0d1d36, 0xff17365c, hover[i]), blend(SystemScreen.LINE, 0xff8fe0ff, hover[i]));
            // A glint running across the card under the pointer.
            if (hover[i] > .05F) {
                int at = (int) (time * 90 % (CARD_W + 60)) - 30;
                for (int s = 0; s < 14; s++)
                    if (at + s > 0 && at + s < CARD_W - 1) drawRect(at + s, 1, at + s + 1, CARD_H - 1, (int) (hover[i] * 26 * Math.sin(Math.PI * s / 14)) << 24 | 0x9fdcff);
            }
            if (since < .5F) drawRect(1, 1, CARD_W - 1, CARD_H - 1, (int) ((1 - since / .5F) * 110) << 24 | (bought ? 0xffd86a : 0xff4455));

            GlStateManager.pushMatrix();
            float icon = 1.5F + hover[i] * .25F;
            GlStateManager.translate(17, 24 + (float) Math.sin(time * 4 + i) * hover[i] * 1.5F, 0);
            GlStateManager.scale(icon, icon, 1);
            RenderHelper.enableGUIStandardItemLighting();
            itemRender.renderItemAndEffectIntoGUI(ware.stack, -8, -8);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.popMatrix();
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            String name = ware.stack.getDisplayName() + (ware.stack.getCount() > 1 ? " x" + ware.stack.getCount() : "");
            fitted(name, 33, 6, CARD_W - 37, SystemScreen.WHITE);
            fitted(I18n.format("necrocraft.shop.price", ware.price), 33, 20, CARD_W - 37, rich ? GOLD : 0xff9a6a6a);
            if (ware.crafted() && ranked) {
                int have = 0;
                for (ItemStack held : mc.player.inventory.mainInventory) if (held.getItem() == ware.material.getItem()) have += held.getCount();
                fitted(I18n.format("necrocraft.shop.material", ware.material.getCount(), ware.material.getDisplayName()), 33, 33, CARD_W - 37,
                        have >= ware.material.getCount() ? 0xff8fe8a0 : 0xffff7a7a);
            } else if (ware.rank > 0) fitted(I18n.format("necrocraft.shop.rank", I18n.format("necrocraft.system.rank." + ware.rank)),
                    33, 33, CARD_W - 37, ranked ? 0xff8fe8a0 : 0xffff7a7a);
            GlStateManager.enableDepth();
            GlStateManager.popMatrix();
            if (over) tip = ware.stack;
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        // The scroll bar at the right edge.
        float furthest = furthest();
        if (furthest > 0) {
            float thumb = VIEW * VIEW / (VIEW + furthest), at = TOP + (VIEW - thumb) * scroll / furthest;
            drawRect(W - 5, TOP, W - 2, TOP + VIEW, 0xff16304e);
            drawRect(W - 5, (int) at, W - 2, (int) (at + thumb), 0xff8fe0ff);
        }
        fitted(I18n.format("necrocraft.shop.hint"), 8, H - 12, W - 16, SystemScreen.MUTED);
        GlStateManager.disableDepth();
        for (Iterator<Spark> i = sparks.iterator(); i.hasNext();) {
            Spark spark = i.next();
            spark.life -= delta * 1.3F;
            if (spark.life <= 0) {
                i.remove();
                continue;
            }
            spark.vy += 110 * delta;
            spark.x += spark.vx * delta;
            spark.y += spark.vy * delta;
            drawRect((int) spark.x, (int) spark.y, (int) spark.x + 2, (int) spark.y + 2, (int) (spark.life * 255) << 24 | spark.color);
        }
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (!tip.isEmpty()) renderToolTip(tip, mouseX, mouseY);
    }

    private static int blend(int from, int to, float k) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 255, b = to >>> shift & 255;
            out |= (int) (a + (b - a) * k) << shift;
        }
        return out;
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        grabbed = button == 0 && mx >= W - 8 && mx < W && my >= TOP && my < TOP + VIEW;
        if (grabbed) {
            drag(my);
            return;
        }
        for (int i = 0; i < SystemShop.wares().size() && button == 0 && my >= TOP && my < TOP + VIEW; i++) {
            if (mx < cardX(i) || mx >= cardX(i) + CARD_W || my < cardY(i) || my >= cardY(i) + CARD_H) continue;
            sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            asked = i;
            askedCoins = SystemShop.shownCoins;
            askedReplies = SystemShop.replies;
            answerAt = 0;
            SystemShop.ask(i);
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    private void drag(int my) { target = furthest() * Math.max(0, Math.min(1, (my - TOP) / (float) VIEW)); }

    @Override protected void mouseClickMove(int mouseX, int mouseY, int button, long held) {
        if (grabbed) drag((int) ((mouseY - top) / scale));
    }

    @Override protected void keyTyped(char typed, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(back);
        else super.keyTyped(typed, key);
    }
}
