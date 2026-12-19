package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import studio.osx2.necrocraft.EntityCryptLanternkeeper;

/**
 * Crypt Lanternkeeper (Фонарщик Склепов) - Forge 1.12.2, texture 64x64.
 * Generated from crypt_lanternkeeper.bbmodel. Animations are the same keyframes as in Blockbench
 * (idle, float, attack, soul_harvest), sampled with Catmull-Rom like Blockbench does.
 * Generator and Blockbench source: models/blockbench/crypt_lanternkeeper.bbmodel, docs/art/crypt_lanternkeeper/.
 */
public final class ModelCryptLanternkeeper extends ModelBase {
    public final ModelRenderer body;
    public final ModelRenderer hem;
    public final ModelRenderer chest;
    public final ModelRenderer head;
    public final ModelRenderer jaw;
    public final ModelRenderer rightArm;
    public final ModelRenderer rightHand;
    public final ModelRenderer chain;
    public final ModelRenderer lantern;
    public final ModelRenderer leftArm;
    public final ModelRenderer leftHand;
    public final ModelRenderer cape;
    public final ModelRenderer wisps;
    private final ModelRenderer[] bones;
    private final float[][] basePoint;
    private final float[][] rot = new float[13][3], pos = new float[13][3], scl = new float[13][3];

