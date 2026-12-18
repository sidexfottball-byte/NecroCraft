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
import studio.osx2.necrocraft.RuneInserts;
import studio.osx2.necrocraft.RuneItem;

/** The window at the rune table for the six runes that take a Blood/Thunder/Flame/Shadow/Greed/Recovery insert. */
@SideOnly(Side.CLIENT)
public final class RuneInsertScreen extends GuiScreen {
    private static final String KEY="necrocraft.rune_insert.";
    private static final int ACTION=30,CLOSE=31;
    private long nonce;
    private boolean installed,confirm,pending,leaving;
    private final int kind;
    private int stock,left,top,span,tall;
    private String message="";
    private int tone=0xffaacadc;

    private RuneInsertScreen(long nonce,boolean installed,int stock,int kind){
        this.nonce=nonce;this.installed=installed;this.stock=stock;this.kind=kind;
    }

    public static void receive(INetHandler connection,int code,int dim,long before,long after,boolean installed,int stock,int kind){
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(mc.getConnection()!=connection||mc.world==null||mc.world.provider.getDimension()!=dim)return;
            if(code==RuneInserts.OPEN){
                if(mc.currentScreen==null||mc.currentScreen instanceof RuneInsertScreen){
                    if(mc.currentScreen instanceof RuneInsertScreen)((RuneInsertScreen)mc.currentScreen).leaving=true;
                    mc.displayGuiScreen(new RuneInsertScreen(after,installed,stock,kind));
                }else RuneInserts.choose(after,RuneInserts.CANCEL);
                return;
            }
            if(!(mc.currentScreen instanceof RuneInsertScreen))return;
            RuneInsertScreen ui=(RuneInsertScreen)mc.currentScreen;
            if(ui.nonce!=before)return;
            if(code==RuneInserts.CLOSED){
                ui.leaving=true;
                mc.displayGuiScreen(null);
                if(mc.player!=null)mc.player.sendStatusMessage(new TextComponentTranslation(KEY+"closed"),true);
                return;
            }
            ui.nonce=after;ui.installed=installed;ui.stock=stock;ui.pending=ui.confirm=false;
            ui.message=I18n.format(KEY+(code==RuneInserts.DONE_INSTALL?"done_install":code==RuneInserts.DONE_EXTRACT?"done_remove":
                    code==RuneInserts.NO_SPACE?"space":"missing"));
            ui.tone=(code==RuneInserts.DONE_INSTALL||code==RuneInserts.DONE_EXTRACT)?0xffacdcca:0xffffc2a4;
            ui.initGui();
        });
    }

    private String name(){return RuneInserts.NAMES[kind];}

    @Override public boolean doesGuiPauseGame(){return false;}
    @Override public void initGui(){
        buttonList.clear();
        span=Math.min(380,width-16);
        int wrap=span-32;
        int rows=fontRenderer.listFormattedStringToWidth(I18n.format(KEY+name()+".rule"),wrap).size()
                +fontRenderer.listFormattedStringToWidth(I18n.format(KEY+name()+".recipe"),wrap).size();
        int status=message.isEmpty()?1:fontRenderer.listFormattedStringToWidth(message,wrap).size();
        tall=Math.max(150,76+rows*fontRenderer.FONT_HEIGHT+status*fontRenderer.FONT_HEIGHT+38);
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
            message=I18n.format(KEY+(installed?"ask_remove":"ask_install"),I18n.format(KEY+name()+".name"));
            tone=0xfff1d2a5;
        }else{
            pending=true;
            RuneInserts.choose(nonce,installed?RuneInserts.EXTRACT:RuneInserts.INSERT);
        }
        initGui();
    }

    @Override public void onGuiClosed(){
        if(!leaving)RuneInserts.choose(nonce,RuneInserts.CANCEL);
    }

    @Override public void drawScreen(int mouseX,int mouseY,float partial){
        drawRect(0,0,width,height,0x32081017);
        drawRect(left+2,top+3,left+span+2,top+tall+3,0x8707070a);
        drawGradientRect(left,top,left+span,top+tall,0xf5454a49,0xf523292a);
        drawRect(left,top,left+span,top+1,0xffcfb88b);
        drawCenteredString(fontRenderer,I18n.format(KEY+"title"),width/2,top+9,0xfff7efe2);
        final int inset=15;
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(new ItemStack(RuneItem.ITEM,1,RuneInserts.KINDS[kind]),left+inset,top+27);
        itemRender.renderItemAndEffectIntoGUI(new ItemStack(RuneInserts.ITEM,1,kind),left+span-inset-16,top+27);
        RenderHelper.disableStandardItemLighting();
        drawString(fontRenderer,I18n.format(KEY+(installed?"state_on":"state_off"),I18n.format(KEY+name()+".name")),
                left+inset+21,top+31,installed?0xffd6ecd9:0xffd8cebf);
        String available=I18n.format(KEY+"stock",stock);
        drawString(fontRenderer,available,left+span-inset-21-fontRenderer.getStringWidth(available),top+31,0xffe8cfad);
        drawRect(left+inset,top+50,left+span-inset,top+51,0xff837666);
        int y=top+57;
        for(String line:fontRenderer.listFormattedStringToWidth(I18n.format(KEY+name()+".rule"),span-32)){
            fontRenderer.drawString(line,left+16,y,0xffd6e5e8);y+=fontRenderer.FONT_HEIGHT;
        }
        for(String line:fontRenderer.listFormattedStringToWidth(I18n.format(KEY+name()+".recipe"),span-32)){
            fontRenderer.drawString(line,left+16,y+3,0xffd4ba91);y+=fontRenderer.FONT_HEIGHT;
        }
        if(!message.isEmpty()){
            int py=y+8;
            for(String line:fontRenderer.listFormattedStringToWidth(message,span-32)){
                fontRenderer.drawString(line,left+16,py,tone);py+=fontRenderer.FONT_HEIGHT;
            }
        }
        super.drawScreen(mouseX,mouseY,partial);
    }
}
