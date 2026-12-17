package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;
import java.util.List;
import studio.osx2.necrocraft.GateRules;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid=NecroCraft.ID, value=Side.CLIENT)
public final class GateTrackHud {
    private static Field visibleChatLines;
    private static boolean lookedUpChatLines, chatLayer;
    private static int chatX, chatY;

    private GateTrackHud() {}

    @SubscribeEvent public static void begin(RenderGameOverlayEvent.Pre e) {
        if(e.getType()==RenderGameOverlayEvent.ElementType.ALL) chatLayer=false;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void chatLayer(RenderGameOverlayEvent.Chat e) {
        chatX=e.getPosX();
        chatY=e.getPosY();
        chatLayer=true;
    }

    private static int clearOfChat(Minecraft mc,int left,int top,int width) {
        if(!chatLayer||mc.gameSettings.chatVisibility==EntityPlayer.EnumChatVisibility.HIDDEN) return top;
        GuiNewChat chat=mc.ingameGUI.getChatGUI();
        float scale=chat.getChatScale();
        if(scale<=0F||left+width+3<chatX||left>=chatX+2+chat.getChatWidth()+MathHelper.ceil(scale*5)) return top;
        int bottom=chatY+8;
        if(top>=bottom+3) return top;
        int visible=lastVisibleChatRow(mc,chat);
        if(visible==0) return top;
        int chatTop=bottom-MathHelper.ceil(visible*9*scale);
        // A compact window can put the chat across the centre. Use the space
        // above the actual visible rows, rather than covering them or muting chat.
        return Math.min(top,chatTop-23);
    }

    private static int lastVisibleChatRow(Minecraft mc,GuiNewChat chat) {
        int cap=chat.getLineCount();
        if(!lookedUpChatLines) {
            lookedUpChatLines=true;
            // Use the Forge/MCP field names; only timing of the drawn lines is needed.
            try { visibleChatLines=ReflectionHelper.findField(GuiNewChat.class,"drawnChatLines","field_146253_i"); }
            catch(RuntimeException ignored) { /* reserve the configured area if a custom renderer replaces it */ }
        }
        if(visibleChatLines==null) return cap;
        try {
            List<?> lines=(List<?>)visibleChatLines.get(chat);
            int now=mc.ingameGUI.getUpdateCounter(), count=Math.min(cap,lines.size());
            float opacity=mc.gameSettings.chatOpacity*.9F+.1F;
            for(int row=count-1;row>=0;row--) {
                Object item=lines.get(row);
                if(!(item instanceof ChatLine)) continue;
                int age=now-((ChatLine)item).getUpdatedCounter();
                double fade=MathHelper.clamp((1D-age/200D)*10D,0D,1D);
                if(age<200&&(int)((int)(255D*fade*fade)*opacity)>3) return row+1;
            }
            return 0;
        } catch(IllegalAccessException|RuntimeException ignored) { return cap; }
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void draw(RenderGameOverlayEvent.Post e) {
        if(e.getType()!=RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc=Minecraft.getMinecraft();
        GateClient.Target target=GateClient.target;
        if(target==null||!GateClient.currentSession(mc)||mc.player==null||mc.world==null||mc.currentScreen!=null
                ||mc.gameSettings.hideGUI||mc.gameSettings.showDebugInfo||mc.player.dimension!=target.dimension
                ||!mc.player.isEntityAlive()||mc.player.isSpectator()
                ||RuneAcquisitionToast.trackingConflict()||RailAspQteClient.trackingConflict()
                ||QueenGripOverlay.trackingConflict(mc)||ExecutionerPlateInput.trackingConflict(mc,e.getPartialTicks())
                ||SmoothLines.trackingConflict()) return;
        Entity view=mc.getRenderViewEntity();
        if(view==null||view!=mc.player) return;
        ScaledResolution scale=e.getResolution();
        float pt=e.getPartialTicks();
        double dx=target.x-lerp(mc.player.prevPosX,mc.player.posX,pt);
        double dy=target.y-lerp(mc.player.prevPosY,mc.player.posY,pt);
        double dz=target.z-lerp(mc.player.prevPosZ,mc.player.posZ,pt);
        int meters=(int)Math.min(Integer.MAX_VALUE,Math.round(Math.sqrt(dx*dx+dy*dy+dz*dz)));
        String label=I18n.format("necrocraft.window.gate_route_hud",GateRules.LETTERS[GateRules.clamp(target.rank)],meters);
        int width=31+SmoothFont.get().getStringWidth(label);
        int x=(scale.getScaledWidth()-width)/2,y=scale.getScaledHeight()-88;
        y=clearOfChat(mc,x,y,width);
        int reserve=SystemNotice.reserveTop(mc,scale,x,width);
        if(x<8||y<reserve||SystemNotice.overlapsGlass(x,width,y,19)) return;
        // The panel's maximum y keeps vanilla hunger, armor, breath and mount bars below it.
        float yaw=view.prevRotationYaw+MathHelper.wrapDegrees(view.rotationYaw-view.prevRotationYaw)*pt;
        if(mc.gameSettings.thirdPersonView==2) yaw+=180F;
        float bearing=MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx,dz))-yaw);
        int accent=GateRules.COLORS[GateRules.clamp(target.rank)];
        GlassNotice.shell(x,y,width,18,accent,.94F);
        GlassNotice.label(SmoothFont.get(),label,x+24,y+5,1F,0xf5faff,1F);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x+12,y+9,0);
            if(dx*dx+dz*dz<.16) Gui.drawRect(-2,-2,2,2,0xffd2f1ff);
            else {
                GlStateManager.rotate(bearing,0,0,1);
                for(int row=0;row<4;row++)
                    Gui.drawRect(-row-1,-5+row,row+1,-4+row,0xffd2f1ff);
                Gui.drawRect(-1,-1,2,5,0xffd2f1ff);
            }
        } finally {GlStateManager.popMatrix();}
    }
    private static double lerp(double a,double b,float t){return a+(b-a)*t;}
}
