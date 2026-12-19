package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import studio.osx2.necrocraft.EntityGraveDigger;

/**
 * Grave Digger (Могильщик) - Forge 1.12.2, texture 128x64.
 * Generated from grave_digger.bbmodel. Animations are the same keyframes as in Blockbench
 * (idle, walk, attack, burrow), sampled with Catmull-Rom like Blockbench does.
 * The entity reports the attack and burrow ticks (-1 when not playing; attack 20 ticks, burrow 64).
 * Burrow: the model sinks fully underground from tick 31 to tick 42; teleport the entity in that window.
 */
public final class ModelGraveDigger extends ModelBase {
    public static final int ATTACK_TICKS = 20, BURROW_TICKS = 64;

    public final ModelRenderer body;
    public final ModelRenderer chest;
    public final ModelRenderer head;
    public final ModelRenderer jaw;
    public final ModelRenderer hat;
    public final ModelRenderer rightArm;
    public final ModelRenderer rightForearm;
    public final ModelRenderer shovel;
    public final ModelRenderer leftArm;
    public final ModelRenderer leftForearm;
    public final ModelRenderer coffin;
    public final ModelRenderer lid;
    public final ModelRenderer rightLeg;
    public final ModelRenderer leftLeg;
    private final ModelRenderer[] bones;
    private final float[][] basePoint;
    private final float[][] rot = new float[14][3], pos = new float[14][3], scl = new float[14][3];

