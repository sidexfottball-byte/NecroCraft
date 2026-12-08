package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityBellionSpike;
import studio.osx2.necrocraft.NecroCraft;

/** The pieces of Bellion's blade standing up out of the floor, made of the same piece of metal as the sword. */
final class BellionSpikeRenderer extends Render<EntityBellionSpike> {
    private static final ResourceLocation METAL = new ResourceLocation(NecroCraft.ID, "textures/entity/shadow_bellion.png");
    private static final ResourceLocation GLOW = new ResourceLocation(NecroCraft.ID, "textures/entity/shadow_bellion_glow.png");
    private final ModelRenderer link;

    BellionSpikeRenderer(RenderManager manager) {
        super(manager);
        ModelBase model = new ModelBase() {};
        link = new ModelRenderer(model);
        link.setTextureSize(NamedShadowDesign.SIZE, NamedShadowDesign.SIZE);
        for (NamedShadowDesign.Box box : NamedShadowDesign.bellion())
            if (box.skin == NamedShadowDesign.Skin.BLADE) {
                link.setTextureOffset(box.u, box.v).addBox(-.5F, -1, -2, box.w, box.h, box.d);
                break;
            }
    }

    @Override protected ResourceLocation getEntityTexture(EntityBellionSpike spike) { return METAL; }

    @Override public void doRender(EntityBellionSpike spike, double x, double y, double z, float yaw, float partial) {
        float t = spike.ticksExisted + partial - EntityBellionSpike.WARNING;
        if (t <= 0) return;
        // Up in two ticks, stands, and sinks away.
        float up = Math.min(1, Math.min(t / 2, (EntityBellionSpike.LIFE - EntityBellionSpike.WARNING - t) / 5));
        if (up <= 0) return;
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        for (int pass = 0; pass < 2; pass++) {
            bindTexture(pass == 0 ? METAL : GLOW);
            if (pass == 1) {
                GlStateManager.disableLighting();
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
                GlStateManager.depthFunc(515);
            }
            for (int blade = 0; blade < 5; blade++) {
                float lean = blade == 0 ? 0 : 20, height = blade == 0 ? 2.8F : 1.5F;
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y - (1 - up) * height, z);
                GlStateManager.rotate(blade * 90 + spike.getEntityId() % 90, 0, 1, 0);
                GlStateManager.translate(0, 0, blade == 0 ? 0 : .5);
                GlStateManager.rotate(lean, 1, 0, 0);
                for (float along = 0; along < height; along += .45F) {
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(0, along + .22F, 0);
                    GlStateManager.rotate(-90, 1, 0, 0);
                    float thick = 2.2F * (1.1F - along / height * .7F);
                    GlStateManager.scale(thick, thick, 1.9F);
                    link.render(.0625F);
                    GlStateManager.popMatrix();
                }
                GlStateManager.popMatrix();
            }
        }
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
        GlStateManager.enableLighting();
        super.doRender(spike, x, y, z, yaw, partial);
    }
}