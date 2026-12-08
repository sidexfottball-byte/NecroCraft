package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import studio.osx2.necrocraft.ServantType;

/** A creature standing in a frame of a screen, lit the same way wherever the player is. */
final class ModelPreview {
    private ModelPreview() {}

    static void draw(Minecraft mc, EntityLivingBase model, ServantType type, int x, int y, int size, float yaw,
                     boolean silhouette, float screenScale) {
        if (model == null) return;
        float extent = Math.max(1.0F, Math.max(model.height, model.width) * 1.2F);
        float lift = 0;
        // Some vanilla renderers extend well beyond their entity's collision box.
        if (type != null) {
            switch (type) {
                case GHAST: extent = 7.8F; lift = 1.3F; break;
                case SQUID: extent = 2.4F; lift = 1.25F; break;
                case GUARDIAN: extent = 2.0F; break;
                case BAT: lift = .25F; break;
                case VEX: lift = .18F; break;
                default: break;
            }
        }
        float modelScale = size / extent;
        RenderManager renderer = mc.getRenderManager();
        float previousView = renderer.playerViewY;
        boolean previousShadow = renderer.isRenderShadow();
        float previousLightX = OpenGlHelper.lastBrightnessX;
        float previousLightY = OpenGlHelper.lastBrightnessY;

        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableDepth();
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y - lift * modelScale, 70.0F);
            GlStateManager.scale(-modelScale, modelScale, modelScale * screenScale);
            GlStateManager.rotate(180, 0, 0, 1);
            GlStateManager.rotate(135, 0, 1, 0);
            RenderHelper.enableStandardItemLighting();
            GlStateManager.rotate(-135, 0, 1, 0);
            GlStateManager.rotate(10, 1, 0, 0);
            GlStateManager.rotate(yaw, 0, 1, 0);
            renderer.setPlayerViewY(180);
            renderer.setRenderShadow(false);
            if (silhouette) GlStateManager.enableOutlineMode(0xff1b3354);
            renderer.renderEntity(model, 0, 0, 0, 0, 1, true);
        } finally {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            if (silhouette) GlStateManager.disableOutlineMode();
            renderer.setRenderShadow(previousShadow);
            renderer.setPlayerViewY(previousView);
            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, previousLightX, previousLightY);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableDepth();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableBlend();
        }
    }
}
