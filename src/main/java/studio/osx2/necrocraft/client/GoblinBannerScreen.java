package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.Collections;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.GoblinBannerMenu;
import studio.osx2.necrocraft.NecroCraft;

/** One heraldry sheet, with the actual dyed atlas as its fabric swatch. */
public final class GoblinBannerScreen extends GuiContainer {
    private static final String KEY = "goblin.prop.banner.";
    private static final int COLS=5, CELL=26, STEP=30, GRID_X=15, GRID_Y=40;
    private static final int PANEL=0xff241b15, WOOD=0xff503320, EDGE=0xffaf7b3f;
    private static final int DEEP=0xff191512, GOLD=0xffefc984, BRASS=0xffa27542, TEXT=0xffdaba91;
    private static final int PAGE_SIZE=20;
    private static final int PAGES=(GoblinBannerMenu.PATTERN_COUNT+PAGE_SIZE-1)/PAGE_SIZE;
    private int page;
    private boolean initial=true;
    private final GoblinBannerMenu menu;
    private final ResourceLocation[][] atlas = new ResourceLocation[GoblinBannerMenu.PATTERN_COUNT][17];

    public GoblinBannerScreen(GoblinBannerMenu menu) {
        super(menu);
        this.menu=menu;
        xSize=280;
        ySize=180;
    }

    private int hit(int mx,int my) {
        int x=mx-guiLeft-GRID_X,y=my-guiTop-GRID_Y;
        if (x<0 || y<0 || x>=COLS*STEP || y>=4*STEP || x%STEP>=CELL || y%STEP>=CELL) return -1;
        int idx=(y/STEP)*COLS+x/STEP;
        int id=page*PAGE_SIZE+idx;
        return id<GoblinBannerMenu.PATTERN_COUNT?id:-1;
    }

    @Override public void updateScreen() {
        super.updateScreen();
        // Container data can arrive just after the client opens the screen.
        if (initial && menu.pattern()>=0) {
            page=Math.min(PAGES-1,menu.pattern()/PAGE_SIZE);
            initial=false;
        }
    }

    private int arrowAt(int mx,int my) {
        int x=mx-guiLeft,y=my-guiTop;
        if (y<162 || y>=174) return 0;
        if (x>=13 && x<42) return -1;
        if (x>=xSize-42 && x<xSize-13) return 1;
        return 0;
    }

