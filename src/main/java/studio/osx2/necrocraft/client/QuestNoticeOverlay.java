package studio.osx2.necrocraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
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
    private static final int BLUE=0x87dafa, GREEN=0x8fe2ac, RED=0xfa7886;
    private static final int PALE=0xf2edf6, MUTED=0xb4c5d5;
    private static final float TITLE_SCALE=1.0F, BODY_SCALE=.92F;
    private static final int TITLE_STEP=12, BODY_STEP=11;
    private static final Deque<Notice> queue=new ArrayDeque<>();
    private static Notice active;
    private static INetHandler connection;
    private static Integer lastSerial;
    private static boolean seenState;
    private static long remaining, lastFrame;
    private static boolean boss;
    private static int bossBottom;
    private QuestNoticeOverlay() {}

    private static final class Notice {
        final int type, failures, seconds;
        final SystemClient.Row row;
        final net.minecraft.world.World world=Minecraft.getMinecraft().world;
        final boolean initial;
        boolean sounded;
        Notice(int type,int failures,SystemClient.Row row,int ticks,boolean initial){
            this.type=type; this.failures=failures; this.row=row; this.seconds=Math.max(0,ticks/20);
            this.initial=initial;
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
        connection=handle; lastSerial=null; seenState=false; queue.clear(); active=null; remaining=0; lastFrame=0;
        SystemClient.rows=new SystemClient.Row[0]; SystemClient.failures=0;
    }

    static void receive(INetHandler handle,int notice,int serial,int failures,SystemClient.Row row,int ticks){
        if(connection!=handle){
            // receive is called after updating the page, so preserve the new payload on first connection.
            SystemClient.Row[] current=SystemClient.rows;
            reset(handle); SystemClient.rows=current; SystemClient.failures=failures;
        }
        // On reconnect, the first snapshot can include a stored notice. Keep its old visual behavior.
        boolean initial=!seenState;
        seenState=true;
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
        queue.addLast(new Notice(notice,failures,row,ticks,initial));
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

    static int glassBossBottom(){return bossBottom;}

    private static int glassTrackerWidth(int w){return Math.min(168,Math.max(138,(w-10)/3));}

    static int glassTrackerLeft(int w){return w-glassTrackerWidth(w)-5;}

    private static boolean russian(Minecraft mc) {
        return "ru_ru".equalsIgnoreCase(mc.gameSettings.language);
    }

    private static String trackerTop(SystemClient.Row row) {
        return row.status==2?text("claim_hint"):name(row);
    }

    private static String trackerTime(SystemClient.Row row,long now,boolean ru) {
        if(row.status==2)return "";
        if("gate_race".equals(row.id)&&SystemClient.raceAt!=0){
            int seconds=(int)Math.max(0,(SystemClient.raceAt-now+999_999_999L)/1_000_000_000L);
            return seconds==0?(ru?"Повтори во вратах D":"Retry at a D gate"):
                    (ru?"Полая Луна: ":"Hollow Moon: ")+clock(seconds);
        }
        return text("tracking",row.progress,row.target,clock(SystemClient.secondsToRefresh()));
    }

    private static List<String> lines(FontRenderer f,String value,int max,float scale) {
        return f.listFormattedStringToWidth(value,Math.max(14,(int)Math.floor(max/scale)-1));
    }

    private static int trayKeyWidth(FontRenderer f,String key) {
        return Math.min(42,(int)Math.ceil(GlassNotice.width(f,key,BODY_SCALE)));
    }

    private static String noticeHeading(Notice a,boolean ru) {
        return a.type==1?(ru?"Новое задание":"New quest"):a.heading();
    }

    private static String noticeBody(Notice a,boolean ru) {
        return a.type==1?name(a.row)+" · "+clock(a.seconds)
                :a.type==2||a.type==3?name(a.row)
                :a.type==4?compactReward(a.row):(ru?"3 провала → зона червя":"3 failures → worm zone");
    }

    static int glassTrackerBottom(int h){
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.world==null||mc.player==null||mc.gameSettings.hideGUI||mc.currentScreen!=null
                ||SystemClient.rows.length==0)return 0;
        int y=boss?Math.max(5,bossBottom+4):5;
        if(boss&&y+17>=h/2)return 0;
        FontRenderer f=SmoothFont.get();
        int width=glassTrackerWidth(new ScaledResolution(mc).getScaledWidth());
        SystemClient.Row row=SystemClient.rows[0];
        String title=trackerTop(row), timed=trackerTime(row,System.nanoTime(),russian(mc));
        if(boss||SystemNotice.occupiesQuestLane(mc))
            return y+9+BODY_STEP*lines(f,timed.isEmpty()?title:timed,width-29,BODY_SCALE).size();
        String key="["+binding(mc)+"]";
        return y+10+TITLE_STEP*lines(f,"§l"+title,width-31,TITLE_SCALE).size()
                +BODY_STEP*lines(f,timed.isEmpty()?text("claim"):timed,width-21-trayKeyWidth(f,key),BODY_SCALE).size();
    }

    static int glassStackBottom(int h){
        Minecraft mc=Minecraft.getMinecraft();
        int bottom=glassTrackerBottom(h);
        if(boss||SystemNotice.occupiesQuestLane(mc)||active==null)return bottom;
        int width=glassTrackerWidth(new ScaledResolution(mc).getScaledWidth());
        FontRenderer f=SmoothFont.get();
        boolean ru=russian(mc);
        return (bottom==0?5:bottom+4)+10+
                TITLE_STEP*lines(f,"§l"+noticeHeading(active,ru),width-31,TITLE_SCALE).size()+
                BODY_STEP*lines(f,noticeBody(active,ru),width-20,BODY_SCALE).size()+2;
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

        FontRenderer f=SmoothFont.get();
        int w=e.getResolution().getScaledWidth(),h=e.getResolution().getScaledHeight();
        int width=glassTrackerWidth(w);
        if(width<90)return;
        int x=glassTrackerLeft(w),y=5;
        if(boss)y=Math.max(y,bossBottom+4);
        boolean ru=russian(mc);
        SystemClient.Row row=SystemClient.rows.length==0?null:SystemClient.rows[0];
        if(row!=null && (!boss || y+17<h/2)){
            boolean ready=row.status==2;
            String top=trackerTop(row),timed=trackerTime(row,now,ru);
            int ink=ready?GREEN:BLUE;
            if(boss||announcement){
                List<String> shortLines=lines(f,timed.isEmpty()?top:timed,width-29,BODY_SCALE);
                int height=9+shortLines.size()*BODY_STEP;
                GlassNotice.shell(x,y,width,height,ink,1F);
                GlassNotice.glyph("quest",x+12,y+height*.5F,ink,.88F);
                int rowY=y+5;
                for(String line:shortLines){
                    GlassNotice.label(f,line,x+21,rowY,BODY_SCALE,PALE,1F);
                    rowY+=BODY_STEP;
                }
                return;
            }
            String key="["+binding(mc)+"]";
            int keyWidth=trayKeyWidth(f,key);
            List<String> heads=lines(f,"§l"+top,width-31,TITLE_SCALE);
            List<String> details=lines(f,timed.isEmpty()?text("claim"):timed,width-21-keyWidth,BODY_SCALE);
            int height=10+heads.size()*TITLE_STEP+details.size()*BODY_STEP;
            GlassNotice.shell(x,y,width,height,ink,1F);
            GlassNotice.glyph("quest",x+12,y+10.5F,ink,(now/420_000_000L)%2==0?1F:.68F);
            int rowY=y+5;
            for(String line:heads){
                GlassNotice.label(f,line,x+22,rowY,TITLE_SCALE,ink,1F);
                rowY+=TITLE_STEP;
            }
            GlassNotice.label(f,key,x+width-9-keyWidth,rowY,BODY_SCALE,MUTED,1F);
            for(String line:details){
                GlassNotice.label(f,line,x+9,rowY,BODY_SCALE,PALE,1F);
                rowY+=BODY_STEP;
            }
            y+=height+4;
        }

        if(boss||announcement||active==null)return;
        Notice a=active;
        // The same distance in both directions keeps retract() continuous when superseded.
        GlassMotion.Pose pose=GlassMotion.popup((SHOW_NANOS-remaining)/1_000_000_000F,
                remaining/1_000_000_000F,5,2,5,2);
        if(!pose.visible())return;
        x+=pose.dx;
        y+=pose.dy;
        float opacity=pose.alpha;
        List<String> heads=lines(f,"§l"+noticeHeading(a,ru),width-31,TITLE_SCALE);
        List<String> notes=lines(f,noticeBody(a,ru),width-20,BODY_SCALE);
        int height=10+heads.size()*TITLE_STEP+notes.size()*BODY_STEP;
        if(!a.sounded) {a.sounded=true; if(!a.initial&&a.world==mc.world)NoticeAudioClient.popup();}
        GlassNotice.popup(x,y,width,height,a.color(),pose);
        GlassNotice.glyph("quest",x+12,y+10.5F,a.color(),opacity);
        int rowY=y+5;
        for(String line:heads){
            GlassNotice.label(f,line,x+22,rowY,TITLE_SCALE,a.color(),opacity);
            rowY+=TITLE_STEP;
        }
        for(String line:notes){
            GlassNotice.label(f,line,x+9,rowY,BODY_SCALE,PALE,opacity);
            rowY+=BODY_STEP;
        }
    }

    private static String compactReward(SystemClient.Row row){
        boolean ru="ru_ru".equalsIgnoreCase(Minecraft.getMinecraft().gameSettings.language);
        return ru?row.exp+" XP · "+row.levels+" ур. · "+SystemShop.QUEST+" монет"
                :row.exp+" XP · "+row.levels+" lvls · "+SystemShop.QUEST+" coins";
    }

}
