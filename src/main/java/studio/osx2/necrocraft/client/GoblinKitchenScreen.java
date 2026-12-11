package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.GoblinKitchenDish;
import studio.osx2.necrocraft.GoblinKitchenFood;
import studio.osx2.necrocraft.GoblinKitchenMenu;
import studio.osx2.necrocraft.NecroCraft;

/** An open camp cookbook: browse first, then load one recipe into the pot. */
public final class GoblinKitchenScreen extends GuiContainer {
    private static final String KEY = GoblinKitchenFood.KEY;
    private static final ResourceLocation BOOK = new ResourceLocation(NecroCraft.ID, "textures/gui/goblin_cookbook.png");
    private static final int PAGE_SIZE = 10, INK = 0xff38271e, MUTE = 0xff714c35;
    private final GoblinKitchenMenu menu;
    private final GoblinKitchenDish[] dishes = GoblinKitchenDish.values();
    private int page, preview;
    private boolean initial = true;
    private List<String> perkHint;

    public GoblinKitchenScreen(GoblinKitchenMenu menu) {
        super(menu);
        this.menu = menu;
        xSize = 304;
        ySize = 196;
    }

    @Override public void updateScreen() {
        super.updateScreen();
        if (initial && menu.selected() >= 0) {
            preview = menu.selected();
            page = preview / PAGE_SIZE;
            initial = false;
        }
    }

