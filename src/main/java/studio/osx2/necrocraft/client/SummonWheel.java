package studio.osx2.necrocraft.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.text.TextComponentTranslation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SummonLayout;

final class SummonWheel extends GuiScreen {
    @Override public void setWorldAndResolution(net.minecraft.client.Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    // Keep the old binding ID so customized R bindings survive the update.
    static final KeyBinding KEY=new KeyBinding("key.necrocraft.recall",Keyboard.KEY_R,"key.categories.necrocraft");
    private static final int SLOTS=SummonLayout.SLOTS;
    private static final double STEP=2*Math.PI/SLOTS;
    private static final long HOLD=160_000_000L;
    private static final int[] COLORS={0xff9eda94,0xff83d8cd,0xffd5bd83,0xffcf9eec,0xffffa58e};
    private static int[] slots=new int[SLOTS];
    private static long[] known=new long[2];
    private static long pressedAt;
    private static int selected=-1,serial;
    private final long opened=System.nanoTime();
    private final WheelMotion motion=new WheelMotion(opened);
    private final float[] glow=new float[SLOTS];
    private long frame=opened;
    private int hovered=selected,request,entityId;
    private int lastX=Integer.MIN_VALUE,lastY=Integer.MIN_VALUE;
    private ServantType target;
    private final Entity aimed;

    private SummonWheel(Entity aimed) { this.aimed=aimed; }
    static void reset() { slots=new int[SLOTS]; known=new long[2]; pressedAt=0; selected=-1; }
    static void sync(int[] next,long[] mask) { slots=next; known=mask; }
    static boolean hasSoul() { return (known[0]|known[1])!=0; }
    static ServantType at(int slot) { return SummonLayout.validSlot(slot)?ServantType.forShortcut(slots[slot]):null; }
    static boolean known(ServantType t) { return t!=null && (known[t.ordinal()/64] & (1L<<(t.ordinal()%64)))!=0; }
    static String text(String key,Object... args) { return I18n.format("necrocraft.summon."+key,args); }
    static String name(ServantType t) { return I18n.format(t.isQueen()?t.queenVariant.nameKey():"necrocraft.bestiary.mob."+t.id.getResourcePath()); }
    static int color(ServantType.Category c) { return COLORS[c.ordinal()]; }
    static void input() { if(KEY.isPressed() && pressedAt==0 && RitualWheel.keyDown(KEY)) pressedAt=System.nanoTime(); }
    static void tick(Minecraft mc) {
        if(pressedAt==0) return;
        if(!RitualWheel.available(mc) || mc.currentScreen!=null || ParrotScoutCamera.isViewing() || !mc.inGameHasFocus) { pressedAt=0; return; }
        long elapsed=System.nanoTime()-pressedAt;
        if(!RitualWheel.keyDown(KEY)) {
            pressedAt=0;
            if(elapsed<HOLD) {
                ServantType t=at(selected);
                if(known(t)) BestiaryProgressNetwork.castSummonSlot(selected,t);
                else SmoothLines.show("necrocraft.summon.choose_first", new TextComponentTranslation("necrocraft.summon.choose_first", KEY.getDisplayName()).getFormattedText());
            }
        } else if(elapsed>=HOLD) {
            pressedAt=0;
            Entity aimed=mc.objectMouseOver==null?null:mc.objectMouseOver.entityHit;
            mc.displayGuiScreen(new SummonWheel(aimed));
        }
    }
    @Override public boolean doesGuiPauseGame() { return false; }
    @Override public void initGui() {
        if(aimed!=null && request==0) {
            entityId=aimed.getEntityId(); request=++serial;
            BestiaryProgressNetwork.requestArmyMenu(request,entityId);
        }
        if(hovered<0) { for(int i=0;i<SLOTS;i++) if(known(at(i))) { hovered=i; break; } }
    }
    void resolve(int request,ServantType t,UUID id) {
        if(this.request==request && aimed!=null && aimed.getUniqueID().equals(id)) target=t;
    }
    private void finish(boolean remember) {
        if(motion.closing()) return;
        if(remember && known(at(hovered))) selected=hovered;
        motion.close(System.nanoTime());
    }
    @Override public void updateScreen() {
        if(!RitualWheel.available(mc) || motion.done(System.nanoTime())) mc.displayGuiScreen(null);
        else if(!RitualWheel.keyDown(KEY)) finish(true);
    }
    private void step(int direction) {
        if(motion.closing()) return;
        hovered=hovered<0?(direction>0?0:SLOTS-1):Math.floorMod(hovered+direction,SLOTS);
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK,1.22F));
    }
    @Override public void handleMouseInput() {
        if(motion.closing() || !RitualWheel.available(mc)) return;
        int wheel=Mouse.getEventDWheel(), button=Mouse.getEventButton();
        if(wheel!=0) step(wheel<0?1:-1);
        int bound=KEY.getKeyCode();
        if(bound<0 && button==bound+100) { if(!Mouse.getEventButtonState()) finish(true); return; }
        int x=Mouse.getEventX()*width/mc.displayWidth;
        int y=height-Mouse.getEventY()*height/mc.displayHeight-1;
        if (wheel==0 && (x!=lastX || y!=lastY || button==0)) hoverAt(x,y);
        lastX=x;lastY=y;
        if (button==0 && Mouse.getEventButtonState() && hoverAt(x,y)) {
            ServantType soul=at(hovered);
            if (known(soul)) {
                BestiaryProgressNetwork.castSummonSlot(hovered,soul);
                finish(true);
            }
            return;
        }
        if(target!=null && Mouse.getEventButtonState() && (button==1 || button==2)) {
            BestiaryProgressNetwork.commandAimedServant(entityId,button==1);
            finish(false);
        }
    }
    private boolean hoverAt(int x,int y) {
        double scale=Math.min(1,Math.min(width/272.0,height/278.0))*motion.amount(System.nanoTime());
        if (scale<=.01) return false;
        double dx=(x-width/2.0)/scale,dy=(y-height/2.0)/scale;
        double radius=Math.hypot(dx,dy);
        if (radius<22 || radius>84) return false;
        hovered=Math.floorMod((int)Math.floor((Math.atan2(dx,-dy)+STEP/2)/STEP),SLOTS);
        return true;
    }

    @Override protected void keyTyped(char c,int key) {
        if(key==Keyboard.KEY_ESCAPE) finish(false);
        else if(key==Keyboard.KEY_RIGHT || key==Keyboard.KEY_DOWN) step(1);
        else if(key==Keyboard.KEY_LEFT || key==Keyboard.KEY_UP) step(-1);
    }
    private void label(String text,int x,int y,int max,int color) {
        // A long line shrinks to its card instead of losing its end.
        float fit=Math.min(1F,max/(float)Math.max(1,fontRenderer.getStringWidth(text)));
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate(x,y,0);
        net.minecraft.client.renderer.GlStateManager.scale(fit,fit,1);
        drawCenteredString(fontRenderer,text,0,0,color);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }
    @Override public void drawScreen(int x,int y,float partial) {
        long now=System.nanoTime();
        if(RitualWheel.available(mc) && !RitualWheel.keyDown(KEY)) { finish(true); now=System.nanoTime(); }
        float dt=(float)Math.min(.075,WheelMotion.seconds(now-frame)); frame=now;
        double amount=motion.amount(now);
        drawRect(0,0,width,height,((int)(153*amount)<<24)|0x120c17);
        if(amount<=.001) return;
        double scale=Math.min(1,Math.min(width/272.0,height/278.0))*amount;
        GlStateManager.pushMatrix();
        GlStateManager.translate(width/2.0,height/2.0,0);
        GlStateManager.scale(scale,scale,1);
        RitualWheel.arc(0,18,21,0,0xff9a7855);
        motion.select(hovered,SLOTS);
        double age=WheelMotion.seconds(now-opened);
        if(hovered>=0) RitualWheel.beacon(motion.angle(dt),age);
        for(int i=0;i<SLOTS;i++) {
            double a=i*STEP;
            ServantType t=at(i);
            boolean allowed=known(t);
            float light=glow[i]=RitualGilding.ease(glow[i],i==hovered?1:i==selected?.36F:0,dt,13);
            int ink=allowed?color(t.category):BestiaryStyle.MUTED;
            int rim=RitualGilding.mix(0xff7b583f,ink,light);
            RitualWheel.arc(a,24,81,23,0xff180e16);
            RitualWheel.arc(a,26,79,32,rim);
            RitualWheel.arc(a,28,77,44,0xff4a3028);
            RitualWheel.arc(a,30,75,60,RitualGilding.mix(0xff352630,0xff5b4148,light),0xff1c151c,0,0);
            RitualWheel.sectorLight(a,light,age,ink);
            double r=52+3*light;
            GlStateManager.pushMatrix();
            GlStateManager.translate(Math.sin(a)*r,-Math.cos(a)*r,0);
            RitualGilding.gem(0,-7,6,rim);
            label(Integer.toString(i+1),0,-11,18,BestiaryStyle.PAPER);
            label(t==null?"—":name(t),0,4,i==0?67:54,ink);
            GlStateManager.popMatrix();
        }
        RitualGilding.gem(0,0,5,0xffd5ac70);
        RitualGilding.button(mc,-95,-111,190,20,.4F,true);
        label(target==null?text("wheel"):name(target),0,-105,176,target==null?BestiaryStyle.PAPER:color(target.category));
        RitualGilding.button(mc,-131,89,262,43,.22F,true);
        ServantType focus=at(hovered);
        label(focus==null?text("empty"):name(focus)+"  ·  "+text("mana",studio.osx2.necrocraft.ShadowMonarch.cost(SystemClient.monarch,focus.manaCost)),0,94,247,BestiaryStyle.PAPER);
        label(text("wheel_hint",KEY.getDisplayName()),0,106,247,BestiaryStyle.BODY_TEXT);
        label(target==null?text("aim_hint"):text("target_controls"),0,118,247,target==null?BestiaryStyle.MUTED:color(target.category));
        GlStateManager.popMatrix();
    }
}
