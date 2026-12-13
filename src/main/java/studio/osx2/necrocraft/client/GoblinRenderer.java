package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityGoblin;
import studio.osx2.necrocraft.EntityGoblinKing;
import studio.osx2.necrocraft.EntityGoblinWarrior;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** Draws a goblin from its Blockbench bones and picks the movements out of what the entity says it is doing. */
final class GoblinRenderer<T extends EntityGoblin> extends Render<T> {
    private static final class Memory {
        int word;
        float movedAt = -1000;
        float guard, sneak;
    }

    private final String name;
    private final ResourceLocation texture;
    private final Map<EntityGoblin, Memory> memories = new WeakHashMap<>();
    private RigMesh mesh;

    GoblinRenderer(RenderManager manager, String name) {
        super(manager);
        this.name = name;
        texture = new ResourceLocation(NecroCraft.ID, "textures/entity/" + name + ".png");
        shadowSize = .45F;
    }

    @Override protected ResourceLocation getEntityTexture(T entity) { return texture; }

    private static void blend(float[][] pose, float[][] to, float amount) {
        for (int i = 0; i < pose.length; i++)
            for (int k = 0; k < 9; k++) pose[i][k] += (to[i][k] - pose[i][k]) * amount;
    }

    private static float smooth(float t) {
        t = MathHelper.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private float[][] pose(SandWormRig rig, T goblin, float partial) {
        Memory memory = memories.computeIfAbsent(goblin, g -> new Memory());
        float age = goblin.ticksExisted + partial, seconds = age / 20;
        if (memory.word != goblin.moveWord()) {
            memory.word = goblin.moveWord();
            memory.movedAt = age;
        }
        float speed = Math.min(1, goblin.prevLimbSwingAmount + (goblin.limbSwingAmount - goblin.prevLimbSwingAmount) * partial);
        float step = goblin.limbSwing - goblin.limbSwingAmount * (1 - partial);

        float[][] pose = rig.pose("idle", seconds % rig.length("idle"));
        if (goblin instanceof EntityGoblinKing && ((EntityGoblinKing) goblin).seated()) {
            pose = rig.pose("sit", seconds % rig.length("sit"));
            speed = 0;
        }
        // Standing ready, the warrior levels the spear; a thief on tiptoe sinks down. Both come on gradually.
        boolean emptyHanded = goblin instanceof EntityGoblinWarrior && !((EntityGoblinWarrior) goblin).armed();
        memory.guard += ((goblin.alert() && !emptyHanded ? 1 : 0) - memory.guard) * .1F;
        memory.sneak += ((goblin.sneaking() ? 1 : 0) - memory.sneak) * .1F;
        if (memory.guard > .01F && rig.length("guard") > 0) blend(pose, rig.pose("guard", seconds % rig.length("guard")), memory.guard);
        if (speed > .02F) {
            // One cycle of the legs for every stride the game counts.
            float cycle = step * .8F / (float) (Math.PI * 2);
            float[][] stride = rig.pose("walk", cycle % 1 * rig.length("walk"));
            blend(stride, rig.pose("run", cycle % 1 * rig.length("run")), MathHelper.clamp((speed - .45F) * 3F, 0, 1));
            if (memory.sneak > .01F && rig.length("sneak") > 0) blend(stride, rig.pose("sneak", cycle % 1 * rig.length("sneak")), memory.sneak);
            // With an enemy in sight the spear stays levelled while the legs run.
            if (memory.guard > .01F && rig.bone("spear") >= 0) {
                float[][] held = rig.pose("guard", seconds % rig.length("guard"));
                for (String arm : new String[]{"arm_right", "forearm_right", "spear"}) {
                    int bone = rig.bone(arm);
                    for (int k = 0; k < 6; k++) stride[bone][k] += (held[bone][k] - stride[bone][k]) * memory.guard;
                }
            }
            blend(pose, stride, Math.min(1, speed * 3));
        } else if (memory.sneak > .01F && rig.length("sneak") > 0) blend(pose, rig.pose("sneak", 0), memory.sneak);
        int move = goblin.move();
        if (move > 0 && move < EntityGoblin.CLIPS.length) {
            String clip = EntityGoblin.CLIPS[move];
            float at = (age - memory.movedAt) / 20, length = rig.length(clip);
            // rolling and sitting dazed go round and round for as long as they last
            if (move == EntityGoblin.ROLL || move == EntityGoblin.DIZZY) blend(pose, rig.pose(clip, at % length), smooth((age - memory.movedAt) / 2));
            else if (at < length) blend(pose, rig.pose(clip, at), Math.min(smooth((age - memory.movedAt) / 2), smooth((length - at) * 20 / 3)));
        }
        int head = rig.bone("head");
        if (goblin.getHealth() <= 0 || goblin.deathTime > 0) {
            blend(pose, rig.pose("death", Math.min(rig.length("death"), (goblin.deathTime + partial) / 20)), smooth((goblin.deathTime + partial) / 3));
        } else {
            if (goblin.hurtTime > 0 && move == EntityGoblin.NONE) blend(pose, rig.pose("hurt", (goblin.maxHurtTime - goblin.hurtTime + partial) / 20), .8F);
            if (head >= 0 && move != EntityGoblin.ROLL && move != EntityGoblin.DIZZY && move != EntityGoblin.CURL) {
                float body = goblin.prevRenderYawOffset + MathHelper.wrapDegrees(goblin.renderYawOffset - goblin.prevRenderYawOffset) * partial;
                float look = goblin.prevRotationYawHead + MathHelper.wrapDegrees(goblin.rotationYawHead - goblin.prevRotationYawHead) * partial;
                pose[head][3] -= .6F * (goblin.prevRotationPitch + (goblin.rotationPitch - goblin.prevRotationPitch) * partial);
                pose[head][4] -= MathHelper.clamp(MathHelper.wrapDegrees(look - body), -50, 50);
            }
        }
        if (emptyHanded) {
            int spear = rig.bone("spear");
            for (int k = 6; k < 9; k++) pose[spear][k] = 0;
        }
        return pose;
    }

    private static final java.util.Map<String, RigMesh> FIST_MESHES = new java.util.HashMap<>();

    /**
     * The king's model holds a rough little goblin of its own for eating and throwing. In its place the very goblin he took
     * is drawn, with its own model and texture, so that it does not change its looks between his fist and the flight.
     */
    private void fist(EntityGoblinKing king, SandWormRig rig, float[][] pose, float partial) {
        String name = king.fistModel();
        int snack = rig.bone("snack");
        if (name == null || snack < 0 || pose[snack][6] < .01F) return;
        SandWormRig small = SandWormRig.of(name);
        RigMesh body = FIST_MESHES.computeIfAbsent(name, n -> new RigMesh(small));
        GlStateManager.pushMatrix();
        // Down the chain of bones to the fist, as the mesh itself would go.
        java.util.List<Integer> chain = new java.util.ArrayList<>();
        for (int b = snack; b >= 0; b = rig.bones[b].parent) chain.add(0, b);
        for (int b : chain) {
            SandWormRig.Bone bone = rig.bones[b];
            float[] p = pose[b];
            GlStateManager.translate(bone.origin[0] + p[0], bone.origin[1] + p[1], bone.origin[2] + p[2]);
            if (bone.rest[2] + p[5] != 0) GlStateManager.rotate(bone.rest[2] + p[5], 0, 0, 1);
            if (bone.rest[1] + p[4] != 0) GlStateManager.rotate(bone.rest[1] + p[4], 0, 1, 0);
            if (bone.rest[0] + p[3] != 0) GlStateManager.rotate(bone.rest[0] + p[3], 1, 0, 0);
            GlStateManager.scale(p[6], p[7], p[8]);
            GlStateManager.translate(-bone.origin[0], -bone.origin[1], -bone.origin[2]);
        }
        // The rough figure stands about 14 units high round (-11, 4.6, 0); a goblin is about 30.
        GlStateManager.translate(-11, -2.2, 0);
        GlStateManager.scale(.46F, .46F, .46F);
        bindTexture(new ResourceLocation(NecroCraft.ID, "textures/entity/" + name + ".png"));
        float[][] held = small.pose("fly", (king.ticksExisted + partial) / 20 % Math.max(.05F, small.length("fly")));
        for (int i = 0; i < small.bones.length; i++) if (small.bones[i].parent < 0) body.draw(i, held);
        GlStateManager.popMatrix();
        bindEntityTexture((T) king);
        pose[snack][6] = pose[snack][7] = pose[snack][8] = 0;
    }

    @Override public void doRender(T goblin, double x, double y, double z, float yaw, float partial) {
        if(goblin instanceof EntityGoblinKing&&((EntityGoblinKing)goblin).hiddenInMine())return;
        SandWormRig rig = SandWormRig.of(name);
        if (mesh == null) mesh = new RigMesh(rig);
        float body = goblin.prevRenderYawOffset + MathHelper.wrapDegrees(goblin.renderYawOffset - goblin.prevRenderYawOffset) * partial;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        if (goblin.hamletSleeping()) {
            GlStateManager.translate(0,.23,-.33);
            GlStateManager.rotate(goblin.hamletStirring()?-79:-90,1,0,0);
        } else GlStateManager.rotate(180 - body, 0, 1, 0);
        float size = goblin instanceof EntityGoblinKing ? EntityGoblinKing.SIZE : 1;
        GlStateManager.scale(size / 16F, size / 16F, size / 16F);
        GlStateManager.enableNormalize();
        GlStateManager.color(1, goblin.hurtTime > 0 || goblin.deathTime > 0 ? .5F : 1, goblin.hurtTime > 0 || goblin.deathTime > 0 ? .5F : 1, 1);
        shadowSize = goblin instanceof EntityGoblinKing ? 1.7F : .45F;
        bindEntityTexture(goblin);
        float[][] pose = goblin.hamletSleeping() ? rig.pose("idle", 0) : pose(rig, goblin, partial);
        // A glowing one is drawn once more as a plain outline that shows through walls.
        if (renderOutlines) {
            GlStateManager.enableColorMaterial();
            GlStateManager.enableOutlineMode(getTeamColor(goblin));
        }
        if (goblin instanceof EntityGoblinKing) {
            EntityGoblinKing king = (EntityGoblinKing) goblin;
            fist(king, rig, pose, partial);
            // The crown knocked off and the cage thrown are not on him.
            int crown = rig.bone("crown"), cage = rig.bone("cage"), weapon = rig.bone("weapon");
            if (king.forkless() && weapon >= 0) pose[weapon][6] = pose[weapon][7] = pose[weapon][8] = 0;
            if (king.crownless() && crown >= 0) pose[crown][6] = pose[crown][7] = pose[crown][8] = 0;
            if (king.cageless() && cage >= 0 && king.move() != EntityGoblin.CAGE_DROP) pose[cage][6] = pose[cage][7] = pose[cage][8] = 0;
        }
        for (int i = 0; i < rig.bones.length; i++) if (rig.bones[i].parent < 0) mesh.draw(i, pose);
        if (renderOutlines) {
            GlStateManager.disableOutlineMode();
            GlStateManager.disableColorMaterial();
        }
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
        super.doRender(goblin, x, y, z, yaw, partial);
    }
}
