package studio.osx2.necrocraft.client;

import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import studio.osx2.necrocraft.RuneTableMenu;
import studio.osx2.necrocraft.RuneUpgrades;

/** The rune table window. Every text is measured at draw time and shrunk or wrapped to stay inside its own box. */
public final class RuneTableScreen extends GuiContainer {
    private static final String KEY = "necrocraft.rune_table.";
    private static final float[] SCALES = {1F, .9F, .8F, .7F, .6F};
    private final RuneTableMenu menu;

    public RuneTableScreen(RuneTableMenu menu) {
        super(menu);
        this.menu = menu;
        xSize = 176;
        ySize = 210;
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        rect(0, 0, xSize, ySize, 0xff0d0817);
        rect(2, 2, xSize - 2, ySize - 2, 0xff6a3a9a);
        rect(4, 4, xSize - 4, ySize - 4, 0xff231338);
        rect(6, 6, xSize - 6, 28, 0xff150a24);
        rect(6, 28, xSize - 6, 29, 0xffb05cf0);
        rect(8, 70, xSize - 8, 71, 0xff4a2a72);
        rect(8, 114, xSize - 8, 115, 0xff4a2a72);
        for (int x : new int[]{30, 80, 134}) well(x, 50);
        // plus and arrow between the slots, like at a workbench
        rect(57, 57, 69, 59, 0xffb996e0);
        rect(62, 52, 64, 64, 0xffb996e0);
        rect(104, 57, 124, 59, 0xffb996e0);
        for (int i = 0; i < 4; ++i) rect(120 + i, 53 + i, 121 + i, 63 - i, 0xffb996e0);
        for (int row = 0; row < 3; ++row)
            for (int col = 0; col < 9; ++col) well(8 + col * 18, 128 + row * 18);
        for (int col = 0; col < 9; ++col) well(8 + col * 18, 186);
    }

    @Override protected void drawGuiContainerForegroundLayer(int x, int y) {
        block(tr("title"), 88, 12, 150, 12, 0xffd9a8ff, false);
        for (int[] c : new int[][]{{38, 0}, {88, 1}, {142, 2}})
            block(tr(new String[]{"rune", "plate", "result"}[c[1]]), c[0], 32, 46, 16, 0xffb996e0, true);
        String state = menu.state();
        ItemStack rune = menu.runeInTable();
        String text;
        if (RuneTableMenu.NEED_PLATE.equals(state) || RuneTableMenu.WRONG.equals(state)) {
            ItemStack need = RuneUpgrades.plateFor(rune);
            text = I18n.format(KEY + state, need.isEmpty() ? "" : need.getDisplayName());
        } else {
            text = I18n.format(KEY + state);
        }
        if (RuneUpgrades.supports(rune) && !RuneUpgrades.ruleKey(rune).isEmpty() && !RuneTableMenu.REMOVE.equals(state))
            text = text + " " + I18n.format(KEY + "effect", I18n.format(RuneUpgrades.ruleKey(rune)));
        block(text, 88, 74, 156, 38, 0xffe6d4ff, false);
        String bag = I18n.format("container.inventory");
        block(bag, 8 + fontRenderer.getStringWidth(bag) / 2, 118, 100, 9, 0xffb996e0, false);
    }

    /** Writes {@code text} centred on {@code cx} in a box {@code maxW} wide and {@code maxH} tall whose top is {@code top}. */
    private void block(String text, int cx, int top, int maxW, int maxH, int color, boolean bottom) {
        float scale = SCALES[SCALES.length - 1];
        List<String> lines = Collections.singletonList(text);
        for (float candidate : SCALES) {
            int avail = (int) (maxW / candidate);
            List<String> tried = fontRenderer.listFormattedStringToWidth(text, avail);
            boolean wide = false;
            for (String line : tried) if (fontRenderer.getStringWidth(line) > avail) wide = true;
            scale = candidate;
            lines = tried;
            if (!wide && tried.size() * 9 * candidate <= maxH + .5F) break;
        }
        int avail = (int) (maxW / scale);
        float used = lines.size() * 9 * scale;
        float y0 = bottom ? top + maxH - used : top;
        GlStateManager.pushMatrix();
        GlStateManager.scale(scale, scale, 1F);
        for (int i = 0; i < lines.size(); ++i) {
            String line = fontRenderer.trimStringToWidth(lines.get(i), avail);
            int px = Math.round((cx - fontRenderer.getStringWidth(line) * scale / 2F) / scale);
            fontRenderer.drawString(line, px, Math.round((y0 + i * 9 * scale) / scale), color);
        }
        GlStateManager.popMatrix();
    }

    private void well(int x, int y) {
        rect(x - 1, y - 1, x + 17, y + 17, 0xff6a3a9a);
        rect(x - 1, y - 1, x + 17, y + 16, 0xff0d0817);
        rect(x, y, x + 16, y + 16, 0xff3a2358);
    }

    private void rect(int a, int b, int c, int d, int color) { drawRect(guiLeft + a, guiTop + b, guiLeft + c, guiTop + d, color); }

    private static String tr(String key) { return I18n.format(KEY + key); }
}