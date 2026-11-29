package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.NecroCraft;

/** Reuses the stamped leather and golden flourishes from the passive tree. */
final class RitualGilding extends Gui {
    private static final ResourceLocation ATLAS = new ResourceLocation(NecroCraft.ID, "textures/gui/player_skill_gilding.png");

    private RitualGilding() {}

    static void panel(Minecraft mc, int x, int y, int w, int h) {
        begin(mc, 1, 1, 1);
        part(x, y, w, h, 0, 0, 456, 392);
        GlStateManager.disableBlend();
    }

    static void button(Minecraft mc, int x, int y, int w, int h, float light, boolean enabled) {
        float base = (enabled ? .92F : .71F) + .22F * light;
        begin(mc, Math.min(1, base + .08F * light), base, base * (1 - .09F * light));
        int edge = 7;
        int[] xs = {x,x+edge,x+w-edge}, ys={y,y+edge,y+h-edge};
        int[] ws = {edge,w-2*edge,edge}, hs={edge,h-2*edge,edge};
        int[] us = {0,80,428}, vs={0,80,364};
        int[] sw = {28, 8,28};
        for (int row=0;row<3;row++) for (int col=0;col<3;col++) {
            part(xs[col],ys[row],ws[col],hs[row],us[col],vs[row],sw[col],sw[row]);
        }
        GlStateManager.color(1,1,1,1);
        GlStateManager.disableBlend();
    }

    static void gem(int x, int y, int radius, int color) {
        for (int i=-radius;i<=radius;i++) {
            int w=radius-Math.abs(i);
            drawRect(x-w,y+i,x+w+1,y+i+1,color);
        }
    }

    static float ease(float current, float target, float seconds, float speed) {
        return target + (current - target) * (float) Math.exp(-seconds * speed);
    }

    static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) * (1-t) + (b >> 16 & 255) * t);
        int g = Math.round((a >> 8 & 255) * (1-t) + (b >> 8 & 255) * t);
        int v = Math.round((a & 255) * (1-t) + (b & 255) * t);
        return 0xff000000 | r << 16 | g << 8 | v;
    }

    private static void begin(Minecraft mc, float r, float g, float b) {
        mc.getTextureManager().bindTexture(ATLAS);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(r,g,b,1);
    }

    private static void part(int x,int y,int w,int h,int u,int v,int sw,int sh) {
        drawScaledCustomSizeModalRect(x,y,u,v,sw,sh,w,h,512,512);
    }
}
