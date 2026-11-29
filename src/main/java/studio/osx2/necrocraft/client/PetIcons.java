package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.NecroCraft;

final class PetIcons extends Gui {
    private static final ResourceLocation ART=new ResourceLocation(NecroCraft.ID,"textures/gui/pet_medallions.png");
    static void icon(Minecraft mc,int index,int x,int y,int size,int tint) {
        mc.getTextureManager().bindTexture(ART);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.color((tint>>16&255)/255F,(tint>>8&255)/255F,(tint&255)/255F,1);
        drawScaledCustomSizeModalRect(x,y,(index%5)*48,(index/5)*48,48,48,size,size,240,96);
        GlStateManager.color(1,1,1,1);GlStateManager.disableBlend();
    }
}
