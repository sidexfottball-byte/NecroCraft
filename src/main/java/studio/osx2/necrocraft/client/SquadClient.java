package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.util.ResourceLocation;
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

    static final int[] COLORS={0xffa3d0ad,0xffe3b57e,0xff97bedc,0xffbb9edb};
    private static final ResourceLocation HUD_FILIGREE =
            new ResourceLocation(NecroCraft.ID, "textures/gui/squad_hud_filigree.png");
    private static final int CARD_WIDTH = 36, CARD_HEIGHT = 46, CARD_STEP = 26;
    private static final double MAX_HUD_SCALE = .36;
    private static final int HOTBAR_HALF_WIDTH = 91;
    private static final Row[] ROWS=new Row[SquadRules.LIMIT];
    private static final ServantType[] TYPES=ServantType.values();
    private static final EntityEquipmentSlot[] EQUIPMENT=EntityEquipmentSlot.values();
    private static Object world,player;
    private static INetHandler connection;
    private static long received;
    static boolean protection,foreign;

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
        world=mc.world;player=mc.player;connection=mc.getConnection();received=0;protection=false;foreign=false;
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
    public static void receive(INetHandler handler,int dimension,boolean protect,boolean others,SquadStatus.Entry[] entries) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            sync(mc);
            if(mc.player==null || mc.world==null || connection!=handler || mc.player.dimension!=dimension) return;
            received=System.nanoTime();
            protection=protect;
            foreign=others;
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
            if(entries.length>0) for(Entity entity:mc.world.loadedEntityList) {
                if(!(entity instanceof EntityLiving)) continue;
                for(Row row:ROWS) if(row!=null && row.data.id.equals(entity.getUniqueID())) {
                    copyAppearance((EntityLiving)entity,preview(mc,row));
                    break;
                }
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
        RitualGilding.gem(cx,cy,size/2+2,0xff347bb8);
        RitualGilding.gem(cx,cy,size/2+1,row.far()?0xff1a2537:0xff10294a);
        ServantType type=row.type();
        if(type==null) {
            SmoothFont.get().drawString("?",cx-3,cy-4,0xffd4b9a2);
            return;
        }
        PetPanel.modelInFrame(preview(mc,row),cx,cy-size/2+4,size-8,size-8,yaw);
    }

    static EntityLiving preview(Minecraft mc,Row row) {
        ServantType type=row.type();
        if(row.portrait==null && type!=null) row.portrait=type.create(mc.world);
        return row.portrait;
    }

    static void copyAppearance(EntityLiving source,EntityLiving portrait) {
        if(portrait==null) return;
        if(source instanceof EntitySheep && portrait instanceof EntitySheep) {
            ((EntitySheep)portrait).setFleeceColor(((EntitySheep)source).getFleeceColor());
            ((EntitySheep)portrait).setSheared(((EntitySheep)source).getSheared());
        } else if(source instanceof EntityParrot && portrait instanceof EntityParrot) {
            ((EntityParrot)portrait).setVariant(((EntityParrot)source).getVariant());
        } else if(source instanceof EntityHorse && portrait instanceof EntityHorse) {
            ((EntityHorse)portrait).setHorseVariant(((EntityHorse)source).getHorseVariant());
        }
        for(EntityEquipmentSlot slot:EQUIPMENT) {
            ItemStack stack=source.getItemStackFromSlot(slot);
            if(!ItemStack.areItemStacksEqual(stack,portrait.getItemStackFromSlot(slot))) portrait.setItemStackToSlot(slot,stack.copy());
        }
    }
    static void health(Row row,int x,int y,int w,int h) {
        row.hp.update(row.fraction(),now());
        drawHealth(row,x,y,w,h);
    }

    private static void drawHealth(Row row,int x,int y,int w,int h) {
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
        ScaledResolution resolution=event.getResolution();
        int width=resolution.getScaledWidth(),height=resolution.getScaledHeight();
        int available=width/2-HOTBAR_HALF_WIDTH-8;
        int fanWidth=CARD_WIDTH+(list.size()-1)*CARD_STEP+14;
        boolean besideHotbar=available>=fanWidth*.24;
        double hudScale=besideHotbar?Math.min(MAX_HUD_SCALE,available/(double)fanWidth):MAX_HUD_SCALE;
        double x=3+7*hudScale,y=height-(besideHotbar?1:49)-(CARD_HEIGHT+17)*hudScale;
        double time=now();
        double middle=(list.size()-1)/2.0;
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthWrite=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        GlStateManager.pushMatrix();
        GlStateManager.disableDepth();
        try {
            for(int i=0;i<list.size();i++) {
                double spread=i-middle;
                drawCard(mc,list.get(i),x+i*CARD_STEP*hudScale,y,spread,time,hudScale,i==list.size()-1);
            }
        } finally {
            if(depth) GlStateManager.enableDepth();
            GlStateManager.depthMask(depthWrite);
            GlStateManager.color(1,1,1,1);
            GlStateManager.popMatrix();
        }
    }

    private static void drawCard(Minecraft mc,Row row,double x,double y,double spread,double time,
                                 double hudScale,boolean front) {
        row.hp.update(row.fraction(),time);
        float bloom=(float)(.5+.5*Math.sin(time*2.35+row.number*.78));
        float entry=(float)(1-row.hp.entrance(time));
        float commandPulse=row.orderChanged==0 ? 0 : (float)(1-WheelMotion.ease((time-row.orderChanged*1e-9)/.44));
        float hurt=(float)row.hp.impact(time);
        float low=row.data.loaded() && row.fraction()<.40F ? (.4F-row.fraction())*1.1F : 0;
        float alert=Math.min(1,low+hurt*.75F);
        int accent=RitualGilding.mix(color(row),0xffed837a,alert);
        int rim=RitualGilding.mix(0xff6d534c,accent,.44F+bloom*.33F);
        int backing=RitualGilding.mix(0xff221a2b,accent,.13F+bloom*.06F);
        double centerX=x+CARD_WIDTH/2.0*hudScale;
        double centerY=y+(CARD_HEIGHT/2.0+Math.abs(spread)*2.6+Math.sin(time*1.7+row.number)*.95+entry*7)*hudScale;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(centerX,centerY,0);
            GlStateManager.scale(hudScale,hudScale,1);
            GlStateManager.rotate((float)(spread*4.8+Math.sin(time*1.45+row.number)*.75+entry*8),0,0,1);
            GlStateManager.translate(-CARD_WIDTH/2.0,-CARD_HEIGHT/2.0,0);
            bevel(1,3,CARD_WIDTH,CARD_HEIGHT,0x990e0a13);
            bevel(-1,-1,CARD_WIDTH+1,CARD_HEIGHT+1,
                    (Math.round(28+bloom*33+commandPulse*68) << 24) | (accent & 0x00ffffff));
            bevel(0,0,CARD_WIDTH,CARD_HEIGHT,rim);
            bevel(1,1,CARD_WIDTH-1,CARD_HEIGHT-1,0xff19131e);
            bevel(3,3,CARD_WIDTH-3,CARD_HEIGHT-3,backing);
            drawRect(7,8,CARD_WIDTH-7,35,RitualGilding.mix(backing,accent,.12F));
            drawRect(8,10,CARD_WIDTH-8,34,backing);
            filigree(mc,RitualGilding.mix(rim,accent,.47F+bloom*.37F));

            int portraitX=front ? CARD_WIDTH/2 : CARD_WIDTH/2-3;
            EntityLiving portrait=preview(mc,row);
            float turn=(float)(12+Math.sin(time*1.25+row.number)*15);
            if(portrait==null) SmoothFont.get().drawStringWithShadow("?",portraitX-3,18,0xffffdda7);
            else PetPanel.modelInFrame(portrait,portraitX,7,front?22:21,27,turn);
            int barLeft=front ? 7 : 6;
            int barWidth=front ? 22 : 17;
            drawRect(barLeft-1,38,barLeft+barWidth+1,43,0xff1a131f);
            drawHealth(row,barLeft,39,barWidth,3);
            if(alert>.58F) RitualGilding.gem(6,7,2,0xffffbc8d);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static void bevel(int left,int top,int right,int bottom,int argb) {
        drawRect(left+2,top,right-2,top+1,argb);
        drawRect(left+1,top+1,right-1,top+2,argb);
        drawRect(left,top+2,right,bottom-2,argb);
        drawRect(left+1,bottom-2,right-1,bottom-1,argb);
        drawRect(left+2,bottom-1,right-2,bottom,argb);
    }

    private static void filigree(Minecraft mc,int tint) {
        mc.getTextureManager().bindTexture(HUD_FILIGREE);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.color((tint>>16&255)/255F,(tint>>8&255)/255F,(tint&255)/255F,1);
        drawModalRectWithCustomSizedTexture(0,0,0,0,CARD_WIDTH,CARD_HEIGHT,CARD_WIDTH,CARD_HEIGHT);
        GlStateManager.color(1,1,1,1);
        GlStateManager.disableBlend();
    }

}
