package studio.osx2.necrocraft.client;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import static studio.osx2.necrocraft.EquivalentExchange.*;

public final class ExchangeScreen extends GuiScreen {
    @Override public void setWorldAndResolution(net.minecraft.client.Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    private static final int W=326,H=181,CARD=94;
    private static final String PREFIX="necrocraft.echo.exchange.";
    private final long token;
    private final float[] glow=new float[CHOICES];
    private final ItemStack[] products=new ItemStack[CHOICES];
    private final ItemStack payment=cost();
    private final long opened=System.nanoTime();
    private long last=opened, changed=opened;
    private int selected=-1, state=OPEN;
    private boolean pending;
    private float scale=1, top, left;
    private ExchangeScreen(long token) {
        this.token=token;
        for(int i=0;i<CHOICES;i++) products[i]=reward(i);
    }
    public static void receive(INetHandler source,long token,int state) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if(mc.getConnection()!=source || mc.player==null) return;
            if(state==OPEN) mc.displayGuiScreen(new ExchangeScreen(token));
            else if(mc.currentScreen instanceof ExchangeScreen) {
                ExchangeScreen screen=(ExchangeScreen)mc.currentScreen;
                if(screen.token==token && screen.pending) {
                    screen.state=state; screen.pending=false; screen.changed=System.nanoTime();
                }
            }
        });
    }
    private static String text(String key,Object... args) { return I18n.format(PREFIX+key,args); }
    private static boolean hit(int mx,int my,int x,int y,int w,int h) { return mx>=x&&my>=y&&mx<x+w&&my<y+h; }
    private static int cardX(int i) { return 14+i*102; }
    private boolean locked() { return pending || state==SUCCESS || state==INVALID || state==USED; }
    private boolean canConfirm() { return !locked() && selected>=0; }
    private void item(ItemStack stack,int x,int y) {
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack,x,y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableDepth();
        GlStateManager.color(1,1,1,1);
    }
    @Override public void drawScreen(int mouseX,int mouseY,float partial) {
        drawDefaultBackground();
        long now=System.nanoTime();
        float dt=Math.min(.075F,(now-last)*1e-9F);
        last=now;
        scale=Math.min(1,Math.min((width-10F)/W,(height-10F)/H));
        float opening=Math.min(1,(now-opened)*1e-9F/.30F);
        opening=opening*opening*(3-2*opening);
        left=(width-W*scale)*.5F; top=(height-H*scale)*.5F+(1-opening)*10;
        int mx=(int)Math.floor((mouseX-left)/scale), my=(int)Math.floor((mouseY-top)/scale);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left,top,0); GlStateManager.scale(scale,scale,1);
        RitualGilding.panel(mc,0,0,W,H);
        drawCenteredString(fontRenderer,text("title"),W/2,13,0xffffdfa1);
        String cost=text("cost",payment.getDisplayName());
        int cx=(W-fontRenderer.getStringWidth(cost)-20)/2;
        item(payment,cx,25); drawString(fontRenderer,cost,cx+20,30,0xffe9cba5);
        for(int i=0;i<CHOICES;i++) {
            int x=cardX(i);
            boolean hover=hit(mx,my,x,50,CARD,62) && !locked();
            glow[i]=RitualGilding.ease(glow[i],i==selected?1: hover?.55F:.10F,dt,13);
            RitualGilding.button(mc,x,50,CARD,62,glow[i],true);
            item(products[i],x+(CARD-16)/2,58);
            drawCenteredString(fontRenderer,text("reward."+i),x+CARD/2,80,i==selected?0xffffe7ac:0xffe3d0b5);
            drawCenteredString(fontRenderer,"×"+products[i].getCount(),x+CARD/2,94,0xffffdf9c);
            if(i==selected) RitualGilding.gem(x+CARD-10,59,3,0xffffdb8e);
        }
        String tip=pending?"pending":state==SUCCESS?"success":state==NO_ROOM?"no_room":state==NO_ESSENCE?"no_essence":state==INVALID?"invalid":state==USED?"used":selected>=0?"review":"hint";
        drawCenteredString(fontRenderer,text(tip),W/2,121,state>=NO_ESSENCE?0xffffa38f:0xfff1d5ac);
        if(state==SUCCESS) {
            float phase=Math.min(1,(now-changed)*1e-9F/.85F);
            int a=(int)(255*(1-phase)*(1-phase));
            if(a>5) for(int k=0;k<12;k++) {
                double angle=k*2.39996;
                RitualGilding.gem(W/2+(int)(Math.cos(angle)*phase*90),128+(int)(Math.sin(angle)*phase*20),1,(a<<24)|0xffdf9b);
            }
        }
        boolean confirm=canConfirm();
        RitualGilding.button(mc,23,142,130,25,confirm&&hit(mx,my,23,142,130,25)?.82F:.25F,confirm);
        RitualGilding.button(mc,173,142,130,25,hit(mx,my,173,142,130,25)?.65F:.15F,true);
        drawCenteredString(fontRenderer,text("confirm"),88,151,confirm?0xffffe2a4:0xffaa947c);
        drawCenteredString(fontRenderer,text(state==OPEN?"cancel":"close"),238,151,0xffead4b5);
        GlStateManager.popMatrix();
    }
    @Override protected void mouseClicked(int mouseX,int mouseY,int button) throws IOException {
        if(button!=0) return;
        int mx=(int)Math.floor((mouseX-left)/scale), my=(int)Math.floor((mouseY-top)/scale);
        if(hit(mx,my,173,142,130,25)) { mc.displayGuiScreen(null); return; }
        if(locked()) return;
        for(int i=0;i<CHOICES;i++) if(hit(mx,my,cardX(i),50,CARD,62)) { selected=i; state=OPEN; return; }
        if(canConfirm() && hit(mx,my,23,142,130,25)) { pending=true; BestiaryProgressNetwork.exchangeAction(token,selected); }
    }
    @Override public void onGuiClosed() {
        if(!locked() && mc.getConnection()!=null) BestiaryProgressNetwork.exchangeAction(token,CANCEL);
    }
    @Override public boolean doesGuiPauseGame() { return false; }
}
