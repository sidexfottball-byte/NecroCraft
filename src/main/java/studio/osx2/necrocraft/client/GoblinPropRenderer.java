package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityGoblinProp;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** The furnishings of the lair; the hung skeletons sway, each in its own time. */
final class GoblinPropRenderer extends Render<EntityGoblinProp> {
    private final RigMesh[] meshes = new RigMesh[EntityGoblinProp.KINDS.length];

    GoblinPropRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntityGoblinProp prop) {
        return new ResourceLocation(NecroCraft.ID, "textures/entity/goblin_prop_" + EntityGoblinProp.KINDS[prop.kind()] + ".png");
    }

    @Override public void doRender(EntityGoblinProp prop, double x, double y, double z, float yaw, float partial) {
        int kind = prop.kind();
        SandWormRig rig = SandWormRig.of("goblin_prop_" + EntityGoblinProp.KINDS[kind]);
        if (meshes[kind] == null) meshes[kind] = new RigMesh(rig);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180 - prop.rotationYaw, 0, 1, 0);
        float size = prop.kind() == EntityGoblinProp.GREAT_THRONE ? studio.osx2.necrocraft.EntityGoblinKing.THRONE_SIZE : 1;
        GlStateManager.scale(size / 16F, size / 16F, size / 16F);
        GlStateManager.enableNormalize();
        bindEntityTexture(prop);
        float length = rig.length("sway");
        float[][] pose = rig.pose(length > 0 ? "sway" : "", length > 0 ? ((prop.ticksExisted + partial) / 20 + prop.getEntityId() * .37F) % length : 0);
        for (int i = 0; i < rig.bones.length; i++) if (rig.bones[i].parent < 0) meshes[kind].draw(i, pose, prop.isFurnishingLit());
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }
}
