package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityGoblinTrap;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** The jaw trap and the other six kinds, each with the motion it makes when it goes off. */
final class GoblinTrapRenderer extends Render<EntityGoblinTrap> {
    private final RigMesh[] meshes = new RigMesh[EntityGoblinTrap.KINDS.length];

    GoblinTrapRenderer(RenderManager manager) { super(manager); }

    private static String model(int kind) { return kind == EntityGoblinTrap.JAW ? "goblin_trap" : "goblin_snare_" + EntityGoblinTrap.KINDS[kind]; }

    @Override protected ResourceLocation getEntityTexture(EntityGoblinTrap trap) {
        return new ResourceLocation(NecroCraft.ID, "textures/entity/" + model(trap.kind()) + ".png");
    }

    @Override public void doRender(EntityGoblinTrap trap, double x, double y, double z, float yaw, float partial) {
        int kind = trap.kind();
        SandWormRig rig = SandWormRig.of(model(kind));
        if (meshes[kind] == null) meshes[kind] = new RigMesh(rig);
        String clip = kind == EntityGoblinTrap.JAW ? "snap" : "go_" + EntityGoblinTrap.KINDS[kind];
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180 - trap.rotationYaw, 0, 1, 0);
        GlStateManager.scale(1 / 16F, 1 / 16F, 1 / 16F);
        GlStateManager.enableNormalize();
        bindEntityTexture(trap);
        float time = trap.shownSnap < 0 ? 0 : Math.min(rig.length(clip), (trap.ticksExisted - trap.shownSnap + partial) / 20);
        float[][] pose = rig.pose(trap.shownSnap < 0 ? "" : clip, time);
        for (int i = 0; i < rig.bones.length; i++) if (rig.bones[i].parent < 0) meshes[kind].draw(i, pose);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }
}
