package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityWeaponSkill;
import studio.osx2.necrocraft.Relic;
import studio.osx2.necrocraft.SandWormRig;

/** The tusks, the crescent, the ice, the bolt and the sweep, exactly as animated in Blockbench. */
final class WeaponSkillRenderer extends Render<EntityWeaponSkill> {
    WeaponSkillRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntityWeaponSkill skill) {
        return WeaponItemRenderer.texture("weapon_" + skill.relic().id);
    }

    @Override public void doRender(EntityWeaponSkill skill, double x, double y, double z, float yaw, float partial) {
        Relic relic = skill.relic();
        String name = "weapon_" + relic.id;
        SandWormRig rig = SandWormRig.of(name);
        RigMesh mesh = WeaponItemRenderer.mesh(name);
        float[][] pose = rig.pose("skill", Math.min(rig.length("skill"), skill.time(partial)));
        bindEntityTexture(skill);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180 - skill.rotationYaw, 0, 1, 0);
        GlStateManager.scale(relic.size / 16, relic.size / 16, relic.size / 16);
        // Each was drawn in front of its sword; here it is moved to where it belongs.
        if (relic == Relic.FROST) GlStateManager.translate(0, 0, 8);
        if (relic == Relic.STORM) GlStateManager.translate(0, 0, 18);
        if (relic == Relic.SCYTHE) GlStateManager.translate(0, -12, 0);
        // The crescent was drawn level with the raised sword; it flies at the height of a body.
        if (relic == Relic.SHADOW) GlStateManager.translate(0, -15, 0);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableNormalize();
        GlStateManager.disableCull();
        for (int i = 0; i < rig.bones.length; i++) {
            String bone = rig.bones[i].name;
            if (rig.bones[i].parent >= 0 || WeaponItemRenderer.OWN.contains(bone)) continue;
            if (relic == Relic.STORM && !bone.equals("main") && !bone.equals("flash")) continue;
            mesh.draw(i, pose);
        }
        GlStateManager.enableCull();
        GlStateManager.disableNormalize();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
