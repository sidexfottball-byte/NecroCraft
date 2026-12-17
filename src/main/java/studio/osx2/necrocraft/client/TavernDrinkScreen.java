package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.TavernDrinkItem;
import studio.osx2.necrocraft.TavernDrinkShop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@SideOnly(Side.CLIENT)
public final class TavernDrinkScreen extends GuiScreen {
    private static final String LANG="necrocraft.tavern.drink.";
    private static final int LIST=81,HIRE=82,EXIT=83,BACK=84,FIRST_BUY=10;
    private long token;
    private int coins,cardX,cardY,cardW,cardH;
    private boolean list,wait,handingOff;
    private String notice="";
    private int noticeColor=0xffc2e5dc;
    private final List<List<String>> details=new ArrayList<>();
    private int[] rowTop,rowHeight;
    private TavernDrinkScreen(long token,int coins){this.token=token;this.coins=coins;}
    public static void receive(INetHandler net,int code,int dim,long previous,long fresh,int kind,int coins){
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(mc.getConnection()!=net||mc.world==null||mc.world.provider.getDimension()!=dim)return;
            if(code==TavernDrinkShop.OPEN){
                if(mc.currentScreen==null||mc.currentScreen instanceof TavernDrinkScreen){
                    if(mc.currentScreen instanceof TavernDrinkScreen)((TavernDrinkScreen)mc.currentScreen).handingOff=true;
                    mc.displayGuiScreen(new TavernDrinkScreen(fresh,coins));
                } else TavernDrinkShop.choose(fresh,TavernDrinkShop.LEAVE);
                return;
            }
            if(!(mc.currentScreen instanceof TavernDrinkScreen))return;
            TavernDrinkScreen screen=(TavernDrinkScreen)mc.currentScreen;
            if(screen.token!=previous)return;
            if(code==TavernDrinkShop.CLOSED){
                screen.handingOff=true;mc.displayGuiScreen(null);
                if(mc.player!=null)mc.player.sendStatusMessage(new TextComponentTranslation(LANG+"closed"),true);
                return;
            }
            screen.token=fresh;screen.coins=coins;screen.wait=false;
            screen.notice=code==TavernDrinkShop.BOUGHT?I18n.format(LANG+"bought",I18n.format(TavernDrinkItem.nameKey(kind)))
                :I18n.format(LANG+(code==TavernDrinkShop.POOR?"poor":code==TavernDrinkShop.WAIT?"already":code==TavernDrinkShop.LOCKED?"locked":"full"));
            screen.noticeColor=code==TavernDrinkShop.BOUGHT?0xffa2f3cd:0xffffc3a4;
            screen.initGui();
        });
    }
    @Override public boolean doesGuiPauseGame(){return false;}
    @Override public void initGui(){
        buttonList.clear();details.clear();
        cardW=Math.min(list?430:282,width-14);
        cardX=(width-cardW)/2;
        if(!list){
            cardH=100;cardY=(height-cardH)/2;
            buttonList.add(new GuiButton(LIST,cardX+12,cardY+43,(cardW-31)/2,20,I18n.format(LANG+"list")));
            buttonList.add(new GuiButton(HIRE,cardX+19+(cardW-31)/2,cardY+43,
                (cardW-31)/2,20,I18n.format(LANG+"hire")));
            buttonList.add(new GuiButton(EXIT,cardX+(cardW-86)/2,cardY+70,86,20,I18n.format(LANG+"exit")));
            return;
        }
        int kinds=TavernDrinkItem.kindCount();
        rowTop=new int[kinds];rowHeight=new int[kinds];
        int total=0;
        for(int k=0;k<kinds;k++){
            List<String> text=fontRenderer.listFormattedStringToWidth(I18n.format(TavernDrinkItem.detailKey(k)),cardW-142);
            details.add(text);rowHeight[k]=Math.max(39,text.size()*fontRenderer.FONT_HEIGHT+21);total+=rowHeight[k]+3;
        }
        cardH=total+71;cardY=(height-cardH)/2;
        int y=cardY+38;
        for(int k=0;k<kinds;k++){
            rowTop[k]=y;
            GuiButton buy=new GuiButton(FIRST_BUY+k,cardX+cardW-83,y+(rowHeight[k]-20)/2,66,20,
                    I18n.format(LANG+"buy",TavernDrinkItem.price(k)));
            buy.enabled=!wait;buttonList.add(buy);y+=rowHeight[k]+3;
        }
        buttonList.add(new GuiButton(BACK,cardX+13,cardY+cardH-27,66,20,I18n.format(LANG+"back")));
    }
    @Override protected void actionPerformed(GuiButton button)throws IOException{
        if(!button.enabled)return;
        if(button.id==LIST){list=true;initGui();return;}
        if(button.id==BACK){list=false;initGui();return;}
        if(button.id==EXIT){mc.displayGuiScreen(null);return;}
        if(button.id==HIRE){
            handingOff=true;TavernDrinkShop.choose(token,TavernDrinkShop.HIRE);mc.displayGuiScreen(null);return;
        }
        if(button.id>=FIRST_BUY&&button.id<FIRST_BUY+TavernDrinkItem.kindCount()&&!wait){
            wait=true;notice=I18n.format(LANG+"checking");noticeColor=0xffc2e5dc;
            TavernDrinkShop.choose(token,button.id-FIRST_BUY);initGui();
        }
    }
    @Override public void onGuiClosed(){
        if(!handingOff)TavernDrinkShop.choose(token,TavernDrinkShop.LEAVE);
    }
    @Override public void drawScreen(int mouseX,int mouseY,float partial){
        drawRect(0,0,width,height,0x38091316);
        drawRect(cardX+2,cardY+3,cardX+cardW+2,cardY+cardH+3,0x7406090c);
        drawGradientRect(cardX,cardY,cardX+cardW,cardY+cardH,0xf5355b5b,0xf5142e32);
        drawRect(cardX,cardY,cardX+cardW,cardY+1,0xff8fcabd);
        drawRect(cardX+1,cardY+cardH-1,cardX+cardW-1,cardY+cardH,0xff597b75);
        if(!list){
            drawCenteredString(fontRenderer,I18n.format(LANG+"title"),width/2,cardY+10,0xfff4efda);
            drawCenteredString(fontRenderer,I18n.format(LANG+"welcome"),width/2,cardY+25,0xffc2e5dc);
        }else{
            drawString(fontRenderer,I18n.format(LANG+"list"),cardX+13,cardY+9,0xfff4efda);
            String stock=I18n.format(LANG+"balance",coins);
            drawString(fontRenderer,stock,cardX+cardW-38-fontRenderer.getStringWidth(stock),cardY+9,0xffdcf7e2);
            icon(new ItemStack(Items.EMERALD),cardX+cardW-32,cardY+5,1F);
            drawString(fontRenderer,I18n.format(LANG+"one"),cardX+13,cardY+24,0xffc2e5dc);
            for(int k=0;k<TavernDrinkItem.kindCount();k++){
                int y=rowTop[k],h=rowHeight[k];
                drawRect(cardX+11,y,cardX+cardW-11,y+h,0x8a14272b);
                drawRect(cardX+12,y+1,cardX+13,y+h-1,k==0?0xffd5a565:k==1?0xff83bed9:k==2?0xffc69293:0xffffd24a);
                icon(TavernDrinkItem.mug(k),cardX+18,y+(h-22)/2,1.38F);
                drawString(fontRenderer,I18n.format(TavernDrinkItem.nameKey(k)),cardX+49,y+6,0xfff4ecd2);
                int l=y+17;
                for(String line:details.get(k)){
                    fontRenderer.drawString(line,cardX+49,l,0xffd8e9e2);
                    l+=fontRenderer.FONT_HEIGHT;
                }
            }
            if(!notice.isEmpty())drawString(fontRenderer,notice,cardX+89,cardY+cardH-22,noticeColor);
        }
        super.drawScreen(mouseX,mouseY,partial);
    }
    private void icon(ItemStack item,int x,int y,float scale){
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x,y,0F);GlStateManager.scale(scale,scale,1F);
            RenderHelper.enableGUIStandardItemLighting();itemRender.renderItemAndEffectIntoGUI(item,0,0);
        }finally{RenderHelper.disableStandardItemLighting();GlStateManager.popMatrix();GlStateManager.color(1F,1F,1F,1F);}
    }
}
