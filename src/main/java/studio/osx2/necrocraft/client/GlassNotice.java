package studio.osx2.necrocraft.client;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** Small, resource-free glass surface for animated HUD notices. */
final class GlassNotice {
    private static final int ATTRIBS = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
            | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_LINE_BIT;
    private static final float[] COS = new float[20], SIN = new float[20];
    static {
        for (int i=0;i<20;i++) {
            double angle=(i/5-1+(i%5)/4.0)*Math.PI/2;
            COS[i]=(float)Math.cos(angle); SIN[i]=(float)Math.sin(angle);
        }
    }
    private GlassNotice() {}
    private static float unit(float a) { return !(a>0)?0:Math.min(1,a); }
    static int ink(int rgb,float alpha) { return rgb&0xFFFFFF | Math.round(255*unit(alpha))<<24; }
    private static int mix(int a,int b,float t) {
        int c=0;
        for(int s=0;s<=24;s+=8) {
            int u=(a>>>s)&255,v=(b>>>s)&255;
            c|=Math.round(u+(v-u)*t)<<s;
        }
        return c;
    }
    private static void v(BufferBuilder b,float x,float y,int c) {
        b.pos(x,y,0).color((c>>16)&255,(c>>8)&255,c&255,c>>>24).endVertex();
    }
    private static void begin() {
        GL11.glPushAttrib(ATTRIBS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }
    private static void end() {
        GL11.glPopAttrib();
        GlStateManager.color(1,1,1,1);
    }
    private static void rounded(float x,float y,float w,float h,float r,int top,int mid,int bot) {
        if(w<=0||h<=0)return;
        r=Math.min(r,Math.min(w,h)*.5F);
        Tessellator t=Tessellator.getInstance();
        BufferBuilder b=t.getBuffer();
        b.begin(GL11.GL_TRIANGLE_FAN,DefaultVertexFormats.POSITION_COLOR);
        v(b,x+w*.5F,y+h*.5F,mid);
        for(int i=0;i<=20;i++) {
            int j=i%20,c=j/5;
            float px=x+((c==0||c==1)?w-r:r)+r*COS[j];
            float py=y+((c==1||c==2)?h-r:r)+r*SIN[j];
            float f=unit((py-y)/h);
            v(b,px,py,f<.5F?mix(top,mid,f*2):mix(mid,bot,f*2-1));
        }
        t.draw();
    }
    static void shell(int x,int y,int w,int h,int accent,float alpha) {
        shell(x,y,w,h,accent,alpha,false);
    }
    static void popup(int x,int y,int w,int h,int accent,GlassMotion.Pose pose) {
        // Match recruitment glass on every toast; persistent shells keep their own surface.
        popup(x,y,w,h,accent,pose,true);
    }
    static void popup(int x,int y,int w,int h,int accent,GlassMotion.Pose pose,boolean smokyTeal) {
        if(!pose.visible())return;
        shell(x,y,w,h,accent,pose.alpha,smokyTeal);
        if(pose.glintAlpha<.016F||w<22||h<5)return;
        float corner=Math.min(9F,h*.25F)+1F, lo=x+corner, hi=x+w-corner;
        if(hi<=lo)return;
        float mid=lo+(hi-lo)*pose.glint;
        float span=Math.min(20F,Math.max(5F,(hi-lo)*.14F));
        float l=Math.max(lo,mid-span), r=Math.min(hi,mid+span);
        int ice=mix(0xf2faff,accent,.22F);
        int hot=ink(ice,pose.glintAlpha);
        int cool=ink(ice,0F);
        begin();
        try {
            Tessellator t=Tessellator.getInstance();
            BufferBuilder b=t.getBuffer();
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            float top=y+.45F, bottom=y+1.45F;
            v(b,l,top,cool); v(b,mid,top,hot); v(b,mid,bottom,hot); v(b,l,bottom,cool);
            v(b,mid,top,hot); v(b,r,top,cool); v(b,r,bottom,cool); v(b,mid,bottom,hot);
            t.draw();
        } finally {end();}
    }
    private static void shell(int x,int y,int w,int h,int accent,float alpha,boolean smokyTeal) {
        float a=unit(alpha);
        if(a==0||w<3||h<3)return;
        float r=Math.min(9F,h*.25F);
        begin();
        try {
            int clear=0x00080C16;
            rounded(x-2,y,w+4,h+5,r+2,clear,ink(0x080C16,.10F*a),ink(0x080C16,.15F*a));
            rounded(x-1,y+1,w+2,h+2,r+1,clear,ink(0x080B14,.15F*a),ink(0x080B14,.23F*a));
            rounded(x,y,w,h,r,ink(mix(0xECF5FF,accent,.16F),.46F*a),ink(0xADBED3,.32F*a),ink(0x8496B1,.23F*a));
            // Preserve the old recruitment fill. Semantic color stays on the rim, glyphs and text.
            int surfaceTop=smokyTeal?0x42696c:mix(0x536178,accent,.10F);
            rounded(x+.65F,y+.65F,w-1.3F,h-1.3F,Math.max(0,r-.65F),ink(surfaceTop,.86F*a),
                    ink(smokyTeal?0x1c393c:0x29354A,.94F*a),ink(smokyTeal?0x14292d:0x202B3C,.95F*a));
        } finally { end(); }
    }
    private static void stroke(BufferBuilder b,float x,float y,int c,float... xy) {
        for(int i=0;i+3<xy.length;i+=2) {
            v(b,x+xy[i],y+xy[i+1],c); v(b,x+xy[i+2],y+xy[i+3],c);
        }
    }
    static void glyph(String kind,float cx,float cy,int accent,float alpha) {
        float a=unit(alpha);
        if(a==0)return;
        int c=ink(mix(0xF5FAFF,accent,.48F),a);
        begin();
        try {
            GL11.glLineWidth(1.25F);
            Tessellator t=Tessellator.getInstance();
            BufferBuilder b=t.getBuffer();
            b.begin(GL11.GL_LINES,DefaultVertexFormats.POSITION_COLOR);
            if("gate".equals(kind)) {
                stroke(b,cx,cy,c,-5,5,-5,-3,-3,-5,3,-5,5,-3,5,5);
                stroke(b,cx,cy,c,-2,5,-2,-1,0,-3,2,-1,2,5);
            } else if("rune".equals(kind)) {
                stroke(b,cx,cy,c,0,-5,4,0,0,5,-4,0,0,-5);
                stroke(b,cx,cy,c,0,-2,0,2);
            } else if("stage".equals(kind)) {
                stroke(b,cx,cy,c,-5,4,-2,4,-2,1,1,1,1,-2,5,-2);
                stroke(b,cx,cy,c,2,-5,5,-5,5,-2);
            } else if("quest".equals(kind)) {
                stroke(b,cx,cy,c,-4,-5,2,-5,4,-3,4,5,-4,5,-4,-5);
                stroke(b,cx,cy,c,-2,-1,2,-1);
                stroke(b,cx,cy,c,-2,2,2,2);
            } else {
                stroke(b,cx,cy,c,0,-5,4,-3,5,0,4,3,0,5,-4,3,-5,0,-4,-3,0,-5);
                stroke(b,cx,cy,c,0,-2,0,1);
                stroke(b,cx,cy,c,0,2.4F,0,3.2F);
            }
            t.draw();
        } finally { end(); }
    }
    static void label(FontRenderer f,String text,float x,float y,float scale,int rgb,float alpha) {
        int color=ink(rgb,alpha);
        // FontRenderer treats alpha 0..3 as an implicit opaque RGB value.
        if(text==null||text.isEmpty()||!(scale>0)||(color>>>24)<4)return;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x,y,0);
            GlStateManager.scale(scale,scale,1);
            f.drawString(text,0,0,color,true);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.color(1,1,1,1);
        }
    }
    static float width(FontRenderer f,String text,float scale) {
        return text==null?0:f.getStringWidth(text)*scale;
    }
}