    @Override protected void mouseClicked(int x,int y,int button) throws IOException {
        int delta=arrowAt(x,y);
        if (button==0 && delta!=0) {
            int next=Math.max(0,Math.min(PAGES-1,page+delta));
            if (next!=page) {
                page=next;
                initial=false;
                mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK,.85F));
            }
            return;
        }
        int p=hit(x,y);
        if (button==0 && p>=0) {
            if (p!=menu.pattern()) {
                mc.playerController.sendEnchantPacket(menu.windowId,p);
                mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK,.85F));
            }
            return;
        }
        super.mouseClicked(x,y,button);
    }

    private String name(int pattern) { return I18n.format(KEY+"pattern"+pattern); }

    private ResourceLocation icon(int p,int dye) {
        if (atlas[p][dye]==null) atlas[p][dye]=new ResourceLocation(NecroCraft.ID,
                p==0 && dye==0 ? "textures/entity/goblin_prop_banner_pole.png" : "textures/entity/banner/"+p+"_"+dye+".png");
        return atlas[p][dye];
    }

    private void rect(int x,int y,int width,int height,int color) {
        drawRect(guiLeft+x,guiTop+y,guiLeft+x+width,guiTop+y+height,color);
    }

    private void sprite(int x,int y,float u,float v,int width,int height) {
        GlStateManager.color(1F,1F,1F,1F);
        drawScaledCustomSizeModalRect(guiLeft+x,guiTop+y,u,v,16,16,width,height,128F,128F);
    }

    @Override public void drawScreen(int mouseX,int mouseY,float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX,mouseY,partialTicks);
        int over=hit(mouseX,mouseY);
        if (over>=0) drawHoveringText(Collections.singletonList(name(over)),mouseX,mouseY);
    }

    private void plate() {
        rect(0,0,xSize,ySize,0xff130d0a);
        rect(1,1,xSize-2,ySize-2,0xff6d4628);
        rect(3,3,xSize-6,ySize-6,WOOD);
        for (int i=0;i<13;i++) {
            int x=7+(i*37)%(xSize-68), w=17+(i*13)%41;
            rect(x,3+i%3,w,1,i%2==0?0xff795032:0xff3d271a);
            rect(x,ySize-6+i%3,w,1,i%2==0?0xff39251b:0xff684426);
        }
        rect(6,6,xSize-12,ySize-12,EDGE);
        rect(7,7,xSize-14,ySize-14,PANEL);
        rect(9,29,xSize-18,1,0xff573b29);
        rect(9,30,xSize-18,1,0xff181310);
        rect(9,160,xSize-18,1,0xff63452e);
        for (int x:new int[]{3,xSize-9}) for (int y:new int[]{3,ySize-9}) {
            rect(x,y,6,6,0xff27180e);
            rect(x+1,y+1,4,4,BRASS);
            rect(x+1,y+1,2,1,GOLD);
            rect(x+3,y+3,1,1,0xff402511);
        }
        drawString(fontRenderer,I18n.format(KEY+"title"),guiLeft+15,guiTop+15,GOLD);
        String tally=I18n.format(KEY+"tally",GoblinBannerMenu.PATTERN_COUNT,16);
        drawString(fontRenderer,tally,guiLeft+xSize-15-fontRenderer.getStringWidth(tally),guiTop+15,TEXT);
        drawCenteredString(fontRenderer,I18n.format(KEY+"hint"),guiLeft+xSize/2,guiTop+165,TEXT);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks,int mouseX,int mouseY) {
        int selected=Math.max(0,Math.min(GoblinBannerMenu.PATTERN_COUNT-1,menu.pattern()));
        int dye=Math.max(0,Math.min(16,menu.dye()));
        int hover=hit(mouseX,mouseY), preview=hover>=0?hover:selected;
        plate();
        int arrow=arrowAt(mouseX,mouseY);
        for (int direction : new int[]{-1,1}) {
            int bx=direction<0?13:xSize-42;
            boolean enabled=direction<0?page>0:page+1<PAGES;
            rect(bx,162,29,11,enabled?(direction==arrow?GOLD:BRASS):0xff523c2a);
            rect(bx+1,163,27,9,enabled && direction==arrow?0xff634831:DEEP);
            drawCenteredString(fontRenderer,direction<0?"<":">",guiLeft+bx+14,guiTop+164,enabled?GOLD:0xff6f5842);
        }
        drawCenteredString(fontRenderer,(page+1)+" / "+PAGES,guiLeft+126,guiTop+15,TEXT);
        rect(167,35,101,120,0xff553d2b);
        rect(168,36,99,118,DEEP);
        for (int cell=0;cell<PAGE_SIZE;cell++) {
            int i=page*PAGE_SIZE+cell;
            if (i>=GoblinBannerMenu.PATTERN_COUNT) break;
            int x=GRID_X+(cell%COLS)*STEP,y=GRID_Y+(cell/COLS)*STEP;
            int trim=i==selected?GOLD:i==hover?BRASS:0xff5d4434;
            rect(x,y,CELL,CELL,trim);
            rect(x+1,y+1,CELL-2,CELL-2,i==hover?0xff624a35:0xff35281f);
            rect(x+3,y+3,20,20,0xff17120e);
            mc.getTextureManager().bindTexture(icon(i,dye));
            sprite(x+4,y+4,32F,16F,18,18);
            if (i==selected) { rect(x+1,y+1,5,1,GOLD); rect(x+1,y+2,1,3,GOLD); }
        }
        rect(190,45,54,6,0xff503123);
        rect(190,45,54,1,0xff976c44);
        rect(188,44,4,8,BRASS);
        rect(242,44,4,8,BRASS);
        rect(193,50,49,75,0xff100c09);
        mc.getTextureManager().bindTexture(icon(preview,dye));
        sprite(194,50,112F,0F,47,68);
        sprite(198,117,0F,16F,10,7);
        sprite(212,117,0F,16F,10,11);
        sprite(226,117,0F,16F,10,7);
        sprite(194,50,0F,16F,47,4);
        sprite(201,66,32F,16F,33,38);
        rect(181,135,73,1,preview==selected?BRASS:0xff524031);
        drawCenteredString(fontRenderer,name(preview),guiLeft+217,guiTop+141,preview==selected?GOLD:TEXT);
    }
}
