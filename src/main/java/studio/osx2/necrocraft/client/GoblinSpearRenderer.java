package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityGoblinSpear;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** The thrown spear, point first along its flight. */
final class GoblinSpearRenderer extends Render<EntityGoblinSpear> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/goblin_spear.png");
    private RigMesh mesh;

    GoblinSpearRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntityGoblinSpear spear) { return TEXTURE; }

    @Override public void doRender(EntityGoblinSpear spear, double x, double y, double z, float yaw, float partial) {
        SandWormRig rig = SandWormRig.of("goblin_spear");
        if (mesh == null) mesh = new RigMesh(rig);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + .1, z);
        // The model stands upright: lay it along the flight.
        GlStateManager.rotate(spear.heading, 0, 1, 0);
        GlStateManager.rotate(90 - spear.slope, 1, 0, 0);
        GlStateManager.scale(1 / 16F, 1 / 16F, 1 / 16F);
        GlStateManager.translate(0, spear.stuck() ? -16 : -10, 0);
        GlStateManager.enableNormalize();
        bindEntityTexture(spear);
        float[][] pose = rig.pose("", 0);
        for (int i = 0; i < rig.bones.length; i++) if (rig.bones[i].parent < 0) mesh.draw(i, pose);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }
}
