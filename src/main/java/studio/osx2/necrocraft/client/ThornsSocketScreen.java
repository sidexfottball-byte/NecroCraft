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
import studio.osx2.necrocraft.ThornsSocketMenu;
import studio.osx2.necrocraft.FrostSocketTable;
import studio.osx2.necrocraft.RuneItem;

@SideOnly(Side.CLIENT)
public final class ThornsSocketScreen extends GuiScreen {
    private static final String KEY="necrocraft.thorns_socket.";
    private static final int ACTION=30,CLOSE=31;
    private long nonce;
    private boolean installed,confirm,pending,leaving;
    private int stock, left,top,span,tall;
    private String message="";
    private int tone=0xffaacadc;
    private ThornsSocketScreen(long nonce,boolean installed,int stock){
        this.nonce=nonce;this.installed=installed;this.stock=stock;
    }

    public static void receive(INetHandler connection,int code,int dim,long before,long after,boolean installed,int stock){
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(mc.getConnection()!=connection||mc.world==null||mc.world.provider.getDimension()!=dim)return;
            if(code==ThornsSocketMenu.OPEN){
                if(mc.currentScreen==null||mc.currentScreen instanceof ThornsSocketScreen){
                    if(mc.currentScreen instanceof ThornsSocketScreen)((ThornsSocketScreen)mc.currentScreen).leaving=true;
                    mc.displayGuiScreen(new ThornsSocketScreen(after,installed,stock));
                }else ThornsSocketMenu.choose(after,ThornsSocketMenu.CANCEL);
                return;
            }
            if(!(mc.currentScreen instanceof ThornsSocketScreen))return;
            ThornsSocketScreen ui=(ThornsSocketScreen)mc.currentScreen;
            if(ui.nonce!=before)return;
            if(code==ThornsSocketMenu.CLOSED){
                ui.leaving=true;
                mc.displayGuiScreen(null);
                if(mc.player!=null)mc.player.sendStatusMessage(new TextComponentTranslation(KEY+"closed"),true);
                return;
            }
            ui.nonce=after;ui.installed=installed;ui.stock=stock;ui.pending=ui.confirm=false;
            ui.message=I18n.format(KEY+(code==ThornsSocketMenu.INSTALLED?"done_install":code==ThornsSocketMenu.EXTRACTED?"done_remove":
                    code==ThornsSocketMenu.NO_SPACE?"space":"missing"));
            ui.tone=(code==ThornsSocketMenu.INSTALLED||code==ThornsSocketMenu.EXTRACTED)?0xffacdcca:0xffffc2a4;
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
            ThornsSocketMenu.choose(nonce,installed?ThornsSocketMenu.EXTRACT:ThornsSocketMenu.INSERT);
        }
        initGui();
    }

    @Override public void onGuiClosed(){
        if(!leaving)ThornsSocketMenu.choose(nonce,ThornsSocketMenu.CANCEL);
    }

    @Override public void drawScreen(int mouseX,int mouseY,float partial){
        drawRect(0,0,width,height,0x32081017);
        drawRect(left+2,top+3,left+span+2,top+tall+3,0x8707070a);
        drawGradientRect(left,top,left+span,top+tall,0xf5454a49,0xf523292a);
        drawRect(left,top,left+span,top+1,0xffcfb88b);
        drawCenteredString(fontRenderer,I18n.format(KEY+"title"),width/2,top+9,0xfff7efe2);
        final int inset=15;
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(new ItemStack(RuneItem.ITEM,1,9),left+inset,top+27);
        itemRender.renderItemAndEffectIntoGUI(new ItemStack(FrostSocketTable.THORNS_INSERT),left+span-inset-16,top+27);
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
    private void diagram(int x,int y,int w,boolean active,boolean wide){
        drawRect(x,y,x+w,y+46,0xd31e2326);
        drawRect(x,y,x+w,y+1,active?0xffe5c591:0xff837666);
        java.util.List<String> lines=fontRenderer.listFormattedStringToWidth(I18n.format(KEY+(wide?"wide":"plain")),w-8);
        int row=0;
        for(String text:lines){
            drawCenteredString(fontRenderer,text,x+w/2,y+4+row*fontRenderer.FONT_HEIGHT,
                active?0xfff7e7c9:0xffd8cebf);
            if(++row==2)break;
        }
        int cx=x+w/2,cy=y+(row>1?36:31);
        int rx=Math.min(w/2-5,wide?20:15),ry=wide?7:5;
        if(rx<3)return;
        for(int z=-ry;z<=ry;z++){
            int end=(int)Math.round(rx*Math.sqrt(Math.max(0,1-z*z/(double)(ry*ry))));
            drawRect(cx-end,cy+z,cx+end+1,cy+z+1,0xffa28362);
            int inner=(Math.abs(z)>=ry-1)?0:(int)((rx-1)*Math.sqrt(Math.max(0,1-z*z/(double)((ry-1)*(ry-1)))))-1;
            if(inner>0)drawRect(cx-inner,cy+z,cx+inner+1,cy+z+1,0xff514947);
        }
        int tooth=wide?5:4;
        for(int i=-1;i<=1;i++){
            int xx=cx+i*(wide?7:5),zz=cy+(i==0?1:2),h=i==0?tooth:tooth-2;
            drawRect(xx-2,zz-2,xx+3,zz+2,0xff242932);
            drawRect(xx-1,zz-h,xx+2,zz+1,0xff363c44);
            drawRect(xx,zz-h-1,xx+1,zz-h+1,0xffc8ad85);
        }
    }
}
