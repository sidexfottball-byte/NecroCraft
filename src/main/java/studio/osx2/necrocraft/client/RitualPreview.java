package studio.osx2.necrocraft.client;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.PersonalSkill;

/** Local illustration using the same geometry and particles as the world renderer. */
final class RitualPreview {
    private RitualPreview() {}

    static void draw(PersonalSkill skill, int x, int y, double elapsed) {
        int duration = duration(skill);
        boolean sense=skill==PersonalSkill.VOID_SENSE;
        double age = sense ? elapsed%140-28 : elapsed % (duration + 12);
        Gui.drawRect(x-101,y-50,x+101,y+50,0xff886147);
        Gui.drawRect(x-100,y-49,x+100,y+49,0xff211720);
        Gui.drawRect(x-97,y-46,x+97,y+46,0xff16121b);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder b = tess.getBuffer();
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            if (sense) voidScene(b,x,y,elapsed%140);
            int runeX=sense ? x+42 : x, runeY=sense ? y+4 : y;
            double span=sense ? 22 : 69;
            RuneGeometry.draw(skill,age,duration,(a,c,u,v,rgb,alpha,width) -> {
                line(b,runeX+a*span,runeY+c*25,runeX+u*span,runeY+v*25,width*118,rgb,alpha*.22F);
                line(b,runeX+a*span,runeY+c*25,runeX+u*span,runeY+v*25,width*45,rgb,alpha);
            });
            RuneMotes.draw(skill,age,duration,(a,h,c,size,rgb,alpha) -> {
                double xx=runeX+a*span, yy=runeY+c*25-h*25, r=size*54;
                diamond(b,xx,yy,r*2,rgb,alpha*.21F);
                diamond(b,xx,yy,r,rgb,alpha);
            });
            tess.draw();
        } finally { GL11.glPopAttrib(); }
    }

    static int voidStage(double elapsed) {
        double t=elapsed%140;
        return t<28 ? 0 : t<66 ? 1 : 2;
    }

    private static final int[][] BAITS={{-66,-17},{-26,-29},{19,-27},{-43,15},{12,22}};

    private static void voidScene(BufferBuilder b,int x,int y,double t) {
        for (int i=0;i<BAITS.length;i++) {
            double px=x+BAITS[i][0],py=y+BAITS[i][1];
            double hit=66+i*10;
            float alpha=(float)(1-RuneGeometry.smooth((t-hit)/8));
            if (alpha>0) spider(b,px,py,1,alpha,0xc4a6dd);
            float burst=(float)(RuneGeometry.smooth((t-hit)/2)*RuneGeometry.smooth((hit+9-t)/7));
            if (burst>0) for (int j=0;j<6;j++) {
                double a=j*Math.PI/3,r=4+(t-hit)*1.45;
                diamond(b,px+Math.cos(a)*r,py+Math.sin(a)*r,2.2,0xf5c9ff,burst);
            }
            diamond(b,x-24+i*12,y+39,3.0,t>=hit ? 0xffcf80 : 0x8c639f,1);
        }
        float reveal=(float)(RuneGeometry.smooth((t-28)/12)*RuneGeometry.smooth((88-t)/10));
        if (reveal>0) spider(b,x+42,y+1,1.55,reveal*.55F,0xf1aaff);
        float arrival=(float)(RuneGeometry.smooth((t-106)/6)*RuneGeometry.smooth((140-t)/10));
        if (arrival>0) {
            double r=8+4*RuneGeometry.smooth((t-106)/12);
            for(int i=0;i<24;i++) {
                double a=i*Math.PI/12,c=(i+1)*Math.PI/12;
                line(b,x+51+Math.cos(a)*r,y+23+Math.sin(a)*r*.57,
                        x+51+Math.cos(c)*r,y+23+Math.sin(c)*r*.57,1,0xe49dfc,arrival*.9F);
            }
            spider(b,x+69,y+12,1.7,arrival,0xf5b8ff);
        }
        diamond(b,x+51,y+21,3.0,0xffdf9b,1);
    }

    private static void spider(BufferBuilder b,double x,double y,double s,float alpha,int color) {
        for (int side=-1;side<=1;side+=2) for(int i=0;i<4;i++) {
            double yy=y+(i-1.5)*2.2*s,k=y+(i-1.5)*4*s;
            line(b,x,yy,x+side*7*s,k-1.8*s,.75*s,color,alpha*.77F);
            line(b,x+side*7*s,k-1.8*s,x+side*(9.4+i%2)*s,k+2*s,.62*s,color,alpha*.77F);
        }
        diamond(b,x,y-2*s,6*s,0x694384,alpha);
        diamond(b,x,y+3*s,3.5*s,0x85629f,alpha);
        diamond(b,x-1.4*s,y+4*s,1.35*s,0xffd6fb,alpha);
        diamond(b,x+1.4*s,y+4*s,1.35*s,0xffd6fb,alpha);
    }

    private static int duration(PersonalSkill skill) {
        switch (skill) {
            case CLEANSE: return 28;
            case EXCHANGE: return 30;
            case SLASH: return 22;
            case KNIFE: return 24;
            case STEP: return 24;
            case VOID_SENSE: return 60;
            default: return 62;
        }
    }

    private static void line(BufferBuilder b,double x,double y,double u,double v,double w,int rgb,float a) {
        double dx=u-x, dy=v-y, length=Math.hypot(dx,dy);
        if (length<.001) return;
        double i=-dy*w/length, j=dx*w/length;
        vertex(b,x+i,y+j,rgb,a); vertex(b,u+i,v+j,rgb,a);
        vertex(b,u-i,v-j,rgb,a); vertex(b,x-i,y-j,rgb,a);
    }

    private static void diamond(BufferBuilder b,double x,double y,double r,int rgb,float a) {
        vertex(b,x,y-r,rgb,a); vertex(b,x+r*.7,y,rgb,a);
        vertex(b,x,y+r,rgb,a); vertex(b,x-r*.7,y,rgb,a);
    }

    private static void vertex(BufferBuilder b,double x,double y,int rgb,float a) {
        b.pos(x,y,0).color(rgb>>16&255,rgb>>8&255,rgb&255,Math.round(a*255)).endVertex();
    }
}
