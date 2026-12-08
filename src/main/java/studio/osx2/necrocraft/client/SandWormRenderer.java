package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntitySandWorm;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/**
 * The worm is drawn after the world and not as an ordinary entity: the game drops an entity whose own piece of the
 * world is out of view, and one looks up at the worm's head while its hole is far below the screen.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SandWormRenderer extends Render<EntitySandWorm> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/sand_worm.png");
    private static RigMesh mesh;

    SandWormRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntitySandWorm entity) { return TEXTURE; }

    @Override public void doRender(EntitySandWorm entity, double x, double y, double z, float yaw, float partial) {}

    @SubscribeEvent
    public static void draw(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity();
        if (mc.world == null || view == null) return;
        float partial = event.getPartialTicks();
        for (Entity entity : mc.world.loadedEntityList) {
            if (entity instanceof EntitySandWorm && entity.ticksExisted > 2) draw(mc, view, (EntitySandWorm) entity, partial);
        }
    }

    private static void draw(Minecraft mc, Entity view, EntitySandWorm worm, float partial) {
        int state = worm.state();
        if (state == EntitySandWorm.HIDDEN) return;
        SandWormRig rig = SandWormRig.worm();
        if (mesh == null) mesh = new RigMesh(rig);
        double x = worm.lastTickPosX + (worm.posX - worm.lastTickPosX) * partial - (view.lastTickPosX + (view.posX - view.lastTickPosX) * partial);
        double y = worm.lastTickPosY + (worm.posY - worm.lastTickPosY) * partial - (view.lastTickPosY + (view.posY - view.lastTickPosY) * partial);
        double z = worm.lastTickPosZ + (worm.posZ - worm.lastTickPosZ) * partial - (view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partial);

        mc.entityRenderer.enableLightmap();
        int light = mc.world.getCombinedLight(new BlockPos(worm.posX, worm.posY + 2, worm.posZ), 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180 - worm.rotationYaw, 0, 1, 0);
        GlStateManager.scale(1 / 16F, 1 / 16F, 1 / 16F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableNormalize();
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1, worm.hurtTime > 0 ? .55F : 1, worm.hurtTime > 0 ? .55F : 1, 1);
        mc.getTextureManager().bindTexture(TEXTURE);

        if (state == EntitySandWorm.HUNT) {
            // Only the hump and its fins run along the sand.
            float[][] still = rig.pose("", 0);
            int trail = rig.bone("trail");
            still[trail][1] = 1.5F * (float) Math.sin((worm.ticksExisted + partial) * .9);
            mesh.draw(trail, still);
        } else {
            float time = worm.lastShownTime + (worm.shownTime - worm.lastShownTime) * partial;
            float[][] pose = rig.pose(worm.animation(), time);
            mesh.draw(rig.bone("worm"), pose);
            if (state == EntitySandWorm.DEATH) mesh.draw(rig.bone("portal"), pose);
        }

        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        mc.entityRenderer.disableLightmap();
    }
}
