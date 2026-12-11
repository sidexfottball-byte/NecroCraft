package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import studio.osx2.necrocraft.GoblinCartographyMenu;

public final class GoblinCartographyScreen extends GuiContainer {
    private static final String KEY = "goblin.cartography.";
    private final GoblinCartographyMenu menu;
    private GuiButton draw;

    public GoblinCartographyScreen(GoblinCartographyMenu menu) {
        super(menu);
        this.menu = menu;
        xSize = 210;
        ySize = 211;
    }

    @Override public void initGui() {
        super.initGui();
        draw = addButton(new SurveySeal(guiLeft+43, guiTop+79));
        draw.enabled = menu.canDraw();
    }

    @Override public void updateScreen() {
        super.updateScreen();
        draw.enabled = menu.canDraw();
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == GoblinCartographyMenu.DRAW && button.enabled)
            mc.playerController.sendEnchantPacket(menu.windowId, GoblinCartographyMenu.DRAW);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        rect(0,0,xSize,ySize,0xff201a17);
        rect(2,2,xSize-2,ySize-2,0xff73604b);
        rect(4,4,xSize-4,ySize-4,0xffdfc499);
        rect(6,6,xSize-6,32,0xff564233);
        rect(6,32,xSize-6,33,0xff926f45);
        rose(22,19);
        rose(188,19);
        rect(20,73,190,74,0xffb49467);
        rect(6,114,xSize-6,116,0xffab8b5f);
        rect(18,126,xSize-18,205,0xffc7aa7d);
        for (int x : new int[]{18,66,114,178}) well(x,52);
        for (int row=0; row<3; ++row)
            for (int col=0; col<9; ++col) well(24+col*18,129+row*18);
        for (int col=0; col<9; ++col) well(24+col*18,187);
    }

    @Override protected void drawGuiContainerForegroundLayer(int x, int y) {
        center("title",105,9,0xfff9dfaa);
        center("subtitle",105,21,0xffe6cea2);
        center("map",26,40,0xff493220);
        center("ink",74,40,0xff493220);
        center("gold",122,40,0xff493220);
        center("result",186,40,0xff493220);
        for (int i=0; i<3; ++i) rect(144+i*4,59,146+i*4,60,0xff9a754c);
        rect(156,59,163,60,0xff705033);
        rect(161,57,162,62,0xff705033);
        rect(160,56,161,57,0xff705033);
        rect(160,62,161,63,0xff705033);
        String s = menu.hasResult() ? "ready" : menu.getStatus() == GoblinCartographyMenu.NO_RAVINE ? "none"
                : menu.getStatus() == GoblinCartographyMenu.WRONG_DIMENSION ? "dimension"
                : menu.hasDraft() ? "draft" : "hint";
        center(s,105,104,0xff493220);
        fontRenderer.drawString(I18n.format("container.inventory"),24,119,0xff493220);
    }

    private void rose(int x, int y) {
        rect(x-6,y,x+7,y+1,0xff94774e);
        rect(x,y-7,x+1,y+8,0xff94774e);
        rect(x-3,y-1,x+4,y+2,0xffc19b60);
        rect(x-1,y-4,x+2,y+4,0xffc19b60);
        rect(x,y,x+1,y+1,0xffffd78d);
    }

    private static final class SurveySeal extends GuiButton {
        SurveySeal(int x, int y) {
            super(GoblinCartographyMenu.DRAW, x, y, 124, 21, tr("draw"));
        }

        @Override public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
            if (!visible) return;
            hovered = mouseX >= x && mouseX < x+width && mouseY >= y && mouseY < y+height;
            boolean bright = enabled && hovered;
            int face = !enabled ? 0xffc6ae89 : bright ? 0xfff8dfa7 : 0xffebce96;
            int edge = !enabled ? 0xff9f8665 : bright ? 0xffb57d3d : 0xff9c6a3c;
            int wax = !enabled ? 0xff987661 : bright ? 0xffbc5340 : 0xff994234;
            int mark = !enabled ? 0xffe6c6a2 : 0xffffd98d;
            drawRect(x+8,y+3,x+width-2,y+20,0xffb29469);
            drawRect(x+6,y+2,x+width-3,y+19,edge);
            drawRect(x+7,y+3,x+width-4,y+18,face);
            drawRect(x+21,y+4,x+width-8,y+5,bright ? 0xffffefd3 : 0xffdec293);
            drawRect(x+21,y+16,x+width-8,y+17,edge);
            drawRect(x+width-9,y+8,x+width-8,y+13,edge);

            int cx = x+12, cy = y+10;
            drawRect(cx-6,cy-7,cx+7,cy+8,edge);
            drawRect(cx-8,cy-5,cx+9,cy+6,edge);
            drawRect(cx-5,cy-6,cx+6,cy+7,wax);
            drawRect(cx-7,cy-4,cx+8,cy+5,wax);
            drawRect(cx-4,cy-3,cx-3,cy+3,mark);
            drawRect(cx+4,cy-3,cx+5,cy+3,mark);
            drawRect(cx-3,cy-4,cx+4,cy-3,mark);
            drawRect(cx-3,cy+3,cx+4,cy+4,mark);
            drawRect(cx-2,cy-2,cx+3,cy-1,mark);
            drawRect(cx,cy-1,cx+1,cy+2,mark);
            mc.fontRenderer.drawString(displayString,
                    x+70-mc.fontRenderer.getStringWidth(displayString)/2,y+7,
                    !enabled ? 0xff5d4a3b : 0xff492b1c);
        }
    }

    private void well(int x,int y) {
        rect(x-1,y-1,x+17,y+17,0xffede0bd);
        rect(x-1,y-1,x+17,y+16,0xff806950);
        rect(x,y,x+16,y+16,0xffb7a18a);
    }
    private void rect(int a,int b,int c,int d,int color) { drawRect(guiLeft+a,guiTop+b,guiLeft+c,guiTop+d,color); }
    private static String tr(String key) { return I18n.format(KEY+key); }
    private void center(String key,int x,int y,int color) {
        String text = tr(key);
        fontRenderer.drawString(text,x-fontRenderer.getStringWidth(text)/2,y,color);
    }
}
