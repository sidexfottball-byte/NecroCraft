package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityKingCage;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** The tribe's cage in the air: the same model as the one in the camps, turning over as it flies. */
final class KingCageRenderer extends Render<EntityKingCage> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/goblin_prop_cage.png");
    private RigMesh mesh;

    KingCageRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntityKingCage cage) { return TEXTURE; }

    @Override public void doRender(EntityKingCage cage, double x, double y, double z, float yaw, float partial) {
        SandWormRig rig = SandWormRig.of("goblin_prop_cage");
        if (mesh == null) mesh = new RigMesh(rig);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + .5, z);
        GlStateManager.rotate(cage.spinX + 23 * partial, 1, 0, 0);
        GlStateManager.rotate(cage.spinZ + 9 * partial, 0, 0, 1);
        GlStateManager.scale(1 / 16F, 1 / 16F, 1 / 16F);
        // The model hangs down from its hook: turn it about its middle.
        GlStateManager.translate(0, 24, 0);
        GlStateManager.enableNormalize();
        bindEntityTexture(cage);
        float[][] pose = rig.pose("", 0);
        for (int i = 0; i < rig.bones.length; i++) if (rig.bones[i].parent < 0) mesh.draw(i, pose);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }
}