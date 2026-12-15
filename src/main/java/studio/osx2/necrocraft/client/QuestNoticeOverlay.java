package studio.osx2.necrocraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import studio.osx2.necrocraft.NecroSounds;
import net.minecraft.network.INetHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SystemShop;

@Mod.EventBusSubscriber(modid=NecroCraft.ID, value=Side.CLIENT)
public final class QuestNoticeOverlay {
    private static final long SHOW_NANOS = 4_100_000_000L;
    private static final long SLIDE = 430_000_000L;
    private static final int BLUE=0xff87dafa, GREEN=0xff8fe2ac, RED=0xfffa7886;
    private static final Deque<Notice> queue=new ArrayDeque<>();
    private static Notice active;
    private static INetHandler connection;
    private static Integer lastSerial;
    private static long remaining, lastFrame;
    private static boolean boss;
    private static int bossBottom;
    private QuestNoticeOverlay() {}

    private static final class Notice {
        final int type, failures, seconds;
        final SystemClient.Row row;
        Notice(int type,int failures,SystemClient.Row row,int ticks){
            this.type=type; this.failures=failures; this.row=row; this.seconds=Math.max(0,ticks/20);
        }
        boolean red(){return type==3||type==5;}
        int color(){return red()?RED:type==4?GREEN:BLUE;}
        String heading(){return text(type==5?"failures": "notice."+type,failures);}
    }

