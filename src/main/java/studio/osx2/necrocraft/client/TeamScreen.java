package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.resources.I18n;

/** Choosing whom to hunt with: call a player, answer a call, leave. */
final class TeamScreen extends GuiScreen {
    private static final int MOST_SHOWN = 6;
    private final GuiScreen back;
    private final List<String> names = new ArrayList<>();

    TeamScreen(GuiScreen back) { this.back = back; }

    private static String text(String key, Object... values) { return I18n.format("necrocraft.team." + key, values); }

    @Override public void initGui() {
        buttonList.clear();
        names.clear();
        if (mc.getConnection() != null)
            for (NetworkPlayerInfo info : mc.getConnection().getPlayerInfoMap()) {
                String name = info.getGameProfile().getName();
                if (!name.equals(mc.player.getName()) && names.size() < MOST_SHOWN) names.add(name);
            }
        int x = width / 2 - 100, y = height / 2 - 90;
        for (int i = 0; i < names.size(); i++) buttonList.add(new GuiButton(10 + i, x, y + 30 + i * 22, 200, 20, text("call", names.get(i))));
        int low = y + 36 + MOST_SHOWN * 22;
        buttonList.add(new GuiButton(1, x, low - 22, 99, 20, text("accept")));
        buttonList.add(new GuiButton(2, x + 101, low - 22, 99, 20, text("who")));
        buttonList.add(new GuiButton(3, x, low, 99, 20, text("leave")));
        buttonList.add(new GuiButton(0, x + 101, low, 99, 20, I18n.format("gui.back")));
    }

    @Override protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(back);
            return;
        }
        String command = button.id == 1 ? "accept" : button.id == 2 ? "list" : button.id == 3 ? "leave" : "invite " + names.get(button.id - 10);
        mc.player.sendChatMessage("/necro_team " + command);
        // The answer comes in the chat, so the window gets out of the way.
        mc.displayGuiScreen(null);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int y = height / 2 - 90;
        drawCenteredString(fontRenderer, text("title"), width / 2, y, 0x7fd2ff);
        drawCenteredString(fontRenderer, text("hint"), width / 2, y + 13, 0xaaaaaa);
        if (names.isEmpty()) drawCenteredString(fontRenderer, text("nobody"), width / 2, y + 60, 0xaaaaaa);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override public boolean doesGuiPauseGame() { return false; }
}
