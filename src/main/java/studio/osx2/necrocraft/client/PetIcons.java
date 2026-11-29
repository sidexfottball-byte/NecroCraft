package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.NecroCraft;

final class PetIcons extends Gui {
    private static final ResourceLocation ART=new ResourceLocation(NecroCraft.ID,"textures/gui/pet_medallions.png");
    static void icon(Minecraft mc,int index,int x,int y,int size,int tint) {
        draw(mc,index,x,y,size,tint,1);
    }

    static void shine(Minecraft mc,float x,float y,int size,double age,float strength) {
        if(strength<=.01F) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,y,0);
        GlStateManager.rotate((float)((age*78)%360),0,0,1);
        draw(mc,15,-size/2,-size/2,size,0xffffffff,strength);
        GlStateManager.popMatrix();
    }

    private static void draw(Minecraft mc,int index,int x,int y,int size,int tint,float alpha) {
        mc.getTextureManager().bindTexture(ART);
        GlStateManager.enableBlend();
        if(alpha<1) GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.color((tint>>16&255)/255F,(tint>>8&255)/255F,(tint&255)/255F,alpha);
        drawScaledCustomSizeModalRect(x,y,(index%5)*48,(index/5)*48,48,48,size,size,240,192);
        if(alpha<1) GlStateManager.enableAlpha();
        GlStateManager.color(1,1,1,1);GlStateManager.disableBlend();
    }
}
