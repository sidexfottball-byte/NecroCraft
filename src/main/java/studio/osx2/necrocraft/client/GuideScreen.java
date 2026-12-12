package studio.osx2.necrocraft.client;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.SoundEvents;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.NecroCraft;

/**
 * How to play, page by page, in the look of the System window: it unfolds, its frame breathes, a scan line runs down it,
 * the pages slide in and the buttons glow under the pointer. It opens by itself the first time and from the System window
 * later, and it stays until it is closed, so nothing has to be read in a hurry.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class GuideScreen extends GuiScreen {
    private static final int PAGES = 6, W = 340, H = 220, HEAD = 26, BUTTON_W = 92, BUTTON_H = 20;
    private static final int PREVIOUS = 0, CLOSE = 1, NEXT = 2;
    /** The keys named in the texts, in the order of their numbers there. */
    private static final String[] KEYS = {"key.necrocraft.bestiary", "key.necrocraft.boost", "key.necrocraft.recall",
            "key.necrocraft.mode", "key.necrocraft.squad", "key.necrocraft.ritual_wheel", "key.necrocraft.rank_dash",
            "key.necrocraft.rank_ward", "key.necrocraft.rank_hook", "key.necrocraft.mark"};

    private static boolean looked;
    private final GuiScreen back;
    private final long openedAt = System.nanoTime();
    private final float[] hover = new float[3];
    private int page, direction = 1;
    private long pageAt = System.nanoTime(), frameAt = System.nanoTime();
    private float scale, left, top, delta;

    GuideScreen(GuiScreen back) { this.back = back; }

    /** Once for this copy of the game, as soon as the player stands in a world with nothing else open. */
    @SubscribeEvent
    public static void first(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (looked || event.phase != TickEvent.Phase.END || mc.world == null || mc.player == null
                || mc.currentScreen != null || mc.player.ticksExisted < 60) return;
        looked = true;
        File seen = new File(mc.mcDataDir, "config/necrocraft-guide-seen.txt");
        if (seen.exists()) return;
        try {
            seen.getParentFile().mkdirs();
            seen.createNewFile();
        } catch (IOException ignored) {
            // Without the mark the guide merely opens again next time.
        }
        mc.displayGuiScreen(new GuideScreen(null));
    }

    private static String key(String name) {
        for (KeyBinding binding : Minecraft.getMinecraft().gameSettings.keyBindings)
            if (binding.getKeyDescription().equals(name)) return "§e[" + binding.getDisplayName() + "]§r";
        return "?";
    }

    private static String text(String name) {
        Object[] keys = new Object[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) keys[i] = key(KEYS[i]);
        return I18n.format("necrocraft.guide." + name, keys);
    }

    @Override public void setWorldAndResolution(Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    @Override public void initGui() {
        buttonList.clear();
        scale = Math.max(.5F, Math.min(1.6F, Math.min((width - 16F) / W, (height - 40F) / H)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    @Override public boolean doesGuiPauseGame() { return true; }

    private int toX(int mouseX) { return (int) ((mouseX - left) / scale); }

    private int toY(int mouseY) { return (int) ((mouseY - top) / scale); }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private float toward(float value, float target, float speed) { return value + (target - value) * Math.min(1F, delta * speed); }

    private void box(int x, int y, int w, int h, int fill, int edge) {
        drawRect(x, y, x + w, y + h, fill);
        drawRect(x, y, x + w, y + 1, edge);
        drawRect(x, y + h - 1, x + w, y + h, edge);
        drawRect(x, y, x + 1, y + h, edge);
        drawRect(x + w - 1, y, x + w, y + h, edge);
    }

    private void centred(String value, int x, int y, int width, int color) {
        float fit = Math.min(1F, width / (float) Math.max(1, fontRenderer.getStringWidth(value)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x - fontRenderer.getStringWidth(value) * fit / 2, y, 0);
        GlStateManager.scale(fit, fit, 1);
        fontRenderer.drawStringWithShadow(value, 0, 0, color);
        GlStateManager.popMatrix();
    }

    private boolean enabled(int id) { return id == CLOSE || id == PREVIOUS && page > 0 || id == NEXT && page < PAGES - 1; }

    private int buttonX(int id) { return id == PREVIOUS ? 10 : id == CLOSE ? W / 2 - BUTTON_W / 2 : W - 10 - BUTTON_W; }

    private int buttonY() { return H - BUTTON_H - 10; }

    /** A button that glows and lifts under the pointer, as in the System window. */
    private void button(int id, String caption, int mx, int my) {
        boolean on = enabled(id), over = on && inside(mx, my, buttonX(id), buttonY(), BUTTON_W, BUTTON_H);
        hover[id] = toward(hover[id], over ? 1 : 0, 14);
        int x = buttonX(id), y = buttonY() - Math.round(hover[id]);
        if (hover[id] > .05F) box(x - 2, y - 2, BUTTON_W + 4, BUTTON_H + 4, 0, (int) (hover[id] * 150) << 24 | 0x5ab4ff);
        box(x, y, BUTTON_W, BUTTON_H, on ? (over ? 0xff1d4a7d : 0xff10294a) : 0xff0d1c30, on ? 0xff347bb8 : 0xff22384f);
        centred(caption, x + BUTTON_W / 2, y + (BUTTON_H - 8) / 2, BUTTON_W - 6, on ? SystemScreen.WHITE : 0xff4d6784);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        delta = Math.min(.1F, (now - frameAt) * 1e-9F);
        frameAt = now;
        drawDefaultBackground();
        int mx = toX(mouseX), my = toY(mouseY);
        float life = SystemScreen.since(openedAt), open = SystemScreen.ease(life / .35F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left + W * scale / 2, top + H * scale / 2, 0);
        GlStateManager.scale(scale * (.7F + .3F * open), scale * Math.max(.04F, open), 1);
        GlStateManager.translate(-W / 2F, -H / 2F, 0);

        // The frame with a breathing glow, drifting sparks and a slow scan line.
        float breath = .5F + .5F * (float) Math.sin(life * 2);
        for (int ring = 4; ring >= 1; ring--) box(-ring, -ring, W + ring * 2, H + ring * 2, 0, (int) ((5 - ring) * (8 + 6 * breath)) << 24 | 0x4fc3ff);
        box(0, 0, W, H, 0xf0091426, 0xff4fc3ff);
        for (int i = 0; i < 18; i++) {
            float x = (i * 97 % W) + (float) Math.sin(life + i) * 4;
            float y = H - ((life * (6 + i % 5 * 3) + i * 41) % H);
            drawRect((int) x, (int) y, (int) x + 1, (int) y + 1, 0x66509fe0);
        }
        int scan = (int) ((life * 45) % (H + 60)) - 40;
        for (int i = 0; i < 30; i++) {
            int y = scan + i;
            if (y > 0 && y < H - 1) drawRect(1, y, W - 1, y + 1, (int) (14 * Math.sin(Math.PI * i / 30)) << 24 | 0x70c8ff);
        }

        // The head: the page title, and a row of dots for the pages instead of a counter.
        SmoothFont.appear(pageAt);
        String title = text("title." + page);
        fontRenderer.drawStringWithShadow(title, 10, 9, SystemScreen.CYAN);
        for (int i = 0; i < PAGES; i++) {
            int x = W - 12 - (PAGES - 1 - i) * 9, glow = i == page ? 0xff7fd2ff : i < page ? 0xff347bb8 : 0xff22384f;
            drawRect(x - 2, 11, x + 2, 15, glow);
        }
        drawRect(1, HEAD, W - 1, HEAD + 1, SystemScreen.LINE);
        // A thin bar under the line fills as the pages go by.
        float filled = SystemScreen.ease(SystemScreen.since(pageAt) / .4F);
        float from = (page - direction) / (float) (PAGES - 1), to = page / (float) (PAGES - 1);
        drawRect(1, HEAD, 1 + (int) ((W - 2) * Math.max(0, from + (to - from) * filled)), HEAD + 1, 0xff4fc3ff);

        // The page slides in from the side it was turned to.
        List<String> lines = new ArrayList<>();
        for (String step : text("page." + page).split("\\|")) {
            lines.addAll(fontRenderer.listFormattedStringToWidth(step.trim(), W - 34));
            lines.add("");
        }
        float slide = 1 - SystemScreen.ease(SystemScreen.since(pageAt) / .3F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(slide * 30 * direction, 0, 0);
        int line = HEAD + 10, step = 0;
        boolean fresh = true;
        for (String each : lines) {
            if (line > buttonY() - 14) break;
            if (each.isEmpty()) {
                line += 5;
                fresh = true;
                continue;
            }
            if (fresh) {
                // Every step of the page has a small marker, lit one after another.
                float lit = Math.max(0, Math.min(1, (SystemScreen.since(pageAt) - step * .06F) / .25F));
                drawRect(12, line + 2, 15, line + 5, (int) (lit * 255) << 24 | 0x4fc3ff);
                step++;
                fresh = false;
            }
            fontRenderer.drawStringWithShadow(each, 22, line, SystemScreen.WHITE);
            line += 11;
        }
        GlStateManager.popMatrix();

        SmoothFont.still();
        drawRect(1, buttonY() - 8, W - 1, buttonY() - 7, SystemScreen.LINE);
        button(PREVIOUS, I18n.format("necrocraft.guide.previous"), mx, my);
        button(CLOSE, I18n.format("necrocraft.guide.close"), mx, my);
        button(NEXT, I18n.format("necrocraft.guide.next"), mx, my);
        GlStateManager.popMatrix();
    }

    private void turn(int by) {
        int to = Math.max(0, Math.min(PAGES - 1, page + by));
        if (to == page) return;
        direction = by > 0 ? 1 : -1;
        page = to;
        pageAt = System.nanoTime();
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.6F));
    }

    private void close() {
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.2F));
        mc.displayGuiScreen(back);
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (button != 0) return;
        int mx = toX(mouseX), my = toY(mouseY);
        for (int id = PREVIOUS; id <= NEXT; id++) {
            if (!enabled(id) || !inside(mx, my, buttonX(id), buttonY() - 1, BUTTON_W, BUTTON_H + 1)) continue;
            if (id == CLOSE) close();
            else turn(id == NEXT ? 1 : -1);
            return;
        }
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel != 0) turn(wheel < 0 ? 1 : -1);
    }

    @Override protected void keyTyped(char typed, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) close();
        else if (key == Keyboard.KEY_RIGHT || key == Keyboard.KEY_D || key == Keyboard.KEY_SPACE) turn(1);
        else if (key == Keyboard.KEY_LEFT || key == Keyboard.KEY_A) turn(-1);
    }
}
