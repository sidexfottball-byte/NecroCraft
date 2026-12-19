package studio.osx2.necrocraft.client;

import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import studio.osx2.necrocraft.GoblinCartographyMenu;

/** The cartography table window. Every text is measured at draw time and shrunk or wrapped to stay inside its own box. */
public final class GoblinCartographyScreen extends GuiContainer {
    private static final String KEY = "goblin.cartography.";
    private static final float[] SCALES = {1F, .9F, .8F, .7F, .6F};
    private final GoblinCartographyMenu menu;

    public GoblinCartographyScreen(GoblinCartographyMenu menu) {
        super(menu);
        this.menu = menu;
        xSize = 210;
        ySize = 211;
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
        rose(20,19);
        rose(190,19);
        rect(20,73,190,74,0xffb49467);
        rect(6,114,xSize-6,116,0xffab8b5f);
        rect(18,126,xSize-18,205,0xffc7aa7d);
        for (int x : new int[]{18,66,114,178}) well(x,52);
        for (int i=0; i<3; ++i) rect(138+i*4,59,140+i*4,60,0xff9a754c);
        rect(150,59,157,60,0xff705033);
        rect(155,57,156,62,0xff705033);
        rect(154,56,155,57,0xff705033);
        rect(154,62,155,63,0xff705033);
        for (int row=0; row<3; ++row)
            for (int col=0; col<9; ++col) well(24+col*18,129+row*18);
        for (int col=0; col<9; ++col) well(24+col*18,187);
    }

    @Override protected void drawGuiContainerForegroundLayer(int x, int y) {
        // header: between the two compass roses
        block(tr("title"),105,8,142,10,0xfff9dfaa,false);
        block(tr("subtitle"),105,20,142,10,0xffe6cea2,false);
        // captions: a 44 x 16 box over each slot, text resting on its bottom edge
        for (int[] c : new int[][]{{26,0},{74,1},{122,2},{186,3}})
            block(tr(new String[]{"map","ink","gold","result"}[c[1]]),c[0],34,44,16,0xff493220,true);
        String s = menu.hasResult() ? "ready" : menu.getStatus() == GoblinCartographyMenu.NO_RAVINE ? "none"
                : menu.getStatus() == GoblinCartographyMenu.WRONG_DIMENSION ? "dimension"
                : menu.getStatus() == GoblinCartographyMenu.NO_TEMPLE ? "no_temple"
                : menu.hasDraft() ? "draft" : "hint";
        // the message box between the slots and the inventory
        block(tr(s),105,77,174,34,0xff493220,false);
        String bag = I18n.format("container.inventory");
        block(bag,24+fontRenderer.getStringWidth(bag)/2,119,100,9,0xff493220,false);
    }

    /**
     * Writes {@code text} centred on {@code cx} in a box {@code maxW} wide and {@code maxH} tall whose top is {@code top}.
     * The biggest of a few scales at which the wrapped text fits the box wins; a word that still does not fit is cut.
     * With {@code bottom} the text rests on the bottom edge of the box instead of hanging from the top.
     */
    private void block(String text, int cx, int top, int maxW, int maxH, int color, boolean bottom) {
        float scale = SCALES[SCALES.length-1];
        List<String> lines = Collections.singletonList(text);
        for (float candidate : SCALES) {
            int avail = (int)(maxW/candidate);
            List<String> tried = fontRenderer.listFormattedStringToWidth(text,avail);
            boolean wide = false;
            for (String line : tried) if (fontRenderer.getStringWidth(line) > avail) wide = true;
            scale = candidate;
            lines = tried;
            if (!wide && tried.size()*9*candidate <= maxH + .5F) break;
        }
        int avail = (int)(maxW/scale);
        float used = lines.size()*9*scale;
        float y0 = bottom ? top+maxH-used : top;
        GlStateManager.pushMatrix();
        GlStateManager.scale(scale,scale,1F);
        for (int i=0; i<lines.size(); ++i) {
            String line = fontRenderer.trimStringToWidth(lines.get(i),avail);
            int px = Math.round((cx - fontRenderer.getStringWidth(line)*scale/2F)/scale);
            fontRenderer.drawString(line,px,Math.round((y0+i*9*scale)/scale),color);
        }
        GlStateManager.popMatrix();
    }

    private void rose(int x, int y) {
        rect(x-6,y,x+7,y+1,0xff94774e);
        rect(x,y-7,x+1,y+8,0xff94774e);
        rect(x-3,y-1,x+4,y+2,0xffc19b60);
        rect(x-1,y-4,x+2,y+4,0xffc19b60);
        rect(x,y,x+1,y+1,0xffffd78d);
    }

    private void well(int x,int y) {
        rect(x-1,y-1,x+17,y+17,0xffede0bd);
        rect(x-1,y-1,x+17,y+16,0xff806950);
        rect(x,y,x+16,y+16,0xffb7a18a);
    }
    private void rect(int a,int b,int c,int d,int color) { drawRect(guiLeft+a,guiTop+b,guiLeft+c,guiTop+d,color); }
    private static String tr(String key) { return I18n.format(KEY+key); }
}