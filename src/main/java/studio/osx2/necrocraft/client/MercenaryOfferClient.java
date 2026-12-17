package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import studio.osx2.necrocraft.EntityMercenary;
import studio.osx2.necrocraft.MercenaryOfferNetwork;
import studio.osx2.necrocraft.NecroCraft;

/** Passive invitations do not take focus. A choice is always tied to one advertised company. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class MercenaryOfferClient {
    private static final KeyBinding KEY=new KeyBinding("key.necrocraft.merc_offer",Keyboard.KEY_N,"key.categories.necrocraft");
    private static final int BLUE=0x9ee2ff, WHITE=0xf6faff, DIM=0xd2dfef;
    private static final float OPEN=.24F, CLOSE=.26F, NOTICE_TIME=6F;
    private static final String PREFIX="necrocraft.merc.card.";
    private static INetHandler session;
    private static World clickedWorld;
    private static long clickedAt, pendingAt, lastCombatAt, closedAt;
    private static final int SEEN_LIMIT=4096;
    private static final Set<UUID> openedGroups=new HashSet<>();
    private static final Set<UUID> soundedGroups=new HashSet<>();
    private static UUID pending;
    private static Offer latest;

    private MercenaryOfferClient() {}
    static void registerKey() {ClientRegistry.registerKeyBinding(KEY);}

    private static final class Offer {
        final UUID group;
        final int dimension,count,category;
        final String name,kind;
        final long until;
        long paintAt;
        float seen;
        Offer(UUID group,int dimension,String name,String kind,int count,int category,int remainingTicks,long worldTick) {
            this.group=group;this.dimension=dimension;this.name=name;this.kind=kind;
            this.count=count;this.category=category;
            this.until=worldTick+Math.max(0L,Math.min(12001L,remainingTicks));
        }
        boolean inWorld(Minecraft mc) {
            return mc.player!=null&&mc.world!=null&&mc.player.isEntityAlive()
                    &&!mc.player.isSpectator()&&mc.player.dimension==dimension;
        }
        boolean available(Minecraft mc) {return inWorld(mc)&&mc.world.getTotalWorldTime()<until;}
    }

    private static void sync(INetHandler connection) {
        if(session==connection)return;
        session=connection;latest=null;pending=null;pendingAt=0L;clickedWorld=null;clickedAt=0L;
        lastCombatAt=0L;closedAt=0L;openedGroups.clear();
    }
    public static void receive(INetHandler conn,UUID group,int dimension,String name,String kindId,
                               int count,int category,int remainingTicks,boolean interactive) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(conn==null||conn!=mc.getConnection()||mc.world==null||group==null||count<=0||remainingTicks<=0)return;
            sync(conn);
            Offer offer=new Offer(group,dimension,name,kindId,count,category,remainingTicks,mc.world.getTotalWorldTime());
            if(!offer.available(mc))return;
            // Do not interrupt or start a chain of windows while another offer is being considered.
            // A second group still stays available when opened deliberately.
            if(mc.currentScreen instanceof OfferScreen && openedGroups.size()<SEEN_LIMIT)
                openedGroups.add(group);
            latest=offer;
            if(interactive&&clickedWorld==mc.world&&clickedAt!=0L&&System.nanoTime()-clickedAt<2_000_000_000L) {
                clickedAt=0L; clickedWorld=null;
                open(mc,offer);
            }
        });
    }
    public static void resolved(INetHandler conn,UUID group,boolean valid) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(conn==null||conn!=mc.getConnection()||group==null)return;
            sync(conn);
            if(group.equals(pending)) {pending=null;pendingAt=0L;}
            if(latest!=null&&group.equals(latest.group))latest=null;
            if(mc.currentScreen instanceof OfferScreen) {
                OfferScreen screen=(OfferScreen)mc.currentScreen;
                if(group.equals(screen.offer.group))screen.finish(valid?null:"stale");
            }
        });
    }

    @SubscribeEvent public static void onMouse(InputEvent.MouseInputEvent event) {
        Minecraft mc=Minecraft.getMinecraft();
        RayTraceResult hit=mc.objectMouseOver;
        if(mc.currentScreen==null&&mc.getConnection()!=null&&Mouse.getEventButtonState()
                &&Mouse.getEventButton()-100==mc.gameSettings.keyBindUseItem.getKeyCode()
                &&hit!=null&&hit.entityHit instanceof EntityMercenary) {
            sync(mc.getConnection());clickedWorld=mc.world;clickedAt=System.nanoTime();
        }
    }
    @SubscribeEvent public static void onKey(InputEvent.KeyInputEvent event) {
        Minecraft mc=Minecraft.getMinecraft();
        sync(mc.getConnection());
        while(KEY.isPressed())if(latest!=null)open(mc,latest);
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.getMinecraft();
        sync(mc.getConnection());
        if(latest!=null&&!latest.available(mc))latest=null;
        long now=System.nanoTime();
        if(pending!=null&&now-pendingAt>8_000_000_000L) {
            pending=null;pendingAt=0L;
        }
        if(mc.player!=null&&(mc.player.hurtTime>0
                ||mc.currentScreen==null&&mc.gameSettings.keyBindAttack.isKeyDown()))
            lastCombatAt=now;
        Offer offer=latest;
        if(offer!=null&&openedGroups.size()<SEEN_LIMIT&&!openedGroups.contains(offer.group)
                &&safeToOpen(mc,now))open(mc,offer);
    }
    private static boolean safeToOpen(Minecraft mc,long now) {
        if(session==null||mc.player==null||mc.world==null||mc.currentScreen!=null||!mc.inGameHasFocus
                ||!Display.isActive()||mc.gameSettings.hideGUI||mc.gameSettings.showDebugInfo
                ||pending!=null||closedAt!=0L&&now-closedAt<650_000_000L
                ||lastCombatAt!=0L&&now-lastCombatAt<1_250_000_000L
                ||mc.gameSettings.keyBindUseItem.isKeyDown()||mc.player.isHandActive()
                ||QuestNoticeOverlay.glassBossBottom()>0||combat(mc,1F))return false;
        return mc.world.getEntitiesWithinAABB(EntityLiving.class,mc.player.getEntityBoundingBox().grow(3.5D,2D,3.5D),
                mob->mob.isEntityAlive()&&(mob instanceof IMob||mob.getAttackTarget()==mc.player)).isEmpty();
    }
    private static void open(Minecraft mc,Offer offer) {
        if(mc.currentScreen!=null||session==null||session!=mc.getConnection()||!offer.available(mc)
                ||!mc.inGameHasFocus||!Display.isActive()||combat(mc,1F))return;
        // Keep remembered groups for the session. If the bound is reached, manual opening stays available.
        if(openedGroups.size()<SEEN_LIMIT)openedGroups.add(offer.group);
        mc.displayGuiScreen(new OfferScreen(offer));
    }
    private static boolean combat(Minecraft mc,float partial) {
        return RailAspQteClient.trackingConflict()||QueenGripOverlay.trackingConflict(mc)
                ||ExecutionerPlateInput.trackingConflict(mc,partial);
    }
    private static String text(String key,Object... args) {return I18n.format(PREFIX+key,args);}
    private static String identity(Offer offer) {return text("npc",offer.name,I18n.format("entity."+offer.kind+".name"));}
    private static String terms(Offer offer) {return text(offer.category==0?"gate":offer.category==2?"tavern":"road",offer.count);}
    private static void cue(Offer offer,GlassMotion.Pose pose) {
        if(pose.visible()&&soundedGroups.size()<SEEN_LIMIT&&soundedGroups.add(offer.group))
            NoticeAudioClient.popup();
    }
    private static float seconds(long nanos) {return nanos*1.e-9F;}
    private static void fit(String message,int x,int y,int room,int color,float alpha) {
        float scale=Math.min(1F,room/(float)Math.max(1,SmoothFont.get().getStringWidth(message)));
        GlassNotice.label(SmoothFont.get(),message,x,y,scale,color,alpha);
    }
    private static void center(String message,int left,int y,int width,int color,float alpha) {
        float scale=Math.min(1F,(width-8F)/Math.max(1,SmoothFont.get().getStringWidth(message)));
        float x=left+(width-SmoothFont.get().getStringWidth(message)*scale)*.5F;
        GlassNotice.label(SmoothFont.get(),message,x,y,scale,color,alpha);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void draw(RenderGameOverlayEvent.Post event) {
        if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL)return;
        Minecraft mc=Minecraft.getMinecraft();
        Offer offer=latest;
        if(offer==null||session!=mc.getConnection()||!offer.available(mc)||mc.currentScreen!=null
                ||mc.gameSettings.hideGUI||mc.gameSettings.showDebugInfo||SmoothLines.trackingConflict()
                ||RuneAcquisitionToast.trackingConflict()||combat(mc,event.getPartialTicks()))return;
        if(offer.seen>=NOTICE_TIME)return;
        long now=System.nanoTime();
        float frame=offer.paintAt==0L?.016F:Math.max(.001F,Math.min(.075F,seconds(now-offer.paintAt)));
        offer.paintAt=now;
        float elapsed=offer.seen;
        ScaledResolution r=event.getResolution();
        int screenWidth=r.getScaledWidth(), screenHeight=r.getScaledHeight();
        int width=Math.min(228,screenWidth-152);
        if(width<130)return;
        int height=61, left=(screenWidth-width)/2;
        int base=SystemNotice.reserveTop(mc,r,left,width);
        if(left+width>=QuestNoticeOverlay.glassTrackerLeft(screenWidth))
            base=Math.max(base,QuestNoticeOverlay.glassStackBottom(screenHeight)+5);
        base=SystemNotice.avoidGlass(left,width,base,height,screenHeight/2-height);
        int limit=screenHeight/2;
        // Leave room for the low waypoint, including when the small-screen chat moves it up.
        if(screenWidth<460&&GateClient.target!=null)limit=Math.min(limit,screenHeight-154);
        GlassMotion.Pose pose=GlassMotion.popup(elapsed,NOTICE_TIME-elapsed,0,-4,0,-4);
        int y=base+pose.dy;
        if(y<3||y+height+3>limit||SystemNotice.overlapsGlass(left,width,y-2,height+5))return;
        // Time behind another card does not use up this preview. The offer deadline itself stays unchanged.
        offer.seen+=frame;
        cue(offer,pose);
        GlassNotice.popup(left,y,width,height,BLUE,pose,true);
        GlassNotice.glyph("quest",left+14,y+14,BLUE,pose.alpha);
        fit(text("title"),left+25,y+8,width-32,WHITE,pose.alpha);
        fit(identity(offer),left+10,y+23,width-20,DIM,pose.alpha);
        fit(terms(offer),left+10,y+36,width-20,DIM,pose.alpha);
        String prompt=KEY.getKeyCode()==Keyboard.KEY_NONE?text("click"):text("key",KEY.getDisplayName());
        fit(prompt,left+10,y+49,width-20,BLUE,pose.alpha);
    }

    private static final class OfferScreen extends GuiScreen {
        final Offer offer;
        private final long born=System.nanoTime();
        private long closeAt;
        private float closeDuration=CLOSE;
        private String status;

        OfferScreen(Offer offer) {this.offer=offer;}
        @Override public boolean doesGuiPauseGame() {return false;}
        @Override public void onGuiClosed() {closedAt=System.nanoTime();}
        private int panelWidth() {return Math.min(242,width-16);}
        private int left() {return (width-panelWidth())/2;}
        private int top() {return (height-124)/2;}
        private int buttonWidth() {return (panelWidth()-28)/2;}
        private int buttonX(boolean hire) {return left()+10+(hire?0:buttonWidth()+8);}

        void finish(String reason) {
            if(closeAt!=0L)return;
            status=reason;
            closeDuration=reason==null?CLOSE:.85F;
            closeAt=System.nanoTime();
        }
        @Override public void updateScreen() {
            if(!offer.inWorld(mc)||mc.getConnection()!=session) {mc.displayGuiScreen(null);return;}
            if(!offer.available(mc))finish("stale");
            if(closeAt!=0L&&seconds(System.nanoTime()-closeAt)>=closeDuration)mc.displayGuiScreen(null);
        }
        private boolean hit(int mx,int my,boolean hire,int y) {
            int x=buttonX(hire);
            return mx>=x&&mx<x+buttonWidth()&&my>=y+91&&my<y+113;
        }
        private boolean waiting() {return offer.group.equals(pending);}
        private void button(int mx,int my,boolean hire,int y,float alpha) {
            int x=buttonX(hire), color=hire?0xa1efbf:0xccd5d7;
            boolean hover=hit(mx,my,hire,y)&&!waiting()&&closeAt==0L;
            GlassNotice.shell(x,y+91,buttonWidth(),22,color,alpha*(hover?1F:.75F));
            center(text(hire?"accept":"refuse"),x,y+98,buttonWidth(),color,alpha);
        }
        @Override public void drawScreen(int mx,int my,float partialTicks) {
            int left=left(), w=panelWidth();
            long now=System.nanoTime();
            float elapsed=seconds(now-born);
            float remaining=closeAt==0L?1F:Math.max(0F,closeDuration-seconds(now-closeAt));
            GlassMotion.Pose pose=GlassMotion.popup(elapsed,remaining,0,6,0,6);
            int y=top()+pose.dy;
            cue(offer,pose);
            GlassNotice.popup(left,y,w,124,BLUE,pose,true);
            GlassNotice.glyph("quest",left+16,y+17,BLUE,pose.alpha);
            fit(text("title"),left+30,y+12,w-38,WHITE,pose.alpha);
            fit(identity(offer),left+12,y+35,w-24,WHITE,pose.alpha);
            fit(terms(offer),left+12,y+52,w-24,DIM,pose.alpha);
            center(text(status!=null?status:waiting()?"sending":"escape"),left,y+73,w,BLUE,pose.alpha);
            button(mx,my,true,y,pose.alpha);
            button(mx,my,false,y,pose.alpha);
        }
        @Override protected void mouseClicked(int mx,int my,int button) throws IOException {
            if(button!=0||closeAt!=0L||waiting()||!offer.available(mc)||session!=mc.getConnection()
                    ||seconds(System.nanoTime()-born)<OPEN)return;
            boolean hire=hit(mx,my,true,top());
            if(!hire&&!hit(mx,my,false,top()))return;
            pending=offer.group;pendingAt=System.nanoTime();
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK,.5F,1F);
            MercenaryOfferNetwork.respond(offer.group,hire);
        }
        @Override protected void keyTyped(char typed,int key) throws IOException {
            if(key==Keyboard.KEY_ESCAPE)finish(null);
        }
    }
}