    static String text(String key,Object... values){return I18n.format("necrocraft.quest_hud."+key,values);}
    static String name(SystemClient.Row row){return I18n.format("necrocraft.system.quest."+row.id+".name");}
    static String description(SystemClient.Row row){return text("objective."+row.id);}
    static String reward(SystemClient.Row row){return text("reward",row.exp,row.levels,SystemShop.QUEST);}
    static String clock(int seconds){return String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);}

    private static void reset(INetHandler handle){
        connection=handle; lastSerial=null; queue.clear(); active=null; remaining=0; lastFrame=0;
        SystemClient.rows=new SystemClient.Row[0]; SystemClient.failures=0;
    }

    static void receive(INetHandler handle,int notice,int serial,int failures,SystemClient.Row row,int ticks){
        if(connection!=handle){
            // receive is called after updating the page, so preserve the new payload on first connection.
            SystemClient.Row[] current=SystemClient.rows;
            reset(handle); SystemClient.rows=current; SystemClient.failures=failures;
        }
        if(notice<1||notice>5||(notice!=5&&row==null)||(lastSerial!=null&&serial==lastSerial))return;
        lastSerial=serial;
        if(notice>=3){
            queue.removeIf(p->p.type<3);
            if(active!=null&&active.type<3)retract();
        }
        if(notice>=4){
            queue.removeIf(p->p.type==3);
            if(active!=null&&active.type==3)retract();
        }
        while(queue.size()>=8)queue.removeFirst();
        queue.addLast(new Notice(notice,failures,row,ticks));
    }

    // When superseded, mirror the current entrance fraction instead of snapping off-screen.
    private static void retract(){
        remaining=Math.max(0,Math.min(Math.min(remaining,SHOW_NANOS-remaining),SLIDE));
    }

    @SubscribeEvent public static void pre(RenderGameOverlayEvent.Pre e){
        if(e.getType()==RenderGameOverlayEvent.ElementType.ALL){boss=false;bossBottom=0;}
    }

    @SubscribeEvent(receiveCanceled=true) public static void seeBoss(RenderGameOverlayEvent.BossInfo e){
        if(e.getBossInfo().getPercent()>0){boss=true;bossBottom=Math.max(bossBottom,e.getY()+Math.max(28,e.getIncrement()));}
    }

    private static String binding(Minecraft mc){
        for(KeyBinding k:mc.gameSettings.keyBindings)
            if("key.necrocraft.bestiary".equals(k.getKeyDescription()))
                return GameSettings.getKeyDisplayString(k.getKeyCode());
        return "B";
    }

    @SubscribeEvent public static void draw(RenderGameOverlayEvent.Post e){
        if(e.getType()!=RenderGameOverlayEvent.ElementType.ALL)return;
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.getConnection()!=connection)reset(mc.getConnection());
        if(mc.world==null||mc.player==null)return;
        long now=System.nanoTime();
        long elapsed=lastFrame==0?0:Math.min(250_000_000L,now-lastFrame);
        lastFrame=now;
        if(mc.gameSettings.hideGUI||mc.currentScreen!=null)return;
        boolean announcement=SystemNotice.occupiesQuestLane(mc);
        if(!boss&&!announcement){
            if(active!=null){remaining-=elapsed;if(remaining<=0)active=null;}
            if(active==null&&!queue.isEmpty()){
                active=queue.removeFirst();remaining=SHOW_NANOS;
                if(active.type==3)mc.player.playSound(NecroSounds.WAKE,.65F,1.15F);
            }
        }

        FontRenderer f=mc.fontRenderer;
        int w=e.getResolution().getScaledWidth(),h=e.getResolution().getScaledHeight();
        int width=Math.min(168,Math.max(138,(w-10)/3));
        if(width<90)return;
        int x=w-width-5,y=5;
        if(boss)y=Math.max(y,bossBottom+4);
        boolean ru="ru_ru".equalsIgnoreCase(mc.gameSettings.language);
        SystemClient.Row row=SystemClient.rows.length==0?null:SystemClient.rows[0];
        if(row!=null && (!boss || y+17<h/2)){
            boolean ready=row.status==2;
            String top=ready?text("claim_hint"):name(row);
            String timed=ready?"":text("tracking",row.progress,row.target,clock(SystemClient.secondsToRefresh()));
            if(!ready && "gate_race".equals(row.id) && SystemClient.raceAt!=0){
                int seconds=(int)Math.max(0,(SystemClient.raceAt-now+999_999_999L)/1_000_000_000L);
                timed=seconds==0?(ru?"Повтори во вратах D":"Retry at a D gate"):(ru?"Полая Луна: ":"Hollow Moon: ")+clock(seconds);
            }
            int ink=ready?GREEN:BLUE;
            if(boss||announcement){
                capsule(x,y,width,15,ink,255);
                label(f,timed.isEmpty()?top:timed,x+7,y+3,width-13,ink,255);
                return;
            }
            capsule(x,y,width,27,ink,255);
            if((now/420_000_000L)%2==0)f.drawStringWithShadow("!",x+7,y+4,ink);
            label(f,top,x+14,y+4,width-19,ink,255);
            String key="["+binding(mc)+"]";
            int keyWidth=Math.min(35,f.getStringWidth(key));
            label(f,timed.isEmpty()?text("claim"):timed,x+7,y+15,width-18-keyWidth,0xffeeeaf4,255);
            label(f,key,x+width-6-keyWidth,y+15,keyWidth,0xffb4abcf,255);
            y+=31;
        }

        if(boss||announcement||active==null)return;
        Notice a=active;
        String body=a.type==1?name(a.row)+" · "+clock(a.seconds)
                :a.type==2||a.type==3?name(a.row)
                :a.type==4?compactReward(a.row):(ru?"3 провала → зона червя":"3 failures → worm zone");
        // Both directions use exactly the same distance and zero-velocity endpoints.
        float t=Math.min(1F,Math.min(SHOW_NANOS-remaining,remaining)/(float)SLIDE);
        float shown=t*t*(3F-2F*t);
        x+=Math.round((width+6)*(1F-shown));
        int alpha=Math.round(255*shown);
        if(alpha<16)return;
        capsule(x,y,width,26,a.color(),alpha);
        String heading=a.type==1?(ru?"Новое задание":"New quest"):a.heading();
        label(f,heading,x+7,y+3,width-12,a.color(),alpha);
        label(f,body,x+7,y+14,width-12,0xfff2edf6,alpha);
    }

    private static String compactReward(SystemClient.Row row){
        boolean ru="ru_ru".equalsIgnoreCase(Minecraft.getMinecraft().gameSettings.language);
        return ru?row.exp+" XP · "+row.levels+" ур. · "+SystemShop.QUEST+" монет"
                :row.exp+" XP · "+row.levels+" lvls · "+SystemShop.QUEST+" coins";
    }

    private static void capsule(int x,int y,int w,int h,int ink,int alpha){
        Gui.drawRect(x+3,y+1,x+w+1,y+h+2,withAlpha(0x00070a14,alpha/3));
        Gui.drawRect(x+2,y,x+w-2,y+h,withAlpha(0x00363349,alpha));
        Gui.drawRect(x,y+2,x+w,y+h-2,withAlpha(0x00363349,alpha));
        Gui.drawRect(x+2,y+2,x+w-2,y+h-2,withAlpha(0x00171323,alpha*94/100));
        Gui.drawRect(x+2,y+5,x+4,y+h-5,withAlpha(ink,alpha));
    }

    private static int withAlpha(int c,int a){return (a<<24)|(c&0xffffff);}

    private static void label(FontRenderer f,String value,int x,int y,int width,int c,int a){
        if(f.getStringWidth(value)>width)value=f.trimStringToWidth(value,Math.max(0,width-f.getStringWidth("…")))+"…";
        f.drawStringWithShadow(value,x,y,withAlpha(c,a));
    }
}