    public ModelGraveDigger() {
        textureWidth = 128;
        textureHeight = 64;
        body = new ModelRenderer(this);
        body.setRotationPoint(0.0F, 15.0F, 0.0F);
        body.cubeList.add(new ModelBox(body, 0, 18, -4.5F, -3.0F, -2.5F, 9, 4, 5, 0.0F, false)); // pelvis

        chest = new ModelRenderer(this);
        chest.setRotationPoint(0.0F, -2.0F, 0.0F);
        body.addChild(chest);
        chest.cubeList.add(new ModelBox(chest, 0, 0, -5.5F, -10.0F, -5.0F, 11, 10, 8, 0.0F, false)); // torso

        head = new ModelRenderer(this);
        head.setRotationPoint(0.0F, -6.0F, -5.0F);
        chest.addChild(head);
        head.cubeList.add(new ModelBox(head, 64, 11, -3.5F, -5.0F, -6.0F, 7, 7, 7, 0.0F, false)); // head

        jaw = new ModelRenderer(this);
        jaw.setRotationPoint(0.0F, 2.0F, -1.0F);
        head.addChild(jaw);
        jaw.cubeList.add(new ModelBox(jaw, 40, 27, -3.0F, 0.0F, -4.5F, 6, 2, 5, 0.0F, false)); // jaw

        hat = new ModelRenderer(this);
        hat.setRotationPoint(0.0F, -5.0F, -2.5F);
        head.addChild(hat);
        hat.cubeList.add(new ModelBox(hat, 64, 0, -5.0F, -1.0F, -5.0F, 10, 1, 10, 0.0F, false)); // hat_brim
        hat.cubeList.add(new ModelBox(hat, 16, 27, -3.0F, -4.0F, -3.0F, 6, 3, 6, 0.0F, false)); // hat_crown

        rightArm = new ModelRenderer(this);
        rightArm.setRotationPoint(-7.5F, -9.0F, -0.5F);
        chest.addChild(rightArm);
        rightArm.cubeList.add(new ModelBox(rightArm, 64, 28, -2.0F, -1.0F, -2.0F, 4, 8, 4, 0.0F, false)); // right_upper

        rightForearm = new ModelRenderer(this);
        rightForearm.setRotationPoint(0.0F, 7.0F, 0.0F);
        rightArm.addChild(rightForearm);
        rightForearm.cubeList.add(new ModelBox(rightForearm, 80, 28, -1.5F, 0.0F, -1.5F, 3, 5, 3, 0.0F, false)); // right_lower
        rightForearm.cubeList.add(new ModelBox(rightForearm, 92, 28, -2.0F, 5.0F, -3.5F, 4, 3, 4, 0.0F, false)); // right_fist

        shovel = new ModelRenderer(this);
        shovel.setRotationPoint(0.0F, 6.5F, -2.5F);
        rightForearm.addChild(shovel);
        shovel.cubeList.add(new ModelBox(shovel, 112, 11, -0.5F, -14.5F, -0.5F, 1, 16, 1, 0.0F, false)); // shaft
        shovel.cubeList.add(new ModelBox(shovel, 116, 13, -2.0F, 1.5F, -0.5F, 4, 5, 1, 0.0F, false)); // blade
        shovel.cubeList.add(new ModelBox(shovel, 116, 11, -1.5F, -15.5F, -0.5F, 3, 1, 1, 0.0F, false)); // grip

        leftArm = new ModelRenderer(this);
        leftArm.setRotationPoint(7.5F, -9.0F, -0.5F);
        chest.addChild(leftArm);
        leftArm.cubeList.add(new ModelBox(leftArm, 64, 28, -2.0F, -1.0F, -2.0F, 4, 8, 4, 0.0F, false)); // left_upper

        leftForearm = new ModelRenderer(this);
        leftForearm.setRotationPoint(0.0F, 7.0F, 0.0F);
        leftArm.addChild(leftForearm);
        leftForearm.cubeList.add(new ModelBox(leftForearm, 80, 28, -1.5F, 0.0F, -1.5F, 3, 5, 3, 0.0F, false)); // left_lower
        leftForearm.cubeList.add(new ModelBox(leftForearm, 92, 28, -2.0F, 5.0F, -3.5F, 4, 3, 4, 0.0F, false)); // left_fist

        coffin = new ModelRenderer(this);
        coffin.setRotationPoint(0.0F, -7.0F, 5.0F);
        chest.addChild(coffin);
        coffin.cubeList.add(new ModelBox(coffin, 38, 0, -4.5F, -8.0F, -2.0F, 9, 16, 4, 0.0F, false)); // coffin

        lid = new ModelRenderer(this);
        lid.setRotationPoint(-4.5F, 0.0F, 2.0F);
        coffin.addChild(lid);
        lid.cubeList.add(new ModelBox(lid, 92, 11, 0.0F, -8.0F, 0.0F, 9, 16, 1, 0.0F, false)); // lid

        rightLeg = new ModelRenderer(this);
        rightLeg.setRotationPoint(-2.5F, 15.0F, 0.0F);
        rightLeg.cubeList.add(new ModelBox(rightLeg, 0, 27, -2.0F, 0.0F, -2.0F, 4, 9, 4, 0.0F, false)); // right_leg

        leftLeg = new ModelRenderer(this);
        leftLeg.setRotationPoint(2.5F, 15.0F, 0.0F);
        leftLeg.cubeList.add(new ModelBox(leftLeg, 0, 27, -2.0F, 0.0F, -2.0F, 4, 9, 4, 0.0F, false)); // left_leg

        bones = new ModelRenderer[] {body, chest, head, jaw, hat, rightArm, rightForearm, shovel, leftArm, leftForearm, coffin, lid, rightLeg, leftLeg};
        basePoint = new float[bones.length][];
        for (int i = 0; i < bones.length; i++)
            basePoint[i] = new float[] {bones[i].rotationPointX, bones[i].rotationPointY, bones[i].rotationPointZ};
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
        body.render(scale);
        rightLeg.render(scale);
        leftLeg.render(scale);
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scaleFactor, Entity entity) {
        for (int i = 0; i < bones.length; i++) {
            rot[i][0] = rot[i][1] = rot[i][2] = 0; pos[i][0] = pos[i][1] = pos[i][2] = 0; scl[i][0] = scl[i][1] = scl[i][2] = 1;
        }
        float partial = ageInTicks - entity.ticksExisted;
        apply(IDLE, (ageInTicks / 20F) % 2.4F, 1F, true);
        float move = Math.min(1F, limbSwingAmount * 2F);
        // one walk cycle per vanilla leg-swing period (2*PI / 0.6662 of limbSwing)
        if (move > 0.01F) apply(WALK, (limbSwing * 0.6662F / (2F * (float) Math.PI)) % 1.0F, move, true);
        if (entity instanceof EntityGraveDigger) {
            EntityGraveDigger a = (EntityGraveDigger) entity;
            float burrow = clock(entity, 0, a.burrowTick(), ageInTicks), attack = clock(entity, 1, a.attackTick(), ageInTicks);
            if (burrow >= 0) apply(BURROW, Math.min(3.2F, burrow), 1F);
            if (attack >= 0) apply(ATTACK, Math.min(1.0F, attack), 1F);
        }
        for (int i = 0; i < bones.length; i++) {
            ModelRenderer b = bones[i];
            b.rotateAngleX = rot[i][0] * DEG;
            b.rotateAngleY = rot[i][1] * DEG;
            b.rotateAngleZ = rot[i][2] * DEG;
            b.rotationPointX = basePoint[i][0] + pos[i][0];
            b.rotationPointY = basePoint[i][1] - pos[i][1];
            b.rotationPointZ = basePoint[i][2] + pos[i][2];
        }
        // the head follows where the mob looks
        head.rotateAngleY += netHeadYaw * DEG * 0.6F;
        head.rotateAngleX += headPitch * DEG * 0.6F;
    }

