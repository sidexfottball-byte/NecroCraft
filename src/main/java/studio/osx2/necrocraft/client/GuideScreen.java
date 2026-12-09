package studio.osx2.necrocraft.client;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;

/**
 * How to play, page by page. It opens by itself the first time and from the System window later, and it stays until it is
 * closed, so nothing has to be read in a hurry.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class GuideScreen extends GuiScreen {
    private static final int PAGES = 6, W = 320, H = 210;
    /** The keys named in the texts, in the order of their numbers there. */
    private static final String[] KEYS = {"key.necrocraft.bestiary", "key.necrocraft.boost", "key.necrocraft.recall",
            "key.necrocraft.mode", "key.necrocraft.squad", "key.necrocraft.ritual_wheel", "key.necrocraft.rank_dash",
            "key.necrocraft.rank_ward", "key.necrocraft.rank_hook", "key.necrocraft.mark"};

    private static boolean looked;
    private final GuiScreen back;
    private int page;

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

    @Override public void initGui() {
        buttonList.clear();
        int x = (width - W) / 2, y = (height - H) / 2 + H - 26;
        buttonList.add(new GuiButton(1, x + 8, y, 90, 20, I18n.format("necrocraft.guide.previous")));
        buttonList.add(new GuiButton(0, x + W / 2 - 45, y, 90, 20, I18n.format("necrocraft.guide.close")));
        buttonList.add(new GuiButton(2, x + W - 98, y, 90, 20, I18n.format("necrocraft.guide.next")));
        enable();
    }

    private void enable() {
        for (GuiButton button : buttonList)
            button.enabled = button.id == 0 || button.id == 1 && page > 0 || button.id == 2 && page < PAGES - 1;
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            mc.displayGuiScreen(back);
            return;
        }
        page = Math.max(0, Math.min(PAGES - 1, page + (button.id == 2 ? 1 : -1)));
        enable();
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int x = (width - W) / 2, y = (height - H) / 2;
        drawRect(x - 1, y - 1, x + W + 1, y + H + 1, 0xff4fc3ff);
        drawRect(x, y, x + W, y + H, 0xf5091426);
        drawCenteredString(fontRenderer, text("title." + page), width / 2, y + 10, 0x7fd2ff);
        String count = (page + 1) + " / " + PAGES;
        fontRenderer.drawString(count, x + W - 8 - fontRenderer.getStringWidth(count), y + 10, 0x86a9c8);
        drawRect(x + 8, y + 23, x + W - 8, y + 24, 0xff24527e);
        List<String> lines = new ArrayList<>();
        // Each step of a page stands on its own line, with air between them.
        for (String step : text("page." + page).split("\\|")) {
            lines.addAll(fontRenderer.listFormattedStringToWidth(step.trim(), W - 24));
            lines.add("");
        }
        int line = y + 31;
        for (String each : lines) {
            if (line > y + H - 38) break;
            fontRenderer.drawStringWithShadow(each, x + 12, line, 0xe4f3ff);
            line += each.isEmpty() ? 4 : 10;
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override public boolean doesGuiPauseGame() { return true; }
}
