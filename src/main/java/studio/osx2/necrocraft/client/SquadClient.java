package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLiving;
import net.minecraft.network.INetHandler;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SquadRules;
import studio.osx2.necrocraft.SquadStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class SquadClient extends Gui {
    static final KeyBinding KEY=new KeyBinding("key.necrocraft.squad",Keyboard.KEY_F8,"key.categories.necrocraft");
    private static final String[] ORDERS={"follow","stay","guard","passive"};

    private static final int[] COLORS={0xffa3d0ad,0xffe3b57e,0xff97bedc,0xffbb9edb};
    private static final Row[] ROWS=new Row[SquadRules.LIMIT];
    private static final ServantType[] TYPES=ServantType.values();
    private static Object world,player;
    private static INetHandler connection;
    private static long received;
    static boolean protection;

    static final class Row {
        final int number;
        SquadStatus.Entry data;
        final QueenBarMotion hp;
        EntityLiving portrait;
        long orderChanged;
        Row(int number,SquadStatus.Entry data) {
            this.number=number;this.data=data;
            hp=new QueenBarMotion(fraction(),now());
        }
        float fraction() {return data.maxHealth>0?data.health/data.maxHealth:0;}
        ServantType type() {return data.type>0?TYPES[data.type-1]:null;}
        String name() {
            ServantType t=type();
            return t==null?text("queen_unavailable"):I18n.format(t.isQueen()?t.queenVariant.nameKey():"necrocraft.bestiary.mob."+t.id.getResourcePath());
        }
        boolean far() {return data.loaded() && data.distance>=SquadRules.FAR;}
        String status() {
            if((data.flags&SquadRules.OTHER_WORLD)!=0) return text("other_world");
            if(!data.loaded()) return text("unavailable");
            if(far()) return text("far",data.distance);
            return text("distance",data.distance);
        }
        void update(SquadStatus.Entry next) {
            if(data.type!=next.type) portrait=null;
            if(data.order!=next.order) orderChanged=System.nanoTime();
            data=next;
        }
    }

    private SquadClient() {}
    static String text(String key,Object... args) {return I18n.format("necrocraft.squad."+key,args);}
    static double now() {return System.nanoTime()*1e-9;}
    static String order(Row row) {return PetPanel.text(ORDERS[row.data.order]);}
    static String command(int action) {return PetPanel.text(action<ORDERS.length?ORDERS[action]:"recall");}
    static int color(Row row) {return row.data.loaded() && !row.far()?COLORS[row.data.order]:0xffa3939c;}
    private static void sync(Minecraft mc) {
        if(mc.world==world && mc.player==player && mc.getConnection()==connection) return;
        world=mc.world;player=mc.player;connection=mc.getConnection();received=0;protection=false;
        java.util.Arrays.fill(ROWS,null);
    }
    static boolean fresh() {
        sync(Minecraft.getMinecraft());
        return received!=0 && System.nanoTime()-received<3_000_000_000L;
    }
    static List<Row> rows() {
        List<Row> list=new ArrayList<>(ROWS.length);
        if(fresh()) for(Row row:ROWS) if(row!=null) list.add(row);
        return list;
    }
    static Row find(UUID id) {
        if(id!=null && fresh()) for(Row row:ROWS) if(row!=null && row.data.id.equals(id)) return row;
        return null;
    }
    public static void receive(INetHandler handler,int dimension,boolean protect,SquadStatus.Entry[] entries) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            sync(mc);
            if(mc.player==null || mc.world==null || connection!=handler || mc.player.dimension!=dimension) return;
            received=System.nanoTime();
            protection=protect;
            for(int slot=0;slot<ROWS.length;slot++) {
                Row row=ROWS[slot];
                if(row==null) continue;
                boolean keep=false;
                for(SquadStatus.Entry next:entries) if(row.data.id.equals(next.id)) {row.update(next);keep=true;break;}
                if(!keep) ROWS[slot]=null;
            }
            for(SquadStatus.Entry next:entries) if(find(next.id)==null) {
                for(int i=0;i<ROWS.length;i++) if(ROWS[i]==null) {ROWS[i]=new Row(i+1,next);break;}
            }
        });
    }
    static boolean open() {
        if(!KEY.isPressed()) return false;
        while(KEY.isPressed()) { /* Drain repeat events. */ }
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.currentScreen!=null || mc.player==null || !mc.player.isEntityAlive() || mc.player.isSpectator()
                || RitualWheel.keyDown(RitualWheel.KEY) || RitualWheel.keyDown(SummonWheel.KEY)) return false;
        mc.displayGuiScreen(new SquadScreen(mc.world,mc.player));
        return true;
    }

    static void portrait(Minecraft mc,Row row,int cx,int cy,int size,float yaw) {
        RitualGilding.gem(cx,cy,size/2+2,0xffa7805d);
        RitualGilding.gem(cx,cy,size/2+1,row.far()?0xff312a35:0xff43313e);
        ServantType type=row.type();
        if(type==null) {
            mc.fontRenderer.drawString("?",cx-3,cy-4,0xffd4b9a2);
            return;
        }
        if(row.portrait==null) row.portrait=type.create(mc.world);
        if(row.portrait!=null) PetPanel.model(row.portrait,cx,cy+size/3,size*2/3,yaw);
    }
    static void health(Row row,int x,int y,int w,int h) {
        row.hp.update(row.fraction(),now());
        drawRect(x,y,x+w,y+h,0xff362631);
        if(!row.data.loaded()) return;
        int trail=(int)Math.round(w*row.hp.trail()),fill=(int)Math.round(w*row.hp.fill());
        int shade=row.far()?0xff8a798b:row.fraction()<=.3?0xffdf727c:0xff8cbd9c;
        if(trail>0) drawRect(x,y,x+trail,y+h,0xffac734c);
        if(fill>0) {
            drawRect(x,y,x+fill,y+h,shade);
            if(h>2) drawRect(x,y,x+fill,y+1,RitualGilding.mix(shade,0xffffdfb6,.55F));
        }
    }

    @SubscribeEvent public static void hud(RenderGameOverlayEvent.Post event) {
        if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.world==null || mc.player==null || !mc.player.isEntityAlive() || mc.player.isSpectator()
                || mc.currentScreen!=null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo || ParrotScoutCamera.isViewing()) return;
        List<Row> list=rows();
        if(list.isEmpty()) return;
        final int x=7, cellW=21, cellH=23;
        int cols=Math.min(3,list.size());
        int w=cols*cellW,h=((list.size()+cols-1)/cols)*cellH;
        int width=event.getResolution().getScaledWidth(),height=event.getResolution().getScaledHeight();
        int vanillaHeight=Math.max(GuiIngameForge.left_height,GuiIngameForge.right_height);
        int y=height-Math.max(56,vanillaHeight+10)-h-13;
        if (x+w<=width/2-122) y=height-h-8;
        if(y<5 || x+w>width-7) return;
        GlStateManager.pushMatrix();
        GlStateManager.disableDepth();
        try {
            for(int i=0;i<list.size();i++) {
                Row row=list.get(i);
                int left=x+i%cols*cellW,top=y+i/cols*cellH;
                float missing=row.data.loaded()?1-Math.max(0,Math.min(1,row.fraction())):0;
                health(row,left+3,top+19,14,2);
                float alert=Math.min(1,missing*.82F+(float)row.hp.impact(now())*.65F);
                drawRect(left,top,left+20,top+19,RitualGilding.mix(0xff49354f,0xffde764f,alert));
                drawRect(left+1,top+1,left+19,top+18,RitualGilding.mix(0xff282034,0xff773d50,alert));
                miniPortrait(mc,row,left,top,event.getResolution().getScaleFactor());
                if(missing>=.55F) mc.fontRenderer.drawStringWithShadow("!",left+15,top+1,0xffffd994);
            }
        } finally {
            GlStateManager.color(1,1,1,1);
            GlStateManager.popMatrix();
        }
    }

    private static void miniPortrait(Minecraft mc,Row row,int x,int y,int scale) {
        if(row.type()==null) {mc.fontRenderer.drawStringWithShadow("?",x+7,y+5,0xffffdda7);return;}
        if(row.portrait==null) row.portrait=row.type().create(mc.world);
        float lightX=OpenGlHelper.lastBrightnessX,lightY=OpenGlHelper.lastBrightnessY;
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor((x+1)*scale,mc.displayHeight-(y+18)*scale,18*scale,17*scale);
            GlStateManager.color(1,1,1,1);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
            PetPanel.model(row.portrait,x+10,y+16,14,10);
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lightX,lightY);
            GL11.glPopAttrib();
        }
    }
}
