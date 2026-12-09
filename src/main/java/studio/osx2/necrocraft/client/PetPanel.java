package studio.osx2.necrocraft.client;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import studio.osx2.necrocraft.ServantType;

abstract class PetPanel extends GuiScreen {
    @Override public void setWorldAndResolution(net.minecraft.client.Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    private static final FloatBuffer TRANSFORM=BufferUtils.createFloatBuffer(16);
    private static final IntBuffer SCISSOR=BufferUtils.createIntBuffer(16);
    private final long born=System.nanoTime();
    private long frame=born;
    long pulsed;
    private float scale=1,ox,oy,dt;
    private int mx,my,hot=-1,held=-1,heldButton=-1;
    private final float[] glow=new float[48];
    static String text(String key,Object... values) {return I18n.format("necrocraft.pet."+key,values);}
    double age() {return WheelMotion.seconds(System.nanoTime()-born);}
    void start(int x,int y) {
        drawDefaultBackground();
        long now=System.nanoTime(); dt=(float)Math.min(.1,WheelMotion.seconds(now-frame));frame=now;
        scale=Math.min((width-8)/552F,(height-8)/270F);
        ox=(width-552*scale)/2;oy=(height-270*scale)/2+(float)((1-WheelMotion.ease(age()/.24))*10*scale);
        mx=(int)Math.floor((x-ox)/scale);my=(int)Math.floor((y-oy)/scale);hot=-1;
        GlStateManager.pushMatrix();GlStateManager.translate(ox,oy,0);GlStateManager.scale(scale,scale,1);
        frame(0,0,552,270,0xf0091426,0xff4fc3ff);
        for(int ring=1;ring<=3;ring++) frame(-ring,-ring,552+ring*2,270+ring*2,0,(40-ring*10)<<24|0x4fc3ff);
        for(int i=0;i<24;i++) {
            int px=i*97%548+2;
            int py=268-(int)((age()*(6+i%5*3)+i*41)%266);
            drawRect(px,py,px+1,py+1,0x66509fe0);
        }
    }
    /** A flat panel of the System: a fill and a thin edge. */
    static void frame(int x,int y,int w,int h,int fill,int edge) {
        drawRect(x,y,x+w,y+h,fill);
        drawRect(x,y,x+w,y+1,edge);drawRect(x,y+h-1,x+w,y+h,edge);
        drawRect(x,y,x+1,y+h,edge);drawRect(x+w-1,y,x+w,y+h,edge);
    }
    static final int PAPER=0xffe4f3ff,MUTED=0xff86a9c8,CYAN=0xff7fd2ff,LINE=0xff24527e;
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
        if(enabled && glow[id]>.05F) frame(x-2,y+dy-2,w+4,h+4,0,(int)(glow[id]*150)<<24|0x5ab4ff);
        frame(x,y+dy,w,h,!enabled?0xff0d1c30:selected?0xff1d4a7d:over?0xff1a406c:0xff10294a,
                !enabled?0xff22384f:selected?0xff8fe0ff:0xff347bb8);
        label(value,x+w/2,y+dy+(h-8)/2,w-8,enabled?PAPER:0xff4d6784);
        if(selected) drawRect(x+3,y+dy+h-3,x+w-3,y+dy+h-2,0xff8fe0ff);
    }
    static void floor(int x,int y,int radius,double phase,int color) {
        for(int i=0;i<32;i++) {
            double a=i*Math.PI/16;
            int light=RitualGilding.mix(0xff1d3a5c,color,(float)(.50+.48*Math.cos(a-phase*2)));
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

    static void modelInFrame(EntityLivingBase e,int x,int top,int width,int height,float turn) {
        if(e==null) return;
        ServantType type=ServantType.of(e);
        float w=Math.max(.65F,e.width),h=Math.max(.55F,e.height);
        float footing=0;
        if(type!=null) switch(type) {
            case SQUID: w=1.6F;h=2.1F;footing=.28F;break;
            case GHAST: w=4.5F;h=7.8F;footing=.17F;break;
            case GUARDIAN: w*=1.6F;h*=1.35F;break;
            case BAT: case VEX: w*=1.6F;h*=1.15F;footing=.16F;break;
            default: break;
        }
        float margin=Math.max(2,height*.09F);
        float zoom=Math.min((width-2*margin)/(w*1.14F),(height-2*margin)/h);
        int bottom=Math.round(top+(height+zoom*h)*.5F-zoom*h*footing);
        int size=Math.max(1,(int)zoom);
        withDepth(x-width/2F,top,x+width/2F,top+height,()->GuiInventory.drawEntityOnScreen(x,bottom,size,turn,3,e));
    }

    void itemInFrame(ItemStack stack,int x,int y,int size) {
        float radius=size/2F;
        withDepth(x-radius-1,y-radius-1,x+radius+1,y+radius+1,()->{
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(x,y,0);
                GlStateManager.scale(size/16F,size/16F,1);
                RenderHelper.enableGUIStandardItemLighting();
                itemRender.renderItemAndEffectIntoGUI(stack,-8,-8);
            } finally {
                RenderHelper.disableStandardItemLighting();
                GlStateManager.popMatrix();
            }
        });
    }

    /** Clear and write depth only inside this portrait or item slot, including on rotated HUD cards. */
    private static void withDepth(float x,float y,float right,float bottom,Runnable render) {
        Minecraft mc=Minecraft.getMinecraft();
        int scale=new ScaledResolution(mc).getScaleFactor();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX,TRANSFORM);
        float xx=TRANSFORM.get(0),xy=TRANSFORM.get(4),yx=TRANSFORM.get(1),yy=TRANSFORM.get(5);
        float tx=TRANSFORM.get(12),ty=TRANSFORM.get(13);
        int left=Math.max(0,(int)Math.floor((tx+Math.min(xx*x,xx*right)+Math.min(xy*y,xy*bottom))*scale));
        int endX=Math.min(mc.displayWidth,(int)Math.ceil((tx+Math.max(xx*x,xx*right)+Math.max(xy*y,xy*bottom))*scale));
        int low=Math.max(0,mc.displayHeight-(int)Math.ceil((ty+Math.max(yx*x,yx*right)+Math.max(yy*y,yy*bottom))*scale));
        int high=Math.min(mc.displayHeight,mc.displayHeight-(int)Math.floor((ty+Math.min(yx*x,yx*right)+Math.min(yy*y,yy*bottom))*scale));
        if(GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX,SCISSOR);
            left=Math.max(left,SCISSOR.get(0));
            endX=Math.min(endX,SCISSOR.get(0)+SCISSOR.get(2));
            low=Math.max(low,SCISSOR.get(1));
            high=Math.min(high,SCISSOR.get(1)+SCISSOR.get(3));
        }
        if(endX<=left || high<=low) return;
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),write=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int unit=GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        float lightX=OpenGlHelper.lastBrightnessX,lightY=OpenGlHelper.lastBrightnessY;
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        boolean lightmap=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(left,low,endX-left,high-low);
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
            GlStateManager.color(1,1,1,1);
            render.run();
        } finally {
            GL11.glPopAttrib();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lightX,lightY);
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            if(lightmap) GlStateManager.enableTexture2D();
            else GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(unit);
            GlStateManager.depthMask(write);
            if(depth) GlStateManager.enableDepth();
            else GlStateManager.disableDepth();
            GlStateManager.color(1,1,1,1);
        }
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
