package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityWormGrowth;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** A growth or the heart: it throbs, flinches when struck and bursts. */
final class WormGrowthRenderer extends Render<EntityWormGrowth> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/worm_organs.png");
    private static RigMesh mesh;

    WormGrowthRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntityWormGrowth entity) { return TEXTURE; }

    @Override public void doRender(EntityWormGrowth growth, double x, double y, double z, float yaw, float partial) {
        SandWormRig rig = SandWormRig.organs();
        if (mesh == null) {
            mesh = new RigMesh(rig);
            mesh.shadedGlow = true;
        }
        float age = growth.ticksExisted + partial;
        // The heart beats faster as it weakens.
        float beat = growth.heart() ? Math.max(0, (float) Math.sin(age * (.35F + .4F * (1 - growth.getHealth() / growth.getMaxHealth())))) * .14F
                : (float) Math.sin(age * .2F) * .07F;
        float size = (growth.heart() ? 2F : 1.6F) * (1 + beat + (growth.hurtTime > 0 ? .1F : 0));
        if (growth.deathTime > 0) size *= 1 + growth.deathTime / 20F;
        bindEntityTexture(growth);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + growth.height / 2, z);
        if (growth.heart()) GlStateManager.rotate(90, 0, 1, 0);
        GlStateManager.scale(size / 16, size / 16, size / 16);
        GlStateManager.enableNormalize();
        if (growth.hurtTime > 0) GlStateManager.color(1, .6F, .6F, 1);
        mesh.draw(rig.bone(growth.heart() ? "heart" : "sac0"), rig.pose("", 0));
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
        super.doRender(growth, x, y, z, yaw, partial);
    }
}