    private static final float DEG = (float) Math.PI / 180F;

    private void apply(float[][][][] anim, float t, float weight) { apply(anim, t, weight, false); }

    private void apply(float[][][][] anim, float t, float weight, boolean loop) {
        for (int b = 0; b < anim.length; b++) {
            float[][][] chans = anim[b];
            if (chans == null) continue;
            float[] target;
            for (int c = 0; c < 3; c++) {
                if (chans[c] == null) continue;
                float[] v = sample(chans[c], t, loop);
                target = c == 0 ? rot[b] : c == 1 ? pos[b] : scl[b];
                for (int k = 0; k < 3; k++) target[k] += (v[k] - target[k]) * weight;
            }
        }
    }

    /** keys: {time, x, y, z, linear(1)/catmullrom(0)}. A looping clip is read as a ring, so that its seam is as smooth as the rest. */
    private static float[] sample(float[][] k, float t, boolean loop) {
        int n = k.length;
        float period = k[n - 1][0] - k[0][0];
        boolean ring = loop && n > 2 && period > 0;
        if (ring) t = k[0][0] + ((t - k[0][0]) % period + period) % period;
        if (t <= k[0][0]) return new float[] {k[0][1], k[0][2], k[0][3]};
        if (t >= k[n - 1][0]) return new float[] {k[n - 1][1], k[n - 1][2], k[n - 1][3]};
        int i = 0;
        while (i < n - 2 && t > k[i + 1][0]) i++;
        float[] a = k[i], b = k[i + 1];
        float dt = b[0] - a[0], s = (t - a[0]) / dt;
        float[] r = new float[3];
        if (a[4] > 0.5F && b[4] > 0.5F) {
            for (int c = 1; c <= 3; c++) r[c - 1] = a[c] + (b[c] - a[c]) * s;
            return r;
        }
        // the neighbours, with their times: the speed through a key follows the time between its neighbours, not their count
        float[] p0 = a, p3 = b;
        float t0 = a[0], t3 = b[0];
        if (i > 0) { p0 = k[i - 1]; t0 = p0[0]; } else if (ring) { p0 = k[n - 2]; t0 = p0[0] - period; }
        if (i < n - 2) { p3 = k[i + 2]; t3 = p3[0]; } else if (ring) { p3 = k[1]; t3 = p3[0] + period; }
        float s2 = s * s, s3 = s2 * s;
        for (int c = 1; c <= 3; c++) {
            float m1 = (b[c] - p0[c]) / (b[0] - t0), m2 = (p3[c] - a[c]) / (t3 - a[0]);
            r[c - 1] = (2 * s3 - 3 * s2 + 1) * a[c] + (s3 - 2 * s2 + s) * dt * m1 + (-2 * s3 + 3 * s2) * b[c] + (s3 - s2) * dt * m2;
        }
        return r;
    }

    private final java.util.Map<Entity, float[]> clocks = new java.util.WeakHashMap<>();

    /**
     * Seconds into an action, or -1 when it is not playing. The server's tick count reaches the client in uneven bursts, so
     * the clock runs on the client's own age from the first tick seen, and only drifts gently towards the server's.
     */
    private float clock(Entity entity, int slot, int serverTick, float age) {
        float[] c = clocks.computeIfAbsent(entity, e -> new float[] {Float.NaN, Float.NaN, Float.NaN, Float.NaN});
        if (serverTick < 0) { c[slot] = Float.NaN; return -1F; }
        if (Float.isNaN(c[slot])) c[slot] = age - serverTick;
        else if (Math.abs(age - c[slot] - serverTick) > 6F) c[slot] = age - serverTick;
        else c[slot] += (age - serverTick - c[slot]) * 0.03F;
        return Math.max(0F, age - c[slot]) / 20F;
    }

