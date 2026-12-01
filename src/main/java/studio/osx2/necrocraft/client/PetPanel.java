package studio.osx2.necrocraft.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;

abstract class PetPanel extends GuiScreen {
    private final long born=System.nanoTime();
    private long frame=born;
    long pulsed;
    private float scale=1,ox,oy,dt;
    private int mx,my,hot=-1,held=-1,heldButton=-1;
    private final float[] glow=new float[20];
    static String text(String key,Object... values) {return I18n.format("necrocraft.pet."+key,values);}
    double age() {return WheelMotion.seconds(System.nanoTime()-born);}
    void start(int x,int y) {
        drawDefaultBackground();
        long now=System.nanoTime(); dt=(float)Math.min(.1,WheelMotion.seconds(now-frame));frame=now;
        scale=Math.min((width-8)/552F,(height-8)/270F);
        ox=(width-552*scale)/2;oy=(height-270*scale)/2+(float)((1-WheelMotion.ease(age()/.24))*10*scale);
        mx=(int)Math.floor((x-ox)/scale);my=(int)Math.floor((y-oy)/scale);hot=-1;
        GlStateManager.pushMatrix();GlStateManager.translate(ox,oy,0);GlStateManager.scale(scale,scale,1);
        RitualGilding.panel(mc,0,0,552,270);
    }
    void end() {GlStateManager.popMatrix();}
    int hoveredButton() {return hot;}
    void clearClick() {hot=held=heldButton=-1;}
    float highlight(int id) {return glow[id];}
    void label(String value,int x,int y,int width,int color) {
        float s=Math.min(1,(float)width/Math.max(1,fontRenderer.getStringWidth(value)));
        GlStateManager.pushMatrix();GlStateManager.translate(x,y,0);GlStateManager.scale(s,s,1);
        fontRenderer.drawString(value,-fontRenderer.getStringWidth(value)/2,0,color);GlStateManager.popMatrix();
    }
    void button(int id,String value,int x,int y,int w,int h,boolean enabled,boolean selected) {
        boolean over=enabled && mx>=x && my>=y && mx<x+w && my<y+h;
        if(over) hot=id;
        glow[id]=RitualGilding.ease(glow[id],over?1:selected?.55F:0,dt,15);
        int dy=held==id&&over?1:0;
        RitualGilding.button(mc,x,y+dy,w,h,glow[id],enabled);
        label(value,x+w/2,y+dy+(h-8)/2,w-8,enabled?BestiaryStyle.PAPER:BestiaryStyle.MUTED);
        if(selected) RitualGilding.gem(x+5,y+h/2+dy,2,0xffffcf85);
    }
    static void floor(int x,int y,int radius,double phase,int color) {
        for(int i=0;i<32;i++) {
            double a=i*Math.PI/16;
            int light=RitualGilding.mix(0xff694c40,color,(float)(.50+.48*Math.cos(a-phase*2)));
            RitualGilding.gem(x+(int)(Math.cos(a)*radius),y+(int)(Math.sin(a)*radius*.25),i%4==0?2:1,light);
        }
    }
    static void model(EntityLivingBase e,int x,int y,int size,float turn) {
        if(e==null) return;
        float extent=Math.max(1,Math.max(e.height,e.width));
        if(e instanceof net.minecraft.entity.monster.EntityGhast) extent=7.8F;
        int s=Math.max(6,(int)(size/extent));
        GuiInventory.drawEntityOnScreen(x,y,s,turn,5,e);
        GlStateManager.disableDepth();
    }
    @Override protected void mouseClicked(int x,int y,int button) {
        if(button==0 || button==1) {held=hot;heldButton=button;}
    }
    @Override protected void mouseReleased(int x,int y,int button) {
        if(button!=heldButton) return;
        int id=held;held=heldButton=-1;
        if(id>=0 && id==hot && (button==0 || button==1 && id>=10)) choose(id,button);
    }
    @Override public boolean doesGuiPauseGame() {return false;}
    abstract void choose(int index,int mouseButton);
}
