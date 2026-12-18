package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.text.ITextComponent;
import studio.osx2.necrocraft.TavernTalk;

/** Opens the talk window of a tavern resident and feeds it the resident's answers. */
public final class TavernTalkClient {
    private TavernTalkClient() {}

    public static void open(TavernTalk.Open m) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> mc.displayGuiScreen(new TalkScreen(m)));
    }

    public static void say(String json) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if (!(mc.currentScreen instanceof TalkScreen)) return;
            ITextComponent text = ITextComponent.Serializer.jsonToComponent(json);
            if (text != null) ((TalkScreen) mc.currentScreen).speak(text.getUnformattedText());
        });
    }

    /** The talk window: the resident on the left, what they say on the right, four choices under it. */
    static final class TalkScreen extends GuiScreen {
        private static final int W = 320, H = 184, GOLD = 0xffd98a;
        private final TavernTalk.Open data;
        private String line;
        private List<String> wrapped = Collections.emptyList();
        private int left, top;

        TalkScreen(TavernTalk.Open data) {
            this.data = data;
            this.line = data.hello.isEmpty() ? I18n.format("necrocraft.talk.hello") : data.hello;
        }

        void speak(String text) {
            line = text;
            wrapped = Collections.emptyList();
        }

        @Override public boolean doesGuiPauseGame() { return false; }

        @Override public void initGui() {
            left = (width - W) / 2;
            top = (height - H) / 2;
            int bx = left + 104, bw = (W - 104 - 14) / 2 - 3, by = top + 112;
            buttonList.clear();
            buttonList.add(new Choice(0, bx, by, bw, 20, I18n.format("necrocraft.talk.chat"), 0x9bdce9));
            buttonList.add(new Choice(1, bx + bw + 6, by, bw, 20,
                    I18n.format(data.free ? "necrocraft.talk.treat.free" : "necrocraft.talk.treat"), 0xb5e7cc));
            buttonList.add(new Choice(2, bx, by + 25, bw, 20, I18n.format("necrocraft.talk.work"), 0xffdba6));
            buttonList.add(new Choice(3, bx + bw + 6, by + 25, bw, 20, I18n.format("necrocraft.talk.hire", data.hireCost), 0xd7bdf3));
            buttonList.add(new Choice(4, bx, by + 50, bw * 2 + 6, 16, I18n.format("necrocraft.talk.close"), 0xccd5d7));
        }

        @Override protected void actionPerformed(GuiButton button) throws IOException {
            if (button.id == 4) { mc.displayGuiScreen(null); return; }
            TavernTalk.press(data.id, button.id);
        }

        @Override public void drawScreen(int mouseX, int mouseY, float partial) {
            drawDefaultBackground();
            FontRenderer f = SmoothFont.get();
            GlassNotice.shell(left, top, W, H, 0xffdba6, 1F);
            // the resident, turned a little towards the pointer
            Entity e = mc.world == null ? null : mc.world.getEntityByID(data.id);
            GlassNotice.shell(left + 10, top + 12, 84, H - 24, 0x9bdce9, .55F);
            if (e instanceof EntityLivingBase) {
                GlStateManager.pushMatrix();
                GuiInventory.drawEntityOnScreen(left + 52, top + H - 34, 46, left + 52 - mouseX, top + 60 - mouseY, (EntityLivingBase) e);
                GlStateManager.popMatrix();
            }
            GlassNotice.label(f, data.name, left + 104, top + 14, 1.25F, GOLD, 1F);
            String rank = data.rank > 0 ? I18n.format("necrocraft.talk.rank." + data.rank) : "";
            if (!rank.isEmpty()) GlassNotice.label(f, rank, left + 104, top + 28, .75F, 0xb8c4d0, 1F);
            if (wrapped.isEmpty()) wrapped = f.listFormattedStringToWidth(line, (int) ((W - 104 - 16) / .95F));
            int y = top + 44;
            for (int i = 0; i < Math.min(5, wrapped.size()); i++, y += 11)
                GlassNotice.label(f, wrapped.get(i), left + 104, y, .95F, 0xf1f6ff, 1F);
            super.drawScreen(mouseX, mouseY, partial);
        }

    }

    /** A button in the same glass as the rest of the interface. */
    private static final class Choice extends GuiButton {
        private final int color;

        Choice(int id, int x, int y, int w, int h, String text, int color) {
            super(id, x, y, w, h, text);
            this.color = color;
        }

        @Override public void drawButton(Minecraft mc, int mouseX, int mouseY, float partial) {
            if (!visible) return;
            hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
            GlassNotice.shell(x, y, width, height, color, hovered ? 1F : .72F);
            FontRenderer f = SmoothFont.get();
            float scale = Math.min(.95F, (width - 8F) / Math.max(1, f.getStringWidth(displayString)));
            float tx = x + (width - f.getStringWidth(displayString) * scale) / 2F;
            GlassNotice.label(f, displayString, tx, y + (height - 8 * scale) / 2F, scale, hovered ? 0xffffff : 0xe7f0ff, 1F);
        }
    }
}