    // ---- keyframes (degrees / pixels), bone order: body, chest, head, jaw, hat, right_arm, right_forearm, shovel, left_arm, left_forearm, coffin, lid, right_leg, left_leg ----
    private static final float[][][][] IDLE = {
        {null, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.2F, 0.0F, -0.4F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.2F, 3.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // chest
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.6F, 2.0F, 5.0F, 4.0F, 0.0F}, {1.8F, 2.0F, -5.0F, -3.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // head
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.2F, 6.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // jaw
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.2F, -2.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hat
        {{{0.0F, -8.0F, 0.0F, 0.0F, 0.0F}, {1.2F, -10.0F, 0.0F, 2.0F, 0.0F}, {2.4F, -8.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_arm
        null, // right_forearm
        {{{0.0F, 8.0F, 0.0F, 0.0F, 0.0F}, {1.2F, 10.0F, 0.0F, -2.0F, 0.0F}, {2.4F, 8.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // shovel
        {{{0.0F, 0.0F, 0.0F, -5.0F, 0.0F}, {1.2F, -7.0F, 0.0F, -7.0F, 0.0F}, {2.4F, 0.0F, 0.0F, -5.0F, 0.0F}}, null, null}, // left_arm
        {{{0.0F, -15.0F, 0.0F, 0.0F, 0.0F}, {1.2F, -22.0F, 0.0F, 0.0F, 0.0F}, {2.4F, -15.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_forearm
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.2F, 0.0F, 0.0F, 1.5F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // coffin
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.4F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.6F, 0.0F, 16.0F, 0.0F, 0.0F}, {1.9F, 0.0F, 14.0F, 0.0F, 0.0F}, {2.05F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // lid
        null, // right_leg
        null, // left_leg
    };
    private static final float[][][][] WALK = {
        {{{0.0F, 0.0F, -5.0F, 3.0F, 0.0F}, {0.5F, 0.0F, 5.0F, -3.0F, 0.0F}, {1.0F, 0.0F, -5.0F, 3.0F, 0.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.25F, 0.0F, 0.8F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.75F, 0.0F, 0.8F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 6.0F, 0.0F, 0.0F, 0.0F}, {0.25F, 8.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 6.0F, 0.0F, 0.0F, 0.0F}, {0.75F, 8.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 6.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // chest
        {{{0.0F, -6.0F, 4.0F, -3.0F, 0.0F}, {0.5F, -6.0F, -4.0F, 3.0F, 0.0F}, {1.0F, -6.0F, 4.0F, -3.0F, 0.0F}}, null, null}, // head
        {{{0.0F, 4.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 8.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 4.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // jaw
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.25F, -3.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.75F, -3.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hat
        {{{0.0F, 5.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -18.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 5.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_arm
        null, // right_forearm
        {{{0.0F, -4.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 16.0F, 0.0F, 0.0F, 0.0F}, {1.0F, -4.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // shovel
        {{{0.0F, -28.0F, 0.0F, -5.0F, 0.0F}, {0.5F, 24.0F, 0.0F, -5.0F, 0.0F}, {1.0F, -28.0F, 0.0F, -5.0F, 0.0F}}, null, null}, // left_arm
        {{{0.0F, -25.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -10.0F, 0.0F, 0.0F, 0.0F}, {1.0F, -25.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_forearm
        {{{0.0F, 2.0F, 0.0F, 3.0F, 0.0F}, {0.5F, 2.0F, 0.0F, -3.0F, 0.0F}, {1.0F, 2.0F, 0.0F, 3.0F, 0.0F}}, null, null}, // coffin
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.25F, 0.0F, 5.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.75F, 0.0F, 4.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // lid
        {{{0.0F, -25.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 25.0F, 0.0F, 0.0F, 0.0F}, {1.0F, -25.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_leg
        {{{0.0F, 25.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -25.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 25.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_leg
    };
    private static final float[][][][] ATTACK = {
        {null, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, 0.0F, 1.0F, 0.0F, 0.0F}, {0.5F, 0.0F, -0.8F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -14.0F, -12.0F, 0.0F, 0.0F}, {0.5F, 24.0F, 6.0F, 0.0F, 0.0F}, {0.7F, 20.0F, 4.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // chest
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -16.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 8.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // head
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, 12.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 28.0F, 0.0F, 0.0F, 0.0F}, {0.75F, 26.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // jaw
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -10.0F, 0.0F, 0.0F, 0.0F}, {0.55F, 6.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hat
        {{{0.0F, -8.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -165.0F, 0.0F, -8.0F, 0.0F}, {0.5F, -45.0F, 0.0F, 0.0F, 1.0F}, {0.75F, -40.0F, 0.0F, 0.0F, 0.0F}, {1.0F, -8.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_arm
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -30.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_forearm
        {{{0.0F, 8.0F, 0.0F, 0.0F, 0.0F}, {0.35F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -25.0F, 0.0F, 0.0F, 0.0F}, {0.75F, -22.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 8.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // shovel
        {{{0.0F, 0.0F, 0.0F, -5.0F, 0.0F}, {0.35F, -70.0F, 0.0F, -25.0F, 0.0F}, {0.5F, 10.0F, 0.0F, -15.0F, 0.0F}, {1.0F, 0.0F, 0.0F, -5.0F, 0.0F}}, null, null}, // left_arm
        {{{0.0F, -15.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -40.0F, 0.0F, 0.0F, 0.0F}, {1.0F, -15.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_forearm
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -6.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.7F, -3.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // coffin
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.45F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.55F, 0.0F, 24.0F, 0.0F, 0.0F}, {0.75F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // lid
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -14.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_leg
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.35F, -10.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 12.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_leg
    };
    private static final float[][][][] BURROW = {
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.9F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.1F, 0.0F, 0.0F, 6.0F, 0.0F}, {1.3F, 0.0F, 0.0F, -6.0F, 0.0F}, {1.55F, 0.0F, 0.0F, 0.0F, 0.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.5F, 0.0F, 0.0F}, {0.7F, 0.0F, -1.0F, 0.0F, 0.0F}, {1.0F, 0.0F, -6.0F, 0.0F, 0.0F}, {1.3F, 0.0F, -18.0F, 0.0F, 0.0F}, {1.55F, 0.0F, -32.0F, 0.0F, 1.0F}, {2.1F, 0.0F, -32.0F, 0.0F, 1.0F}, {2.3F, 0.0F, -14.0F, 0.0F, 0.0F}, {2.45F, 0.0F, 4.0F, 0.0F, 0.0F}, {2.7F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.85F, 0.0F, -0.8F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -10.0F, 0.0F, 0.0F, 0.0F}, {0.7F, 32.0F, 0.0F, 0.0F, 0.0F}, {1.55F, 30.0F, 0.0F, 0.0F, 0.0F}, {2.1F, 30.0F, 0.0F, 0.0F, 0.0F}, {2.45F, -16.0F, 0.0F, 0.0F, 0.0F}, {2.7F, -8.0F, 0.0F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // chest
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -10.0F, 0.0F, 0.0F, 0.0F}, {0.7F, 10.0F, 0.0F, 0.0F, 0.0F}, {2.1F, 10.0F, 0.0F, 0.0F, 0.0F}, {2.45F, -26.0F, 0.0F, 0.0F, 0.0F}, {2.9F, -20.0F, 0.0F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // head
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 16.0F, 0.0F, 0.0F, 0.0F}, {0.7F, 4.0F, 0.0F, 0.0F, 0.0F}, {2.1F, 4.0F, 0.0F, 0.0F, 0.0F}, {2.45F, 36.0F, 0.0F, 0.0F, 0.0F}, {2.9F, 30.0F, 0.0F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // jaw
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.3F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.45F, -18.0F, 0.0F, 6.0F, 0.0F}, {2.75F, 6.0F, 0.0F, -3.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hat
        {{{0.0F, -8.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -150.0F, 0.0F, 0.0F, 0.0F}, {0.7F, -25.0F, 0.0F, 0.0F, 1.0F}, {0.95F, -60.0F, 0.0F, 0.0F, 0.0F}, {1.15F, -20.0F, 0.0F, 0.0F, 0.0F}, {1.35F, -60.0F, 0.0F, 0.0F, 0.0F}, {1.55F, -30.0F, 0.0F, 0.0F, 0.0F}, {2.1F, -30.0F, 0.0F, 0.0F, 0.0F}, {2.45F, -170.0F, 0.0F, -15.0F, 0.0F}, {2.9F, -150.0F, 0.0F, -10.0F, 0.0F}, {3.2F, -8.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_arm
        null, // right_forearm
        {{{0.0F, 8.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.7F, -10.0F, 0.0F, 0.0F, 0.0F}, {2.1F, -10.0F, 0.0F, 0.0F, 0.0F}, {2.45F, 0.0F, 0.0F, 0.0F, 0.0F}, {3.2F, 8.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // shovel
        {{{0.0F, 0.0F, 0.0F, -5.0F, 0.0F}, {0.5F, -40.0F, 0.0F, -20.0F, 0.0F}, {0.8F, -100.0F, 0.0F, -10.0F, 0.0F}, {1.0F, -40.0F, 0.0F, -10.0F, 0.0F}, {1.2F, -100.0F, 0.0F, -10.0F, 0.0F}, {1.4F, -40.0F, 0.0F, -10.0F, 0.0F}, {1.55F, -80.0F, 0.0F, -10.0F, 0.0F}, {2.1F, -80.0F, 0.0F, -10.0F, 0.0F}, {2.45F, -170.0F, 0.0F, 15.0F, 0.0F}, {2.9F, -150.0F, 0.0F, 10.0F, 0.0F}, {3.2F, 0.0F, 0.0F, -5.0F, 0.0F}}, null, null}, // left_arm
        {{{0.0F, -15.0F, 0.0F, 0.0F, 0.0F}, {0.8F, -30.0F, 0.0F, 0.0F, 0.0F}, {2.45F, -5.0F, 0.0F, 0.0F, 0.0F}, {3.2F, -15.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_forearm
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.7F, -8.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 4.0F, 0.0F, 4.0F, 0.0F}, {1.3F, -4.0F, 0.0F, -4.0F, 0.0F}, {1.55F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.45F, 12.0F, 0.0F, 0.0F, 0.0F}, {2.7F, -5.0F, 0.0F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // coffin
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.3F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.45F, 0.0F, 40.0F, 0.0F, 0.0F}, {2.75F, 0.0F, 30.0F, 0.0F, 0.0F}, {2.95F, 0.0F, 0.0F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // lid
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.1F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.45F, -20.0F, 0.0F, 8.0F, 0.0F}, {2.7F, 0.0F, 0.0F, 0.0F, 0.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.5F, 0.0F, 0.0F}, {0.7F, 0.0F, -1.0F, 0.0F, 0.0F}, {1.0F, 0.0F, -6.0F, 0.0F, 0.0F}, {1.3F, 0.0F, -18.0F, 0.0F, 0.0F}, {1.55F, 0.0F, -32.0F, 0.0F, 1.0F}, {2.1F, 0.0F, -32.0F, 0.0F, 1.0F}, {2.3F, 0.0F, -14.0F, 0.0F, 0.0F}, {2.45F, 0.0F, 4.0F, 0.0F, 0.0F}, {2.7F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.85F, 0.0F, -0.8F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // right_leg
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.1F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.45F, 20.0F, 0.0F, -8.0F, 0.0F}, {2.7F, 0.0F, 0.0F, 0.0F, 0.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.5F, 0.0F, 0.0F}, {0.7F, 0.0F, -1.0F, 0.0F, 0.0F}, {1.0F, 0.0F, -6.0F, 0.0F, 0.0F}, {1.3F, 0.0F, -18.0F, 0.0F, 0.0F}, {1.55F, 0.0F, -32.0F, 0.0F, 1.0F}, {2.1F, 0.0F, -32.0F, 0.0F, 1.0F}, {2.3F, 0.0F, -14.0F, 0.0F, 0.0F}, {2.45F, 0.0F, 4.0F, 0.0F, 0.0F}, {2.7F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.85F, 0.0F, -0.8F, 0.0F, 0.0F}, {3.2F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // left_leg
    };
}
