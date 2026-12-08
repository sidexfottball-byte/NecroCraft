package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.PersonalSkill;

final class RitualStatus {
    static final int LOW = 0xfff28e85;
    private RitualStatus() {}

    static void draw(Minecraft mc, PersonalSkill skill, int x, int y, int size, int mana, float partial, boolean wheel) {
        RitualCooldowns cooldowns = RitualWheel.COOLDOWNS;
        int seconds = cooldowns.seconds(skill);
        boolean low = mana >= 0 && mana < skill.cost;
        float glow = cooldowns.glow(skill, partial);
        double radius = size * .49;
        RitualWheel.icon(mc, skill, x, y, size, seconds == 0);
        arc(x,y,radius,2,1,0xff55392c);
        if (glow > 0) arc(x,y,radius+1+2*(1-glow),1,1,RitualGilding.mix(0xff684a37,0xffffe5af,glow));
        int fill = seconds > 0 ? 0xffeabc76 : low ? 0xffb5635e : 0xffffd693;
        arc(x,y,radius,2,cooldowns.filled(skill,partial),RitualGilding.mix(fill,0xffffefcd,glow));
        if (seconds > 0) badge(mc,Integer.toString(seconds),x,y+size/2-2,0xffffe4bd);
        if (!wheel) {
            badge(mc,Integer.toString(skill.cost),x-19,y-4,low ? LOW : 0xffc8e9ff);
        } else if (low && seconds == 0) {
            badge(mc,"!",x,y+size/2-2,LOW);
        }
    }

    private static void badge(Minecraft mc,String label,int x,int y,int color) {
        int w = SmoothFont.get().getStringWidth(label);
        int left = x-w/2;
        Gui.drawRect(left-2,y-1,left+w+2,y+8,0xdd211620);
        SmoothFont.get().drawStringWithShadow(label,left,y,color);
    }

    private static void arc(int x,int y,double radius,int thickness,float progress,int color) {
        if (progress <= 0) return;
        int segments = Math.max(1,(int)Math.ceil(progress*40));
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder b = tess.getBuffer();
        b.begin(GL11.GL_TRIANGLE_STRIP,DefaultVertexFormats.POSITION_COLOR);
        for (int i=0;i<=segments;i++) {
            double a = i * (2*Math.PI*progress/segments);
            double sin = Math.sin(a), cos = Math.cos(a);
            vertex(b,x,y,sin,cos,radius,color);
            vertex(b,x,y,sin,cos,radius-thickness,color);
        }
        tess.draw();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
    }

    private static void vertex(BufferBuilder b,int x,int y,double sin,double cos,double r,int color) {
        b.pos(x+sin*r,y-cos*r,0).color(color>>16&255,color>>8&255,color&255,255).endVertex();
    }
}
