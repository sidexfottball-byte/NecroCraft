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
        int word = Integer.MIN_VALUE;
        boolean seated;
        float movedAt = -1000, lastAge = Float.NaN, bridgeAt;
        float guard, sneak, sleep, stir;
        float[][] lastPose, bridgeFrom;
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

    private static float approach(float value, boolean goal, float dt, float seconds) {
        return value + ((goal ? 1 : 0) - value) * (1 - (float)Math.exp(-dt / (20 * seconds)));
    }

    private static float[][] copy(float[][] pose) {
        float[][] out = new float[pose.length][];
        for (int i = 0; i < pose.length; i++) out[i] = pose[i].clone();
        return out;
    }

    /** Time-based pose handoff. Wrap only the boundary, not the authored spin. */
    private static void bridge(float[][] pose, float[][] from, float weight) {
        for (int i = 0; i < pose.length; i++) {
            for (int k = 0; k < pose[i].length; k++) {
                float distance = from[i][k] - pose[i][k];
                if (k >= 3 && k <= 5) distance = MathHelper.wrapDegrees(distance);
                pose[i][k] += distance * weight;
            }
        }
    }

    private float[][] pose(SandWormRig rig, T goblin, float partial, Memory memory) {
        float age = goblin.ticksExisted + partial, seconds = age / 20;
        boolean seated = goblin instanceof EntityGoblinKing && ((EntityGoblinKing) goblin).seated();
        boolean fresh = !Float.isFinite(memory.lastAge) || age < memory.lastAge || age - memory.lastAge > 8;
        float elapsed = fresh ? 0 : age - memory.lastAge;
        if (memory.word != goblin.moveWord() || memory.seated != seated || fresh) {
            if (memory.word != goblin.moveWord() || age < memory.lastAge) memory.movedAt = age;
            memory.word = goblin.moveWord();
            memory.seated = seated;
            memory.bridgeFrom = fresh || memory.lastPose == null ? null : copy(memory.lastPose);
            memory.bridgeAt = age;
        }
        memory.lastAge = age;
        boolean asleep = goblin.hamletSleeping(), stirring = goblin.hamletStirring();
        memory.sleep = fresh ? (asleep ? 1 : 0) : approach(memory.sleep, asleep, elapsed, .125F);
        memory.stir = fresh ? (stirring ? 1 : 0) : approach(memory.stir, stirring, elapsed, .10F);
        float speed = Math.min(1, goblin.prevLimbSwingAmount + (goblin.limbSwingAmount - goblin.prevLimbSwingAmount) * partial);
        float step = goblin.limbSwing - goblin.limbSwingAmount * (1 - partial);

        float[][] pose = rig.pose("idle", seconds % rig.length("idle"));
        if (seated) {
            pose = rig.pose("sit", seconds % rig.length("sit"));
            speed = 0;
        }
        // Standing ready, the warrior levels the spear; a thief on tiptoe sinks down. Both come on gradually.
        boolean emptyHanded = goblin instanceof EntityGoblinWarrior && !((EntityGoblinWarrior) goblin).armed();
        boolean guarded = goblin.alert() && !emptyHanded;
        memory.guard = fresh ? (guarded ? 1 : 0) : approach(memory.guard, guarded, elapsed, .095F);
        memory.sneak = fresh ? (goblin.sneaking() ? 1 : 0) : approach(memory.sneak, goblin.sneaking(), elapsed, .12F);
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
                    if (bone < 0) continue;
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
            if (length > 0) {
                if (move == EntityGoblin.ROLL || move == EntityGoblin.DIZZY)
                    blend(pose, rig.pose(clip, at % length), smooth((age - memory.movedAt) / 2));
                else if (at < length)
                    blend(pose, rig.pose(clip, at), Math.min(smooth((age - memory.movedAt) / 2), smooth((length - at) * 20 / 3)));
            }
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
        if (memory.sleep > .002F && goblin.deathTime == 0) blend(pose, rig.pose("idle", 0), memory.sleep);
        if (memory.bridgeFrom != null && goblin.deathTime == 0) {
            float t = (age - memory.bridgeAt) / 2.8F;
            if (t >= 1) memory.bridgeFrom = null;
            else bridge(pose, memory.bridgeFrom, 1 - smooth(t));
        }
        if (emptyHanded) {
            int spear = rig.bone("spear");
            if (spear >= 0) for (int k = 6; k < 9; k++) pose[spear][k] = 0;
        }
        // Never feed temporary invisibility masks from the king's render pass back into the blend.
        if (memory.lastPose == null) memory.lastPose = copy(pose);
        else for (int i = 0; i < pose.length; i++) System.arraycopy(pose[i], 0, memory.lastPose[i], 0, pose[i].length);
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
        Memory memory = memories.computeIfAbsent(goblin, g -> new Memory());
        float[][] pose = pose(rig, goblin, partial, memory);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        float sleep = goblin.deathTime > 0 ? 0 : memory.sleep;
        GlStateManager.rotate(MathHelper.wrapDegrees(180 - body) * (1 - sleep), 0, 1, 0);
        if (sleep > .002F) {
            GlStateManager.translate(0, .23 * sleep, -.33 * sleep);
            GlStateManager.rotate((-90 + 11 * memory.stir) * sleep, 1, 0, 0);
        }
        float size = goblin instanceof EntityGoblinKing ? EntityGoblinKing.SIZE : 1;
        GlStateManager.scale(size / 16F, size / 16F, size / 16F);
        GlStateManager.enableNormalize();
        GlStateManager.color(1, goblin.hurtTime > 0 || goblin.deathTime > 0 ? .5F : 1, goblin.hurtTime > 0 || goblin.deathTime > 0 ? .5F : 1, 1);
        shadowSize = goblin instanceof EntityGoblinKing ? 1.7F : .45F;
        bindEntityTexture(goblin);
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
