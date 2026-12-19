package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSkeleton;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import studio.osx2.necrocraft.EntityCoffinDweller;
import studio.osx2.necrocraft.EntityGraveDigger;

/** Grave Digger: the Blockbench model with its eye and the coffin's glow drawn at full brightness; the dweller is a small skeleton. */
public final class GraveDiggerRender extends RenderLiving<EntityGraveDigger> {
    private static final ResourceLocation SKIN = new ResourceLocation("necrocraft", "textures/entity/grave_digger.png");
    private static final ResourceLocation GLOW = new ResourceLocation("necrocraft", "textures/entity/grave_digger_glow.png");

    public GraveDiggerRender(RenderManager manager) {
        super(manager, new ModelGraveDigger(), 0.5F);
        addLayer(new Glow(this));
    }

    public static void register() {
        RenderingRegistry.registerEntityRenderingHandler(EntityGraveDigger.class, GraveDiggerRender::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityCoffinDweller.class, Dweller::new);
    }

    @Override protected ResourceLocation getEntityTexture(EntityGraveDigger entity) { return SKIN; }

    @Override public void doRender(EntityGraveDigger e, double x, double y, double z, float yaw, float partial) {
        shadowSize = e.burrowTick() >= 30 && e.burrowTick() < 44 ? 0 : 0.5F;
        super.doRender(e, x, y, z, yaw, partial);
    }

    private static final class Glow implements LayerRenderer<EntityGraveDigger> {
        private final GraveDiggerRender render;
        Glow(GraveDiggerRender render) { this.render = render; }

        @Override public void doRenderLayer(EntityGraveDigger e, float limbSwing, float limbSwingAmount, float partial,
                                            float age, float headYaw, float headPitch, float scale) {
            render.bindTexture(GLOW);
            GlStateManager.enableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(!e.isInvisible());
            float lastX = OpenGlHelper.lastBrightnessX, lastY = OpenGlHelper.lastBrightnessY;
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            GlStateManager.color(1, 1, 1, 1);
            Minecraft.getMinecraft().entityRenderer.setupFogColor(true);
            render.getMainModel().render(e, limbSwing, limbSwingAmount, age, headYaw, headPitch, scale);
            Minecraft.getMinecraft().entityRenderer.setupFogColor(false);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
            render.setLightmap(e);
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.enableAlpha();
        }

        @Override public boolean shouldCombineTextures() { return false; }
    }

    /** The vanilla skeleton, shrunk. */
    private static final class Dweller extends RenderSkeleton {
        Dweller(RenderManager manager) { super(manager); shadowSize = 0.3F; }
        @Override protected void preRenderCallback(AbstractSkeleton e, float partial) { GlStateManager.scale(0.6F, 0.6F, 0.6F); }
    }
}
