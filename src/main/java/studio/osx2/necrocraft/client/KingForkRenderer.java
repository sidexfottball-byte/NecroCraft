package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityGoblinKing;
import studio.osx2.necrocraft.EntityKingFork;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** The king's own fork, cut out of his model: tines first and turning about its shaft in the air, tines down in the ground. */
final class KingForkRenderer extends Render<EntityKingFork> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/goblin_king.png");
    private RigMesh mesh;

    KingForkRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntityKingFork fork) { return TEXTURE; }

    @Override public void doRender(EntityKingFork fork, double x, double y, double z, float yaw, float partial) {
        SandWormRig rig = SandWormRig.of("goblin_king");
        if (mesh == null) mesh = new RigMesh(rig);
        int weapon = rig.bone("weapon");
        if (weapon < 0) return;
        float[][] pose = rig.pose("", 0);
        // Undo the turn the fork has in the hand, so that the shaft stands along +Y with the tines at the top.
        pose[weapon][3] = -rig.bones[weapon].rest[0];
        pose[weapon][4] = -rig.bones[weapon].rest[1];
        pose[weapon][5] = -rig.bones[weapon].rest[2];
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(fork.drawnHeading(), 0, 1, 0);
        GlStateManager.rotate(90 - fork.drawnSlope(), 1, 0, 0);
        float size = EntityGoblinKing.SIZE / 16F;
        GlStateManager.scale(size, size, size);
        if (!fork.stuck()) GlStateManager.rotate((fork.age() + partial) * 38, 0, 1, 0);
        // In flight it turns about its middle; stuck, the tines are in the ground.
        GlStateManager.translate(-11, fork.stuck() ? -37 : -19.5F, 0);
        GlStateManager.enableNormalize();
        bindEntityTexture(fork);
        mesh.draw(weapon, pose);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }
}