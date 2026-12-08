package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityBellion;
import studio.osx2.necrocraft.EntityIgris;

/**
 * When Igris and Bellion play which of their Blockbench animations. Everything is worked out on the client from what
 * it already sees: the start of an arm swing, a sudden jump of the body (Igris's step), the first moments of a fresh
 * entity and its death. The movements themselves are in models/blockbench/shadow_*.bbmodel.
 */
final class KnightMotion {
    static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5, CAPE = 6;
    static final int RIGHT_FOREARM = 7, LEFT_FOREARM = 8, RIGHT_SHIN = 9, LEFT_SHIN = 10;
    private static final String[] BONES = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg", "cape",
            "right_forearm", "left_forearm", "right_shin", "left_shin"};
    private static final float READY = 80, FLOURISH_EVERY = 220;

    /** The turn of every limb in radians as {x, y, z}, and what happens to the body as a whole. */
    static final class Pose {
        final float[][] limb = new float[11][3];
        /** Pixels the body sinks and slides, its lean forward and sideways and its turn about itself in degrees. */
        float drop, slide, lean, roll, spin;
        /** The blow being played and its moment in ticks, for the trail of the blade. */
        String strike;
        float strikeAt;

        /** Moves this pose towards another one. */
        private void blend(Pose to, float amount) {
            for (int i = 0; i < limb.length; i++)
                for (int k = 0; k < 3; k++) limb[i][k] += (to.limb[i][k] - limb[i][k]) * amount;
            drop += (to.drop - drop) * amount;
            slide += (to.slide - slide) * amount;
            roll += (to.roll - roll) * amount;
            lean += (to.lean - lean) * amount;
            spin += (to.spin - spin) * amount;
        }
    }

    private static final class Memory {
        float swungAt = -1000, lungedAt = -1000, movedAt = -1000;
        int moveWord;
        int swing, lastProgress = -1;
        boolean quaked;
        double x, z;
        int seen = -1;
    }

    private final Map<EntityLivingBase, Memory> memories = new WeakHashMap<>();
    private final KnightClips clips;

    KnightMotion(String name) { clips = new KnightClips(name); }

    /** The pose of one clip at a moment given in ticks. */
    Pose play(String clip, float ticks) {
        Pose pose = new Pose();
        float seconds = ticks / 20;
        for (int i = 0; i < BONES.length; i++) {
            float[] turn = clips.sample(clip, BONES[i], "rotation", seconds);
            for (int k = 0; k < 3; k++) pose.limb[i][k] = turn[k] * (float) Math.PI / 180;
        }
        float[] root = clips.sample(clip, "root", "rotation", seconds);
        pose.lean = root[0];
        pose.spin = root[1];
        pose.roll = root[2];
        float[] moved = clips.sample(clip, "root", "position", seconds);
        pose.drop = -moved[1];
        pose.slide = moved[2];
        return pose;
    }

    private float ticks(String clip) { return clips.length(clip) * 20; }

    Pose pose(EntityLivingBase knight, float step, float speed, float age, float headYaw, float headPitch) {
        Memory memory = memories.computeIfAbsent(knight, k -> new Memory());
        if (knight instanceof EntityIgris) return opponent((EntityIgris) knight, memory, step, speed, age, headYaw, headPitch);
        if (knight instanceof EntityBellion) return marshal((EntityBellion) knight, memory, step, speed, age, headYaw, headPitch);
        watch(knight, memory, age);
        speed = Math.min(1, speed);
        float since = age - memory.swungAt;
        boolean ready = since < READY;

        Pose pose = play(ready ? "ready" : "idle", age);
        // Coming off guard is slow, not a snap.
        if (ready && since > READY - 16) pose.blend(play("idle", age), smooth((since - READY + 16) / 16));
        if (speed > .02F) {
            float cycle = step * .6662F / (float) (Math.PI * 2) * 20;
            Pose stride = play("walk", cycle);
            stride.blend(play("run", cycle), MathHelper.clamp((speed - .45F) * 2.5F, 0, 1));
            pose.blend(stride, Math.min(1, speed * 3));
        }
        float quiet = age % FLOURISH_EVERY, salute = ticks("salute");
        if (!ready && speed < .05F && age > ticks("rise") && quiet < salute) pose.blend(play("salute", quiet), edge(quiet, salute, 5));

        String blow = "attack" + (memory.swing % 3 + 1);
        if (since < ticks(blow)) {
            Pose strike = play(blow, since);
            float amount = edge(since, ticks(blow), 3);
            pose.blend(strike, amount);
            // A full turn must not be blended back, or the body would unwind the wrong way.
            if (Math.abs(strike.spin) > 90) pose.spin = strike.spin;
            pose.strike = blow;
            pose.strikeAt = since;
            // The third blow comes down hard: the ground answers.
            if (blow.equals("attack3") && !memory.quaked && since >= (clips.has("dash") ? 9 : 12.8F)) {
                memory.quaked = true;
                quake(knight);
            }
        }
        float lunge = age - memory.lungedAt;
        if (clips.has("dash") && lunge < ticks("dash")) {
            pose.blend(play("dash", lunge), edge(lunge, ticks("dash"), 2));
            pose.strike = "dash";
            pose.strikeAt = lunge;
        }
        if (knight.hurtTime > 0) {
            float jolt = MathHelper.sin(knight.hurtTime / 10F * (float) Math.PI);
            pose.lean -= 9 * jolt;
            pose.limb[HEAD][0] -= .35F * jolt;
        }
        float rise = ticks("rise");
        if (age < rise) pose.blend(play("rise", age), smooth(MathHelper.clamp((rise - age) / 5, 0, 1)));
        if (knight.deathTime > 0) pose.blend(play("death", knight.deathTime), smooth(Math.min(1, knight.deathTime / 4F)));
        else if (age >= rise) {
            pose.limb[HEAD][0] += headPitch;
            pose.limb[HEAD][1] += headYaw;
        }
        return pose;
    }

    /** The clip of each of the opponent's moves and how fast it runs; the speed keeps the blow on the server's tick. */
    private static final String[] MOVES = {null, "attack1", "attack2", "attack3", "punch1", "punch2", "kick", "grab",
            "choke", "throw", "change", "dash", "stagger", "throne", "stand_up"};
    private static final float[] SPEED = {1, 1.25F, 1.25F, 1.15F, 1, 1, 1, 1, 1, 1, 1.1F, 2.4F, 1, 1, 1};

    /** Igris as an opponent says himself what he is doing. */
    private Pose opponent(EntityIgris knight, Memory memory, float step, float speed, float age, float headYaw, float headPitch) {
        speed = Math.min(1, speed);
        if (memory.moveWord != knight.moveWord()) {
            memory.moveWord = knight.moveWord();
            memory.movedAt = age;
            memory.quaked = false;
        }
        String stance = knight.bare() ? "guard" : "ready";
        Pose pose = play(stance, age);
        int move = knight.move();
        if (speed > .02F && move == EntityIgris.NONE) {
            float cycle = step * .6662F / (float) (Math.PI * 2) * 20;
            Pose stride = play("walk", cycle);
            stride.blend(play("run", cycle), MathHelper.clamp((speed - .35F) * 2.5F, 0, 1));
            Pose guard = play(stance, age);
            // With his fists up he runs with them up.
            if (knight.bare()) for (int i : new int[]{RIGHT_ARM, LEFT_ARM, RIGHT_FOREARM, LEFT_FOREARM}) stride.limb[i] = guard.limb[i].clone();
            pose.blend(stride, Math.min(1, speed * 3));
        }
        if (move > 0 && move < MOVES.length) {
            String clip = MOVES[move];
            float at = (age - memory.movedAt) * SPEED[move];
            boolean loop = move == EntityIgris.CHOKE || move == EntityIgris.SIT;
            if (loop || at < ticks(clip)) {
                Pose played = play(clip, at);
                // Quick into the move, and out of it only at the very end.
                float in = move >= EntityIgris.SIT ? 1 : smooth(MathHelper.clamp((age - memory.movedAt) / 2, 0, 1));
                float out = loop ? 1 : smooth(MathHelper.clamp((ticks(clip) - at) / (move == EntityIgris.STAND ? 8 : 3), 0, 1));
                pose.blend(played, Math.min(in, out));
                if (!knight.bare() && move <= EntityIgris.SLAM) {
                    pose.strike = clip;
                    pose.strikeAt = at;
                }
                if (move == EntityIgris.SLAM && !memory.quaked && at >= 9) {
                    memory.quaked = true;
                    quake(knight);
                }
            }
        }
        if (knight.hurtTime > 0 && move == EntityIgris.NONE) pose.lean -= 6 * MathHelper.sin(knight.hurtTime / 10F * (float) Math.PI);
        float rise = ticks("rise");
        if (age < rise && move == EntityIgris.NONE) pose.blend(play("rise", age), smooth(MathHelper.clamp((rise - age) / 5, 0, 1)));
        if (knight.deathTime > 0) pose.blend(play("death", knight.deathTime), smooth(Math.min(1, knight.deathTime / 4F)));
        else if (move < EntityIgris.SIT) {
            pose.limb[HEAD][0] += headPitch * .6F;
            pose.limb[HEAD][1] += headYaw * .6F;
        }
        return pose;
    }

    /** The clip of each of Bellion's moves and how fast it runs. */
    private static final String[] MARSHAL = {null, "attack1", "attack2", "attack3", "lash", "erupt", "leap", "rally", "stagger", "rise", "rise"};
    private static final float[] PACE = {1, 1.25F, 1.25F, 1, 1, 1, 1, 1, 1, 1, 1};

    private Pose marshal(EntityBellion knight, Memory memory, float step, float speed, float age, float headYaw, float headPitch) {
        speed = Math.min(1, speed);
        if (memory.moveWord != knight.moveWord()) {
            memory.moveWord = knight.moveWord();
            memory.movedAt = age;
            memory.quaked = false;
        }
        int move = knight.move();
        // At ease the blade rests on the shoulder; with an enemy near it is down and ready.
        boolean idle = move == EntityBellion.NONE && knight.serves() && speed < .02F && age - memory.movedAt > READY;
        Pose pose = play(idle ? "idle" : "ready", age);
        if (speed > .02F && move == EntityBellion.NONE) {
            float cycle = step * .6662F / (float) (Math.PI * 2) * 20;
            Pose stride = play("walk", cycle);
            stride.blend(play("run", cycle), MathHelper.clamp((speed - .45F) * 2.5F, 0, 1));
            pose.blend(stride, Math.min(1, speed * 3));
        }
        float since = age - memory.movedAt;
        if (move == EntityBellion.KNEEL) pose = play("rise", 0);
        else if (move > 0 && move < MARSHAL.length) {
            String clip = MARSHAL[move];
            float at = since * PACE[move];
            if (at < ticks(clip)) {
                Pose played = play(clip, at);
                float in = move == EntityBellion.STAND ? 1 : smooth(MathHelper.clamp(since / 2, 0, 1));
                float out = smooth(MathHelper.clamp((ticks(clip) - at) / (move == EntityBellion.STAND ? 8 : 3), 0, 1));
                pose.blend(played, Math.min(in, out));
                if (Math.abs(played.spin) > 90) pose.spin = played.spin;
                // The ribbon follows the short blade only; while the chain is out it is drawn instead.
                if (move == EntityBellion.CLEAVE || move == EntityBellion.BACK) {
                    pose.strike = clip;
                    pose.strikeAt = at;
                }
                if (move == EntityBellion.LEAP && !memory.quaked && since >= 18) {
                    memory.quaked = true;
                    quake(knight);
                }
            }
        }
        if (knight.hurtTime > 0 && move == EntityBellion.NONE) pose.lean -= 6 * MathHelper.sin(knight.hurtTime / 10F * (float) Math.PI);
        // A shadow rises out of the dark when it is called.
        float rise = ticks("rise");
        if (knight.serves() && age < rise && move == EntityBellion.NONE) pose.blend(play("rise", age), smooth(MathHelper.clamp((rise - age) / 5, 0, 1)));
        if (knight.deathTime > 0) pose.blend(play("death", knight.deathTime), smooth(Math.min(1, knight.deathTime / 4F)));
        else if (move != EntityBellion.KNEEL && move != EntityBellion.STAND) {
            pose.limb[HEAD][0] += headPitch * .6F;
            pose.limb[HEAD][1] += headYaw * .6F;
        }
        return pose;
    }

    private void watch(EntityLivingBase knight, Memory memory, float age) {
        int progress = knight.isSwingInProgress ? knight.swingProgressInt : -1;
        // A new swing: the arm was still, or its count started again.
        if (progress >= 0 && (memory.lastProgress < 0 || progress < memory.lastProgress) && age - memory.swungAt > 8) {
            memory.swing = age - memory.swungAt > READY ? 0 : memory.swing + 1;
            memory.swungAt = age;
            memory.quaked = false;
        }
        memory.lastProgress = progress;
        if (knight.ticksExisted != memory.seen) {
            double dx = knight.posX - memory.x, dz = knight.posZ - memory.z;
            if (memory.seen >= 0 && knight.ticksExisted - memory.seen < 4 && dx * dx + dz * dz > .8 && age - memory.lungedAt > 13)
                memory.lungedAt = age;
            memory.x = knight.posX;
            memory.z = knight.posZ;
            memory.seen = knight.ticksExisted;
        }
    }

    private static void quake(EntityLivingBase knight) {
        double yaw = Math.toRadians(knight.renderYawOffset);
        double x = knight.posX - Math.sin(yaw) * 2, z = knight.posZ + Math.cos(yaw) * 2;
        net.minecraft.world.World world = knight.world;
        net.minecraft.block.state.IBlockState ground = world.getBlockState(new net.minecraft.util.math.BlockPos(x, knight.posY - .5, z));
        int id = net.minecraft.block.Block.getStateId(ground);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, r = .4 + (i % 3) * .5;
            world.spawnParticle(net.minecraft.util.EnumParticleTypes.BLOCK_DUST, x + Math.cos(a) * r, knight.posY + .1, z + Math.sin(a) * r,
                    Math.cos(a) * .25, .35 + (i % 4) * .08, Math.sin(a) * .25, id);
        }
        world.playSound(x, knight.posY, z, net.minecraft.init.SoundEvents.ENTITY_GENERIC_EXPLODE, net.minecraft.util.SoundCategory.HOSTILE, .6F, 1.5F, false);
    }

    /** Rises over `edge` ticks, holds, and falls over `edge` ticks. */
    private static float edge(float time, float length, float edge) {
        return smooth(MathHelper.clamp(Math.min(time, length - time) / edge, 0, 1));
    }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }
}
