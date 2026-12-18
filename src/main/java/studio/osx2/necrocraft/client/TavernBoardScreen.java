package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import studio.osx2.necrocraft.TavernJobs;
import studio.osx2.necrocraft.TavernRep;

/** The job board up close: five notices side by side, the job in hand and the player's standing with the tavern. */
public final class TavernBoardScreen extends GuiScreen {
    private static final int[] ACCENT = {0xff6e8f3d, 0xffb0802a, 0xffa23b2c, 0xff6b3a8f, 0xff2f6f8f,
            0xff4d7f5a, 0xff8f6a2f, 0xff7a3a6a, 0xff9a5a2a, 0xff8a2a3f};
    private static final int PAGE = 5;
    private int page;
    private final NBTTagCompound data;
    private final BlockPos pos;
    private int left, top, cardW, cardH, width5;

    private TavernBoardScreen(NBTTagCompound data) {
        this.data = data;
        pos = BlockPos.fromLong(data.getLong("Pos"));
    }

    public static void receive(NBTTagCompound data) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> mc.displayGuiScreen(new TavernBoardScreen(data)));
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void initGui() {
        buttonList.clear();
        int gap = 4;
        cardW = Math.min(104, (width - 24 - gap * 4) / 5);
        cardH = Math.min(190, height - 92);
        width5 = cardW * 5 + gap * 4;
        left = (width - width5) / 2;
        top = Math.max(34, (height - cardH) / 2);
        boolean busy = data.hasKey("Active");
        for (int i = 0; i < PAGE; i++) {
            int slot = page * PAGE + i;
            GuiButton b = new GuiButton(slot, left + i * (cardW + gap) + 5, top + cardH - 25, cardW - 10, 20,
                    I18n.format(busy ? "necrocraft.board.busy" : "necrocraft.board.take"));
            b.enabled = !busy;
            buttonList.add(b);
        }
        buttonList.add(new GuiButton(90, left, top + cardH + 8, 24, 20, "<"));
        buttonList.add(new GuiButton(91, left + 28, top + cardH + 8, 24, 20, ">"));
        buttonList.get(buttonList.size() - 2).enabled = page > 0;
        buttonList.get(buttonList.size() - 1).enabled = (page + 1) * PAGE < TavernJobs.SLOTS;
        if (busy) buttonList.add(new GuiButton(99, left + width5 - 110, top + cardH + 8, 110, 20, I18n.format("necrocraft.board.drop")));
    }

    @Override protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) return;
        if (button.id == 90 || button.id == 91) {
            page += button.id == 90 ? -1 : 1;
            initGui();
            return;
        }
        if (button.id == 99) mc.player.sendChatMessage("/necro_job abandon");
        else mc.player.sendChatMessage("/necro_job accept " + button.id + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        mc.displayGuiScreen(null);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partial) {
        drawDefaultBackground();
        Gui.drawRect(left - 10, top - 30, left + width5 + 10, top + cardH + 34, 0xf02b1a10);
        Gui.drawRect(left - 7, top - 27, left + width5 + 7, top + cardH + 31, 0xf04a2e1a);
        drawCenteredString(fontRenderer, I18n.format("necrocraft.board.title"), width / 2, top - 22, 0xffffd27a);
        int points = data.getInteger("Rep"), rank = TavernRep.rank(points);
        String rep = I18n.format("necrocraft.rep." + rank) + "  " + points + (rank + 1 < TavernRep.AT.length ? " / " + TavernRep.AT[rank + 1] : "");
        drawCenteredString(fontRenderer, rep, width / 2, top - 11, 0xff8fe3e0);
        long day = mc.world.getTotalWorldTime() / 24000;
        for (int i = 0; i < PAGE; i++) {
            int slot = page * PAGE + i;
            int x = left + i * (cardW + 4);
            Gui.drawRect(x + 2, top + 3, x + cardW + 2, top + cardH + 3, 0x70000000);
            Gui.drawRect(x, top, x + cardW, top + cardH, 0xfff1e2bd);
            Gui.drawRect(x, top, x + cardW, top + 17, ACCENT[slot]);
            drawCenteredString(fontRenderer, I18n.format("necrocraft.board.slot." + slot), x + cardW / 2, top + 5, 0xffffffff);
            int y = top + 24;
            y = text(TavernJobs.cardTitle(pos, day, slot), x, y, 0xff2b1a10) + 6;
            Gui.drawRect(x + 8, y - 3, x + cardW - 8, y - 2, 0x40000000);
            text(TavernJobs.cardPay(pos, day, slot), x, y + 2, 0xff1f6b3a);
        }
        if (data.hasKey("Active"))
            fontRenderer.drawStringWithShadow(I18n.format("necrocraft.board.now", TavernJobs.activeLine(data.getCompoundTag("Active"), mc.player)), left + 60, top + cardH + 14, 0xffffe08a);
        else if (data.getBoolean("Festival"))
            fontRenderer.drawStringWithShadow(I18n.format("necrocraft.tavern.fest.board"), left + 60, top + cardH + 14, 0xffe58cff);
        super.drawScreen(mouseX, mouseY, partial);
    }

    private int text(String body, int x, int y, int color) {
        List<String> lines = fontRenderer.listFormattedStringToWidth(body, cardW - 10);
        for (String line : lines) {
            if (y > top + cardH - 34) break;
            fontRenderer.drawString(line, x + 5, y, color);
            y += 10;
        }
        return y;
    }
}
