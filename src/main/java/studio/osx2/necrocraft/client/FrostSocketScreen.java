package studio.osx2.necrocraft.client;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.FrostSocketMenu;
import studio.osx2.necrocraft.FrostSocketTable;
import studio.osx2.necrocraft.RuneItem;

@SideOnly(Side.CLIENT)
public final class FrostSocketScreen extends GuiScreen {
    private static final String KEY="necrocraft.frost_socket.";
    private static final int ACTION=30,CLOSE=31;
    private long nonce;
    private boolean installed,confirm,pending,leaving;
    private int stock, left,top,span,tall;
    private String message="";
    private int tone=0xffaacadc;
    private FrostSocketScreen(long nonce,boolean installed,int stock){
        this.nonce=nonce;this.installed=installed;this.stock=stock;
    }

    public static void receive(INetHandler connection,int code,int dim,long before,long after,boolean installed,int stock){
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(mc.getConnection()!=connection||mc.world==null||mc.world.provider.getDimension()!=dim)return;
            if(code==FrostSocketMenu.OPEN){
                if(mc.currentScreen==null||mc.currentScreen instanceof FrostSocketScreen){
                    if(mc.currentScreen instanceof FrostSocketScreen)((FrostSocketScreen)mc.currentScreen).leaving=true;
                    mc.displayGuiScreen(new FrostSocketScreen(after,installed,stock));
                }else FrostSocketMenu.choose(after,FrostSocketMenu.CANCEL);
                return;
            }
            if(!(mc.currentScreen instanceof FrostSocketScreen))return;
            FrostSocketScreen ui=(FrostSocketScreen)mc.currentScreen;
            if(ui.nonce!=before)return;
            if(code==FrostSocketMenu.CLOSED){
                ui.leaving=true;
                mc.displayGuiScreen(null);
                if(mc.player!=null)mc.player.sendStatusMessage(new TextComponentTranslation(KEY+"closed"),true);
                return;
            }
            ui.nonce=after;ui.installed=installed;ui.stock=stock;ui.pending=ui.confirm=false;
            ui.message=I18n.format(KEY+(code==FrostSocketMenu.INSTALLED?"done_install":code==FrostSocketMenu.EXTRACTED?"done_remove":
                    code==FrostSocketMenu.NO_SPACE?"space":"missing"));
            ui.tone=(code==FrostSocketMenu.INSTALLED||code==FrostSocketMenu.EXTRACTED)?0xffacdcca:0xffffc2a4;
            ui.initGui();
        });
    }

    @Override public boolean doesGuiPauseGame(){return false;}
    @Override public void initGui(){
        buttonList.clear();
        span=Math.min(380,width-16);
        int wrap=span-32;
        int rows=fontRenderer.listFormattedStringToWidth(I18n.format(KEY+"rule"),wrap).size()
                +fontRenderer.listFormattedStringToWidth(I18n.format(KEY+"recipe"),wrap).size();
        int status=message.isEmpty()?1:fontRenderer.listFormattedStringToWidth(message,wrap).size();
        tall=Math.max(188,Math.max(136,105+rows*fontRenderer.FONT_HEIGHT)+status*fontRenderer.FONT_HEIGHT+31);
        left=(width-span)/2;top=(height-tall)/2;
        GuiButton action=new GuiButton(ACTION,left+13,top+tall-28,span/2-18,20,
                I18n.format(KEY+(pending?"wait":confirm?"confirm":installed?"remove":"install")));
        action.enabled=!pending;
        buttonList.add(action);
        buttonList.add(new GuiButton(CLOSE,left+span/2+5,top+tall-28,span/2-18,20,
                I18n.format(KEY+(confirm&&!pending?"undo":"close"))));
    }

    @Override protected void actionPerformed(GuiButton button)throws IOException{
        if(!button.enabled)return;
        if(button.id==CLOSE){
            if(confirm&&!pending){confirm=false;message="";initGui();}else mc.displayGuiScreen(null);
            return;
        }
        if(button.id!=ACTION||pending)return;
        if(!confirm){
            confirm=true;
            message=I18n.format(KEY+(installed?"ask_remove":"ask_install"));
            tone=0xfff1d2a5;
        }else{
            pending=true;
            FrostSocketMenu.choose(nonce,installed?FrostSocketMenu.EXTRACT:FrostSocketMenu.INSERT);
        }
        initGui();
    }

    @Override public void onGuiClosed(){
        if(!leaving)FrostSocketMenu.choose(nonce,FrostSocketMenu.CANCEL);
    }

    @Override public void drawScreen(int mouseX,int mouseY,float partial){
        drawRect(0,0,width,height,0x32081017);
        drawRect(left+2,top+3,left+span+2,top+tall+3,0x8707070a);
        drawGradientRect(left,top,left+span,top+tall,0xf533525a,0xf51a2a33);
        drawRect(left,top,left+span,top+1,0xffa4d7df);
        drawCenteredString(fontRenderer,I18n.format(KEY+"title"),width/2,top+9,0xfff7efe2);
        final int inset=15;
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(new ItemStack(RuneItem.ITEM,1,7),left+inset,top+27);
        itemRender.renderItemAndEffectIntoGUI(new ItemStack(FrostSocketTable.INSERT),left+span-inset-16,top+27);
        RenderHelper.disableStandardItemLighting();
        drawString(fontRenderer,I18n.format(KEY+(installed?"state_on":"state_off")),left+inset+21,top+31,0xffd6ecd9);
        String available=I18n.format(KEY+"stock",stock);
        drawString(fontRenderer,available,left+span-inset-21-fontRenderer.getStringWidth(available),top+31,0xffe8cfad);
        int half=(span-33)/2;
        diagram(left+inset,top+50,half,installed?false:true,false);
        diagram(left+span-inset-half,top+50,half,installed,true);
        int y=top+102;
        for(String line:fontRenderer.listFormattedStringToWidth(I18n.format(KEY+"rule"),span-32)){
            fontRenderer.drawString(line,left+16,y,0xffd6e5e8);y+=fontRenderer.FONT_HEIGHT;
        }
        for(String line:fontRenderer.listFormattedStringToWidth(I18n.format(KEY+"recipe"),span-32)){
            fontRenderer.drawString(line,left+16,y+2,0xffd4ba91);y+=fontRenderer.FONT_HEIGHT;
        }
        if(!message.isEmpty()){
            int py=Math.max(y+3,top+136);
            for(String line:fontRenderer.listFormattedStringToWidth(message,span-32)){
                fontRenderer.drawString(line,left+16,py,tone);py+=fontRenderer.FONT_HEIGHT;
            }
        }
        super.drawScreen(mouseX,mouseY,partial);
    }
    private void diagram(int x,int y,int w,boolean active,boolean triad){
        drawRect(x,y,x+w,y+46,0xc7182630);
        drawRect(x,y,x+w,y+1,active?0xffbcebdc:0xff638697);
        drawCenteredString(fontRenderer,I18n.format(KEY+(triad?"triad":"plain")),x+w/2,y+6,
                active?0xffd9fae8:0xffc8dce2);
        int cx=x+w/2, cy=y+31;
        stamp(cx,cy,true);
        if(triad){stamp(cx-22,cy,false);stamp(cx+22,cy,false);}
    }
    private void stamp(int x,int y,boolean lead){
        drawRect(x-8,y-3,x+9,y+4,0x854d8793);
        drawRect(x-5,y-6,x+6,y+6,0xae64a7b9);
        drawRect(x-2,y-9,x+3,y+8,0xff84c3d4);
        drawRect(x-4,y-4,x+5,y+5,lead?0xffc3f3ed:0xffa4dbea);
        drawRect(x-1,y-4,x+2,y+4,0xffeafcff);
    }
}
