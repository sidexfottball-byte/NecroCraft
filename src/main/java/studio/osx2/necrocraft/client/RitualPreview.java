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
        double age = elapsed % (duration + 12);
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
            RuneGeometry.draw(skill,age,duration,(a,c,u,v,rgb,alpha,width) -> {
                line(b,x+a*69,y+c*25,x+u*69,y+v*25,width*118,rgb,alpha*.22F);
                line(b,x+a*69,y+c*25,x+u*69,y+v*25,width*45,rgb,alpha);
            });
            RuneMotes.draw(skill,age,duration,(a,h,c,size,rgb,alpha) -> {
                double xx=x+a*69, yy=y+c*25-h*25, r=size*54;
                diamond(b,xx,yy,r*2,rgb,alpha*.21F);
                diamond(b,xx,yy,r,rgb,alpha);
            });
            tess.draw();
        } finally { GL11.glPopAttrib(); }
    }

    private static int duration(PersonalSkill skill) {
        switch (skill) {
            case CLEANSE: return 28;
            case EXCHANGE: return 30;
            case SLASH: return 22;
            case KNIFE: return 24;
            case STEP: return 24;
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