    public ModelCryptLanternkeeper() {
        textureWidth = 64;
        textureHeight = 64;
        body = new ModelRenderer(this);
        body.setRotationPoint(0.0F, 12.0F, 0.0F);
        body.cubeList.add(new ModelBox(body, 0, 16, -4.0F, 0.0F, -3.0F, 8, 10, 6, 0.0F, false)); // robe

        hem = new ModelRenderer(this);
        hem.setRotationPoint(0.0F, 9.0F, 0.0F);
        body.addChild(hem);
        hem.cubeList.add(new ModelBox(hem, 28, 16, -4.5F, 0.0F, -3.5F, 9, 3, 7, 0.0F, false)); // hem

        chest = new ModelRenderer(this);
        chest.setRotationPoint(0.0F, 0.0F, 0.0F);
        body.addChild(chest);
        chest.cubeList.add(new ModelBox(chest, 32, 0, -4.0F, -9.0F, -2.5F, 8, 9, 5, 0.0F, false)); // torso
        chest.cubeList.add(new ModelBox(chest, 0, 32, -5.0F, -10.0F, -3.0F, 10, 3, 6, 0.0F, false)); // mantle

        head = new ModelRenderer(this);
        head.setRotationPoint(0.0F, -9.0F, 0.0F);
        chest.addChild(head);
        head.cubeList.add(new ModelBox(head, 0, 0, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F, false)); // hood
        head.cubeList.add(new ModelBox(head, 0, 42, -2.0F, -6.0F, 4.0F, 4, 2, 3, 0.0F, false)); // hood_tip

        jaw = new ModelRenderer(this);
        jaw.setRotationPoint(0.0F, -0.5F, -2.5F);
        head.addChild(jaw);
        jaw.cubeList.add(new ModelBox(jaw, 14, 42, -2.0F, 0.0F, -2.0F, 4, 2, 2, 0.0F, false)); // jaw

        rightArm = new ModelRenderer(this);
        rightArm.setRotationPoint(-5.5F, -8.0F, 0.0F);
        chest.addChild(rightArm);
        rightArm.cubeList.add(new ModelBox(rightArm, 32, 32, -1.5F, -1.0F, -1.5F, 3, 8, 3, 0.0F, false)); // right_sleeve

        rightHand = new ModelRenderer(this);
        rightHand.setRotationPoint(0.0F, 7.0F, 0.0F);
        rightArm.addChild(rightHand);
        rightHand.cubeList.add(new ModelBox(rightHand, 32, 43, -1.0F, 0.0F, -1.0F, 2, 3, 2, 0.0F, false)); // right_hand

        chain = new ModelRenderer(this);
        chain.setRotationPoint(0.0F, 2.5F, 0.0F);
        rightHand.addChild(chain);
        chain.cubeList.add(new ModelBox(chain, 48, 43, -0.5F, 0.0F, -0.5F, 1, 3, 1, 0.0F, false)); // chain

        lantern = new ModelRenderer(this);
        lantern.setRotationPoint(0.0F, 3.0F, 0.0F);
        chain.addChild(lantern);
        lantern.cubeList.add(new ModelBox(lantern, 16, 48, -1.5F, 0.0F, -1.5F, 3, 1, 3, 0.0F, false)); // lantern_cap
        lantern.cubeList.add(new ModelBox(lantern, 0, 48, -2.0F, 1.0F, -2.0F, 4, 5, 4, 0.0F, false)); // lantern
        lantern.cubeList.add(new ModelBox(lantern, 16, 48, -1.5F, 6.0F, -1.5F, 3, 1, 3, 0.0F, false)); // lantern_base

        leftArm = new ModelRenderer(this);
        leftArm.setRotationPoint(5.5F, -8.0F, 0.0F);
        chest.addChild(leftArm);
        leftArm.cubeList.add(new ModelBox(leftArm, 44, 32, -1.5F, -1.0F, -1.5F, 3, 8, 3, 0.0F, false)); // left_sleeve

        leftHand = new ModelRenderer(this);
        leftHand.setRotationPoint(0.0F, 7.0F, 0.0F);
        leftArm.addChild(leftHand);
        leftHand.cubeList.add(new ModelBox(leftHand, 40, 43, -1.0F, 0.0F, -1.0F, 2, 3, 2, 0.0F, false)); // left_hand

        cape = new ModelRenderer(this);
        cape.setRotationPoint(0.0F, -8.0F, 3.5F);
        chest.addChild(cape);
        cape.cubeList.add(new ModelBox(cape, 36, 48, -4.5F, 0.0F, -0.5F, 9, 15, 1, 0.0F, false)); // cape

        wisps = new ModelRenderer(this);
        wisps.setRotationPoint(0.0F, 10.0F, 0.0F);
        wisps.cubeList.add(new ModelBox(wisps, 28, 48, -11.0F, -2.0F, -1.0F, 2, 2, 2, 0.0F, false)); // wisp_a
        wisps.cubeList.add(new ModelBox(wisps, 28, 48, 3.5F, -4.0F, 7.66F, 2, 2, 2, 0.0F, false)); // wisp_b
        wisps.cubeList.add(new ModelBox(wisps, 28, 48, 3.5F, -6.0F, -9.66F, 2, 2, 2, 0.0F, false)); // wisp_c

        bones = new ModelRenderer[] {body, hem, chest, head, jaw, rightArm, rightHand, chain, lantern, leftArm, leftHand, cape, wisps};
        basePoint = new float[bones.length][];
        for (int i = 0; i < bones.length; i++)
            basePoint[i] = new float[] {bones[i].rotationPointX, bones[i].rotationPointY, bones[i].rotationPointZ};
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
        body.render(scale);
        int w = 12;
        GlStateManager.pushMatrix();
        GlStateManager.translate(wisps.rotationPointX * scale, wisps.rotationPointY * scale, wisps.rotationPointZ * scale);
        GlStateManager.scale(scl[w][0], scl[w][1], scl[w][2]);
        GlStateManager.translate(-wisps.rotationPointX * scale, -wisps.rotationPointY * scale, -wisps.rotationPointZ * scale);
        wisps.render(scale);
        GlStateManager.popMatrix();
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scaleFactor, Entity entity) {
        for (int i = 0; i < bones.length; i++) {
            rot[i][0] = rot[i][1] = rot[i][2] = 0; pos[i][0] = pos[i][1] = pos[i][2] = 0; scl[i][0] = scl[i][1] = scl[i][2] = 1;
        }
        float partial = ageInTicks - entity.ticksExisted;
        apply(IDLE, (ageInTicks / 20F) % 2.0F, 1F, true);
        // the walk is faded in and out, not switched by the raw limb speed, which flickers when the mob stops and goes
        float move = smoothMove(entity, ageInTicks, Math.min(1F, limbSwingAmount * 2F));
        if (move > 0.01F) apply(FLOAT, (ageInTicks / 20F) % 1.0F, move, true);
        if (entity instanceof EntityCryptLanternkeeper) {
            EntityCryptLanternkeeper k = (EntityCryptLanternkeeper) entity;
            float harvest = clock(entity, 0, k.harvestTick(), ageInTicks), attack = clock(entity, 1, k.attackTick(), ageInTicks);
            if (harvest >= 0) apply(HARVEST, Math.min(2.4F, harvest), 1F);
            if (attack >= 0) apply(ATTACK, Math.min(0.8F, attack), 1F);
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

    private final java.util.Map<Entity, float[]> moves = new java.util.WeakHashMap<>();

    /** Follows the wanted value by a fifth of a second at a time; {age, value} per mob. */
    private float smoothMove(Entity entity, float age, float wanted) {
        float[] m = moves.computeIfAbsent(entity, e -> new float[] {age, wanted});
        float dt = Math.max(0F, Math.min(5F, age - m[0]));
        m[0] = age;
        float k = 1F - (float) Math.pow(0.82, dt);
        m[1] += (wanted - m[1]) * k;
        return m[1] < 0.02F ? 0F : m[1];
    }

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

    // ---- keyframes (degrees / pixels), bone order: body, hem, chest, head, jaw, right_arm, right_hand, chain, lantern, left_arm, left_hand, cape, wisps ----
    private static final float[][][][] IDLE = {
        {null, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 1.0F, 0.0F, 0.0F}, {2.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 5.0F, 0.0F, 0.0F, 0.0F}, {2.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hem
        null, // chest
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 2.0F, 6.0F, 0.0F, 0.0F}, {1.5F, 2.0F, -6.0F, 0.0F, 0.0F}, {2.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // head
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 6.0F, 0.0F, 0.0F, 0.0F}, {2.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // jaw
        {{{0.0F, -15.0F, 0.0F, 5.0F, 0.0F}, {1.0F, -19.0F, 0.0F, 6.0F, 0.0F}, {2.0F, -15.0F, 0.0F, 5.0F, 0.0F}}, null, null}, // right_arm
        null, // right_hand
        {{{0.0F, 15.0F, 0.0F, 6.0F, 0.0F}, {1.0F, 19.0F, 0.0F, -7.0F, 0.0F}, {2.0F, 15.0F, 0.0F, 6.0F, 0.0F}}, null, null}, // chain
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.0F, -4.0F, 0.0F}, {1.5F, 0.0F, 0.0F, 4.0F, 0.0F}, {2.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // lantern
        {{{0.0F, -10.0F, 0.0F, -6.0F, 0.0F}, {1.0F, -6.0F, 0.0F, -9.0F, 0.0F}, {2.0F, -10.0F, 0.0F, -6.0F, 0.0F}}, null, null}, // left_arm
        {{{0.0F, -10.0F, 0.0F, 0.0F, 0.0F}, {2.0F, -10.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_hand
        {{{0.0F, 4.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 9.0F, 0.0F, 0.0F, 0.0F}, {2.0F, 4.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // cape
        {{{0.0F, 0.0F, 0.0F, 0.0F, 1.0F}, {2.0F, 0.0F, -360.0F, 0.0F, 1.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 1.5F, 0.0F, 0.0F}, {2.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // wisps
    };
    private static final float[][][][] FLOAT = {
        {{{0.0F, 12.0F, 0.0F, -3.0F, 0.0F}, {0.5F, 12.0F, 0.0F, 3.0F, 0.0F}, {1.0F, 12.0F, 0.0F, -3.0F, 0.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 1.2F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 25.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 33.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 25.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hem
        null, // chest
        {{{0.0F, -10.0F, 0.0F, 3.0F, 0.0F}, {0.5F, -10.0F, 0.0F, -3.0F, 0.0F}, {1.0F, -10.0F, 0.0F, 3.0F, 0.0F}}, null, null}, // head
        null, // jaw
        {{{0.0F, 10.0F, 0.0F, 8.0F, 0.0F}, {0.5F, -5.0F, 0.0F, 8.0F, 0.0F}, {1.0F, 10.0F, 0.0F, 8.0F, 0.0F}}, null, null}, // right_arm
        null, // right_hand
        {{{0.0F, -12.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -4.0F, 0.0F, 0.0F, 0.0F}, {1.0F, -12.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // chain
        null, // lantern
        {{{0.0F, -5.0F, 0.0F, -8.0F, 0.0F}, {0.5F, 10.0F, 0.0F, -8.0F, 0.0F}, {1.0F, -5.0F, 0.0F, -8.0F, 0.0F}}, null, null}, // left_arm
        {{{0.0F, -10.0F, 0.0F, 0.0F, 0.0F}, {1.0F, -10.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_hand
        {{{0.0F, 32.0F, 0.0F, 0.0F, 0.0F}, {0.25F, 40.0F, 0.0F, 3.0F, 0.0F}, {0.5F, 34.0F, 0.0F, 0.0F, 0.0F}, {0.75F, 42.0F, 0.0F, -3.0F, 0.0F}, {1.0F, 32.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // cape
        {{{0.0F, 0.0F, 0.0F, 0.0F, 1.0F}, {1.0F, 0.0F, -360.0F, 0.0F, 1.0F}}, null, null}, // wisps
    };
    private static final float[][][][] ATTACK = {
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.3F, -12.0F, -15.0F, 0.0F, 0.0F}, {0.45F, 18.0F, 10.0F, 0.0F, 0.0F}, {0.8F, 0.0F, 0.0F, 0.0F, 0.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.3F, 0.0F, 2.0F, 0.0F, 0.0F}, {0.45F, 0.0F, -0.5F, 0.0F, 0.0F}, {0.8F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.3F, -8.0F, 0.0F, 0.0F, 0.0F}, {0.45F, 15.0F, 0.0F, 0.0F, 0.0F}, {0.8F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hem
        null, // chest
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.3F, -8.0F, 0.0F, 0.0F, 0.0F}, {0.45F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.8F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // head
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.3F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.45F, 30.0F, 0.0F, 0.0F, 0.0F}, {0.65F, 30.0F, 0.0F, 0.0F, 0.0F}, {0.8F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // jaw
        {{{0.0F, -15.0F, 0.0F, 5.0F, 0.0F}, {0.3F, -165.0F, 0.0F, 10.0F, 0.0F}, {0.45F, -40.0F, 0.0F, 0.0F, 1.0F}, {0.8F, -15.0F, 0.0F, 5.0F, 0.0F}}, null, null}, // right_arm
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.3F, -20.0F, 0.0F, 0.0F, 0.0F}, {0.45F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.8F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // right_hand
        {{{0.0F, 15.0F, 0.0F, 0.0F, 0.0F}, {0.3F, 60.0F, 0.0F, 0.0F, 0.0F}, {0.45F, -60.0F, 0.0F, 0.0F, 0.0F}, {0.6F, 10.0F, 0.0F, 0.0F, 0.0F}, {0.8F, 15.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // chain
        null, // lantern
        {{{0.0F, -10.0F, 0.0F, -6.0F, 0.0F}, {0.3F, -40.0F, 0.0F, -30.0F, 0.0F}, {0.45F, 10.0F, 0.0F, -15.0F, 0.0F}, {0.8F, -10.0F, 0.0F, -6.0F, 0.0F}}, null, null}, // left_arm
        null, // left_hand
        {{{0.0F, 4.0F, 0.0F, 0.0F, 0.0F}, {0.3F, -2.0F, 0.0F, 0.0F, 0.0F}, {0.45F, 25.0F, 0.0F, 0.0F, 0.0F}, {0.8F, 4.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // cape
        {{{0.0F, 0.0F, 0.0F, 0.0F, 1.0F}, {0.8F, 0.0F, -150.0F, 0.0F, 1.0F}}, null, null}, // wisps
    };
    private static final float[][][][] HARVEST = {
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -8.0F, 0.0F, 0.0F, 0.0F}, {2.0F, -8.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 3.0F, 0.0F, 0.0F}, {2.0F, 0.0F, 4.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null}, // body
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.6F, 6.0F, 0.0F, 4.0F, 0.0F}, {0.9F, -4.0F, 0.0F, -4.0F, 0.0F}, {1.2F, 6.0F, 0.0F, 4.0F, 0.0F}, {1.5F, -4.0F, 0.0F, -4.0F, 0.0F}, {1.8F, 6.0F, 0.0F, 4.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // hem
        null, // chest
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -25.0F, 0.0F, 0.0F, 0.0F}, {2.0F, -25.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // head
        {{{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 35.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 25.0F, 0.0F, 0.0F, 0.0F}, {1.5F, 35.0F, 0.0F, 0.0F, 0.0F}, {2.0F, 30.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // jaw
        {{{0.0F, -15.0F, 0.0F, 5.0F, 0.0F}, {0.5F, -175.0F, 0.0F, 8.0F, 0.0F}, {2.0F, -175.0F, 0.0F, 8.0F, 0.0F}, {2.4F, -15.0F, 0.0F, 5.0F, 0.0F}}, null, null}, // right_arm
        null, // right_hand
        {{{0.0F, 15.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 0.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F, 5.0F, 0.0F}, {1.5F, 0.0F, 0.0F, -5.0F, 0.0F}, {2.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 15.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // chain
        {{{0.0F, 0.0F, 0.0F, 0.0F, 1.0F}, {0.5F, 0.0F, 0.0F, 0.0F, 1.0F}, {2.0F, 0.0F, 360.0F, 0.0F, 1.0F}, {2.4F, 0.0F, 360.0F, 0.0F, 1.0F}}, null, null}, // lantern
        {{{0.0F, -10.0F, 0.0F, -6.0F, 0.0F}, {0.5F, -90.0F, 0.0F, -20.0F, 0.0F}, {2.0F, -95.0F, 0.0F, -25.0F, 0.0F}, {2.4F, -10.0F, 0.0F, -6.0F, 0.0F}}, null, null}, // left_arm
        {{{0.0F, -10.0F, 0.0F, 0.0F, 0.0F}, {0.5F, -30.0F, 0.0F, 0.0F, 0.0F}, {2.0F, -30.0F, 0.0F, 0.0F, 0.0F}, {2.4F, -10.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // left_hand
        {{{0.0F, 4.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 25.0F, 0.0F, 0.0F, 0.0F}, {0.8F, 35.0F, 0.0F, 4.0F, 0.0F}, {1.1F, 22.0F, 0.0F, -4.0F, 0.0F}, {1.4F, 36.0F, 0.0F, 4.0F, 0.0F}, {1.7F, 22.0F, 0.0F, -4.0F, 0.0F}, {2.0F, 30.0F, 0.0F, 0.0F, 0.0F}, {2.4F, 4.0F, 0.0F, 0.0F, 0.0F}}, null, null}, // cape
        {{{0.0F, 0.0F, 0.0F, 0.0F, 1.0F}, {2.0F, 0.0F, -900.0F, 0.0F, 1.0F}, {2.4F, 0.0F, -1080.0F, 0.0F, 1.0F}}, {{0.0F, 0.0F, 0.0F, 0.0F, 0.0F}, {0.5F, 0.0F, 4.0F, 0.0F, 0.0F}, {2.0F, 0.0F, 12.0F, 0.0F, 0.0F}, {2.4F, 0.0F, 0.0F, 0.0F, 0.0F}}, {{0.0F, 1.0F, 1.0F, 1.0F, 0.0F}, {0.5F, 1.3F, 1.3F, 1.3F, 0.0F}, {2.0F, 0.3F, 0.3F, 0.3F, 0.0F}, {2.4F, 1.0F, 1.0F, 1.0F, 0.0F}}}, // wisps
    };
}
