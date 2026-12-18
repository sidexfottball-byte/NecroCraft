package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import studio.osx2.necrocraft.EntityCryptLanternkeeper;
import studio.osx2.necrocraft.EntitySoulWisp;

/** Crypt Lanternkeeper: the Blockbench model with its eyes, runes, lantern and wisps drawn at full brightness. */
public final class CryptLanternkeeperRender extends RenderLiving<EntityCryptLanternkeeper> {
    private static final ResourceLocation SKIN = new ResourceLocation("necrocraft", "textures/entity/crypt_lanternkeeper.png");
    private static final ResourceLocation GLOW = new ResourceLocation("necrocraft", "textures/entity/crypt_lanternkeeper_glow.png");

    public CryptLanternkeeperRender(RenderManager manager) {
        super(manager, new ModelCryptLanternkeeper(), 0.4F);
        addLayer(new Glow(this));
    }

    public static void register() {
        RenderingRegistry.registerEntityRenderingHandler(EntityCryptLanternkeeper.class, CryptLanternkeeperRender::new);
        RenderingRegistry.registerEntityRenderingHandler(EntitySoulWisp.class, Nothing::new);
    }

    @Override protected ResourceLocation getEntityTexture(EntityCryptLanternkeeper entity) { return SKIN; }

    /** Same idea as the spider's eyes: an additive pass with the light map at its brightest. */
    private static final class Glow implements LayerRenderer<EntityCryptLanternkeeper> {
        private final CryptLanternkeeperRender render;
        Glow(CryptLanternkeeperRender render) { this.render = render; }

        @Override public void doRenderLayer(EntityCryptLanternkeeper e, float limbSwing, float limbSwingAmount, float partial,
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

    /** The wisp is only particles, spawned by the entity itself. */
    private static final class Nothing extends Render<EntitySoulWisp> {
        Nothing(RenderManager manager) { super(manager); }
        @Override public void doRender(EntitySoulWisp e, double x, double y, double z, float yaw, float partial) {}
        @Override protected ResourceLocation getEntityTexture(EntitySoulWisp e) { return null; }
    }
}