    private static boolean hit(int x, int y, int a, int b, int w, int h) {
        return x >= a && x < a+w && y >= b && y < b+h;
    }
    private void sound() {
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, .85F));
    }

    @Override protected void mouseClicked(int mx, int my, int button) throws IOException {
        int x = mx-guiLeft, y = my-guiTop;
        if (button == 0) {
            if (hit(x,y,20,40,126,PAGE_SIZE*12)) {
                int id = page*PAGE_SIZE+(y-40)/12;
                if (id < dishes.length && id != preview) { preview = id; sound(); }
                return;
            }
            int tab = hit(x,y,20,168,128,16) ? (x-20)/32 : -1;
            if (tab >= 0 && tab*PAGE_SIZE < dishes.length) {
                if (tab != page) {
                    page = tab;
                    preview = page*PAGE_SIZE;
                    sound();
                }
                return;
            }
            if (hit(x,y,164,168,120,17)) {
                if (!menu.busy() && preview != menu.selected() && menu.selected() >= 0) {
                    mc.playerController.sendEnchantPacket(menu.windowId, preview);
                    sound();
                }
                return;
            }
        }
        super.mouseClicked(mx,my,button);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        perkHint=null;
        super.drawScreen(mouseX,mouseY,partialTicks);
        if (perkHint != null) drawHoveringText(perkHint,mouseX,mouseY);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float tick, int mouseX, int mouseY) {
        int mx=mouseX-guiLeft, my=mouseY-guiTop;
        GlStateManager.color(1F,1F,1F,1F);
        mc.getTextureManager().bindTexture(BOOK);
        drawScaledCustomSizeModalRect(guiLeft,guiTop,0F,0F,xSize,ySize,xSize,ySize,xSize,ySize);
        center(I18n.format(KEY+"cookbook"),83,24,INK,120);
        center(I18n.format(KEY+"book_contents"),83,33,MUTE,120);

        for (int i=0;i<PAGE_SIZE && page*PAGE_SIZE+i<dishes.length;i++) {
            int id=page*PAGE_SIZE+i, y=40+i*12;
            boolean hot=hit(mx,my,20,y,126,12);
            if (id==preview) {
                rect(20,y,146,y+11,0xffdcb27c);
                rect(20,y,22,y+11,0xffa35430);
            } else if (hot) rect(20,y,146,y+11,0xffecd4a7);
            if (id==menu.selected()) {
                rect(138,y+2,142,y+6,0xffa05238);
                rect(139,y+1,141,y+7,0xffa05238);
            }
            text(String.format(Locale.ROOT,"%02d",id+1),25,y+2,MUTE,14);
            text(I18n.format(dishes[id].langKey()),42,y+2,INK,93);
        }
        for(int i=0; i*PAGE_SIZE<dishes.length; ++i) {
            int x=20+i*32;
            tab((1+i*PAGE_SIZE)+"–"+Math.min(dishes.length,(i+1)*PAGE_SIZE),x,page==i,hit(mx,my,x,168,30,16));
        }

        GoblinKitchenDish dish=dishes[preview];
        center(I18n.format(dish.langKey()),224,25,INK,119);
        rect(163,37,285,38,0xffbd925e);
        rect(166,43,196,72,0xff75523a);
        rect(167,44,195,71,0xffe6c794);
        ItemStack serving=GoblinKitchenFood.serving(dish);
        GlStateManager.pushMatrix();
        GlStateManager.translate(guiLeft+169,guiTop+45,0);
        GlStateManager.scale(1.45F,1.45F,1F);
        icon(serving,0,0);
        GlStateManager.popMatrix();
        text(I18n.format(KEY+"book_hunger",dish.hunger),202,44,INK,83);
        text(I18n.format(KEY+"book_saturation",String.format(Locale.ROOT,"%.1f",dish.saturation)),202,54,INK,83);
        text(I18n.format(KEY+"cook_time",dish.ticks/20),202,64,MUTE,83);

        text(I18n.format(KEY+"book_ingredients"),165,78,INK,120);
        // Coal and water are required for every recipe; keep them separate from the dish's list.
        icon(new ItemStack(Items.COAL),guiLeft+165,guiTop+87);
        icon(new ItemStack(Items.WATER_BUCKET),guiLeft+183,guiTop+87);
        text(I18n.format(KEY+"book_basics"),201,92,MUTE,84);
        int y=105;
        for (ItemStack stack : dish.ingredients()) {
            text("· "+stack.getDisplayName()+" ×"+stack.getCount(),169,y,INK,113);
            y+=10;
        }

        List<String> info=new ArrayList<>();
        serving.getItem().addInformation(serving,mc.world,info,ITooltipFlag.TooltipFlags.NORMAL);
        rect(165,146,283,147,0xffc19b69);
        if (dish.perkSeconds > 0) {
            java.util.List<String> lines = fontRenderer.listFormattedStringToWidth(info.get(1),116);
            if (lines.size() <= 2) {
                for (int i=0; i<lines.size(); i++) text(lines.get(i),167,148+i*8,0xff754322,116);
            } else {
                fitted(info.get(1),167,149,0xff754322,116);
            }
            if (hit(mx,my,165,146,118,20)) {
                perkHint = info.subList(1,info.size());
            }
        } else for (int i=1;i<info.size() && i<=2;i++)
            fitted(info.get(i),168,149+(i-1)*9,0xff754322,114);

        boolean enabled=!menu.busy() && menu.selected()>=0 && preview!=menu.selected();
        boolean hover = hit(mx,my,164,168,120,17);
        int border = enabled ? 0xff633422 : 0xff8b694c;
        rect(164,168,284,185,border);
        rect(165,169,283,184,enabled ? (hover?0xffaf653b:0xff935131) : 0xffdbbb85);
        rect(165,169,283,170,enabled?0xffc77d4e:0xffedce97);
        String action=menu.busy()?I18n.format(KEY+"cookbook_busy"):
                preview==menu.selected()?I18n.format(KEY+"book_current"):I18n.format(KEY+"book_select");
        center(action,224,173,enabled?0xffffe6af:INK,110);
    }
    private void tab(String name,int x,boolean active,boolean hover) {
        rect(x,168,x+30,184,0xff92673e);
        rect(x+1,169,x+29,183,active?0xff9a5333:(hover?0xffebcc97:0xffdfbd87));
        fitted(name,x+Math.max(3,(30-fontRenderer.getStringWidth(name))/2),172,active?0xfffce9b8:INK,24);
    }
    private void icon(ItemStack item,int x,int y) {
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(item,x,y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableDepth();
    }
    private void text(String s,int x,int y,int c,int max) {
        fontRenderer.drawString(clipped(s,max),guiLeft+x,guiTop+y,c,false);
    }
    private void center(String s,int x,int y,int c,int max) {
        String t=clipped(s,max);
        fontRenderer.drawString(t,guiLeft+x-fontRenderer.getStringWidth(t)/2,guiTop+y,c,false);
    }
    private void fitted(String s,int x,int y,int c,int max) {
        int width=fontRenderer.getStringWidth(s);
        if (width<=max) { text(s,x,y,c,max); return; }
        GlStateManager.pushMatrix();
        GlStateManager.translate(guiLeft+x,guiTop+y,0);
        float zoom=(float)max/width;
        GlStateManager.scale(zoom,zoom,1);
        fontRenderer.drawString(s,0,0,c,false);
        GlStateManager.popMatrix();
    }
    private String clipped(String s,int max) {
        return fontRenderer.getStringWidth(s)<=max ? s : fontRenderer.trimStringToWidth(s,max-7)+"…";
    }
    private void rect(int a,int b,int c,int d,int color) {
        drawRect(guiLeft+a,guiTop+b,guiLeft+c,guiTop+d,color);
    }
}
