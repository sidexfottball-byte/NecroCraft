package studio.osx2.necrocraft.client;

import net.minecraft.client.gui.Gui;

/** Shared palette and panel treatment for the pages of the bestiary. */
final class BestiaryStyle {
    static final int INK = 0xff332017;
    static final int PAPER = 0xffffe4ad;
    static final int GOLD = 0xffb47d43;
    static final int DARK = 0xff3a2920;
    static final int GREEN = 0xffa0d760;
    static final int HOVER_BODY = 0xff3b5326;
    static final int MUTED = 0xffa99578;
    static final int BODY_TEXT = 0xffe6cca4;
    static final int FRAME_MUTED = 0xff705037;
    static final int SLOT = 0xff513b2c;
    static final int SLOT_FOCUSED = 0xff634932;

    private BestiaryStyle() { }

    static void panel(int x, int y, int width, int height, int border, int body) {
        Gui.drawRect(x + 1, y + 2, x + width + 1, y + height + 1, 0x66362010);
        Gui.drawRect(x, y, x + width, y + height, border);
        Gui.drawRect(x + 1, y + 1, x + width - 1, y + height - 1, body);
    }
}
