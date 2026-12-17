package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/** Untextured emissive solid mesh for the original Bronze Seal effects. */
public final class SealWardenVisual {
    private static float lightX,lightY;
    private SealWardenVisual(){}
    public static void beginEffects(){
        lightX=OpenGlHelper.lastBrightnessX;lightY=OpenGlHelper.lastBrightnessY;
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
        GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
    }
    public static void endEffects(){
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lightX,lightY);
        GlStateManager.enableAlpha();GlStateManager.depthMask(true);GlStateManager.disableBlend();
        GlStateManager.enableCull();GlStateManager.enableLighting();GlStateManager.enableTexture2D();
        GlStateManager.color(1,1,1,1);GlStateManager.popMatrix();
    }
    public static void box(double a,double b,double c,double x,double y,double z,float r,float g,float blue,float t){
        Tessellator tess=Tessellator.getInstance();BufferBuilder q=tess.getBuffer();
        q.begin(7,DefaultVertexFormats.POSITION_COLOR);
        face(q,r,g,blue,t,a,b,c,x,b,c,x,b,z,a,b,z);face(q,r,g,blue,t,a,y,z,x,y,z,x,y,c,a,y,c);
        face(q,r,g,blue,t,a,b,z,a,y,z,a,y,c,a,b,c);face(q,r,g,blue,t,x,b,c,x,y,c,x,y,z,x,b,z);
        face(q,r,g,blue,t,a,b,c,a,y,c,x,y,c,x,b,c);face(q,r,g,blue,t,x,b,z,x,y,z,a,y,z,a,b,z);
        tess.draw();
    }
    private static void face(BufferBuilder q,float r,float g,float b,float a,double... xyz){
        for(int i=0;i<xyz.length;i+=3)q.pos(xyz[i],xyz[i+1],xyz[i+2]).color(r,g,b,a).endVertex();
    }
}
