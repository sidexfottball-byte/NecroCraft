package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntitySpiderQueen;
import studio.osx2.necrocraft.QueenPose;
import studio.osx2.necrocraft.QueenVariant;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

final class SpiderQueenModel extends ModelBase {
    static final int COLLAPSE_TICKS = 18;
    private static final int ATLAS_SIZE = 128;

    private final ModelRenderer head, eyes, thorax, abdomen, leftFang, rightFang;
    private final ModelRenderer abdomenGlow;
    private final ModelRenderer saddle;
    private final ModelRenderer[] arms = new ModelRenderer[8];
    private final ModelRenderer[] shins = new ModelRenderer[8];
    private final ModelRenderer[] feet = new ModelRenderer[8];
    private final QueenSilhouette silhouette;
    private final Map<UUID, PoseTransition> transitions = new WeakHashMap<>();
    private final Motion motion = new Motion();

    SpiderQueenModel() {
        textureWidth = textureHeight = ATLAS_SIZE;
        head = new ModelRenderer(this, 0, 0);
        head.addBox(-5, -4, -8, 10, 8, 9);
        eyes = new ModelRenderer(this, 0, 0);
        eyes.addBox(-5, -4, -8, 10, 8, 9, .025F);
        thorax = new ModelRenderer(this, 0, 24);
        thorax.addBox(-6, -5, -6, 12, 9, 12);
        saddle = new ModelRenderer(this, 53, 26);
        saddle.addBox(-4.5F, -6.5F, -3.5F, 9, 2, 7);
        ModelRenderer leftCloth = new ModelRenderer(this, 53, 37);
        leftCloth.addBox(-6.35F, -4.7F, -3, 1, 6, 6);
        ModelRenderer rightCloth = new ModelRenderer(this, 53, 37);
        rightCloth.addBox(5.35F, -4.7F, -3, 1, 6, 6);
        saddle.addChild(leftCloth);
        saddle.addChild(rightCloth);
        abdomen = new ModelRenderer(this, 0, 50);
        abdomen.addBox(-9, -9, 0, 18, 13, 22);
        abdomenGlow = new ModelRenderer(this, 0, 50);
        abdomenGlow.addBox(-9, -9, 0, 18, 13, 22, .025F);
        ModelRenderer ridge = new ModelRenderer(this, 0, 92);
        ridge.addBox(-7, -12, 3, 14, 3, 16);
        abdomen.addChild(ridge);
        ModelRenderer ridgeGlow = new ModelRenderer(this, 0, 92);
        ridgeGlow.addBox(-7, -12, 3, 14, 3, 16, .025F);
        abdomenGlow.addChild(ridgeGlow);
        leftFang = new ModelRenderer(this);
        rightFang = new ModelRenderer(this);
        leftFang.cubeList.add(new FangMesh(leftFang, 1));
        rightFang.cubeList.add(new FangMesh(rightFang, -1));
        leftFang.setRotationPoint(2.6F, 2.35F, -8.4F);
        rightFang.setRotationPoint(-2.6F, 2.35F, -8.4F);
        head.addChild(leftFang);
        head.addChild(rightFang);
        for (int i = 0; i < arms.length; i++) {
            int side = i < 4 ? 1 : -1;
            ModelRenderer upper = arms[i] = new ModelRenderer(this, 82, 0);
            upper.addBox(side > 0 ? 0 : -12, -1.5F, -1.5F, 12, 3, 3);
            ModelRenderer lower = shins[i] = new ModelRenderer(this, 82, 9);
            lower.addBox(side > 0 ? 0 : -13, -1, -1.5F, 13, 2, 3);
            lower.setRotationPoint(side * 11.5F, 0, 0);
            upper.addChild(lower);
            ModelRenderer foot = feet[i] = new ModelRenderer(this, 82, 9);
            if (i % 4 == 0) {
                foot.addBox(side > 0 ? 0 : -5, -1, -1.25F, 5, 2, 2);
                foot.addBox(side > 0 ? 4 : -6, 0, -1, 2, 3, 2);
            } else {
                foot.addBox(side > 0 ? 0 : -4, -1, -1, 4, 2, 2);
            }
            foot.setRotationPoint(side * 12.6F, 0, 0);
            lower.addChild(foot);
        }
        silhouette = new QueenSilhouette(this, head, thorax, abdomen, arms, shins, feet);
    }

    private static final class FangMesh extends ModelBox {
        private static final int SIDES = 8;
        private static final int FANG_U = 92;
        private static final float[] ROWS = {31.02F, 32, 34, 35, 37, 39, 41, 41.98F};
        private final TexturedQuad[] faces;

        FangMesh(ModelRenderer root, int side) {
            super(root, 0, 0, 0, 0, 0, 0, 0, 0, 0);
            boolean mirrored = side < 0;
            // Three armored bands meet the ivory on a shared rim; the last band closes at a single tip.
            PositionTextureVertex[][] rings = {
                    section(side, .18F, -1.15F, -.18F, 1.20F, .80F),
                    section(side, .19F, .10F, -.56F, 1.49F, 1.03F),
                    section(side, .12F, 1.90F, -.72F, 1.31F, 1.05F),
                    section(side, .02F, 2.28F, -.86F, .94F, .83F),
                    section(side, .04F, 3.75F, -1.10F, .99F, .83F),
                    section(side, -.11F, 5.42F, -1.00F, .68F, .64F),
                    section(side, -.43F, 7.05F, -.66F, .33F, .37F)
            };
            PositionTextureVertex tip = vertex(side * -.84F, 8.10F, -.32F);
            faces = new TexturedQuad[rings.length * SIDES + 3];
            int index = 0;
            for (int band = 0; band < rings.length; band++) {
                PositionTextureVertex[] top = rings[band];
                PositionTextureVertex[] bottom = band + 1 < rings.length ? rings[band + 1] : null;
                for (int edge = 0; edge < SIDES; edge++) {
                    int next = (edge + 1) % SIDES;
                    faces[index++] = face(top[next], top[edge],
                            bottom == null ? tip : bottom[edge], bottom == null ? tip : bottom[next],
                            FANG_U + edge * 3, ROWS[band], ROWS[band + 1], mirrored);
                }
            }
            PositionTextureVertex[] cap = rings[0];
            faces[index++] = face(cap[0], cap[1], cap[2], cap[7], FANG_U, ROWS[0], 31.98F, mirrored);
            faces[index++] = face(cap[7], cap[2], cap[3], cap[6], FANG_U, ROWS[0], 31.98F, mirrored);
            faces[index] = face(cap[6], cap[3], cap[4], cap[5], FANG_U, ROWS[0], 31.98F, mirrored);
        }

        private static PositionTextureVertex[] section(int side, float x, float y, float z,
                                                        float radiusX, float radiusZ) {
            x *= side;
            radiusX *= side;
            float bevelX = radiusX * .56F, bevelZ = radiusZ * .54F;
            return new PositionTextureVertex[]{
                    vertex(x - bevelX, y, z - radiusZ), vertex(x + bevelX, y, z - radiusZ),
                    vertex(x + radiusX, y, z - bevelZ), vertex(x + radiusX, y, z + bevelZ),
                    vertex(x + bevelX, y, z + radiusZ), vertex(x - bevelX, y, z + radiusZ),
                    vertex(x - radiusX, y, z + bevelZ), vertex(x - radiusX, y, z - bevelZ)
            };
        }

        private static PositionTextureVertex vertex(float x, float y, float z) {
            return new PositionTextureVertex(x, y, z, 0, 0);
        }

        private static TexturedQuad face(PositionTextureVertex a, PositionTextureVertex b,
                                         PositionTextureVertex c, PositionTextureVertex d,
                                         int u, float v0, float v1, boolean mirrored) {
            float u0 = (u + .02F) / ATLAS_SIZE, u1 = (u + 2.98F) / ATLAS_SIZE;
            boolean pointed = c == d;
            PositionTextureVertex topRight = a.setTexturePosition(u1, v0 / ATLAS_SIZE);
            PositionTextureVertex topLeft = b.setTexturePosition(u0, v0 / ATLAS_SIZE);
            PositionTextureVertex bottomLeft = c.setTexturePosition(pointed ? (u0 + u1) * .5F : u0, v1 / ATLAS_SIZE);
            PositionTextureVertex bottomRight = pointed ? bottomLeft : d.setTexturePosition(u1, v1 / ATLAS_SIZE);
            // Keep the repeated tip at the end so TexturedQuad can calculate the mirrored normal.
            return new TexturedQuad(mirrored
                    ? new PositionTextureVertex[]{topLeft, topRight, bottomRight, bottomLeft}
                    : new PositionTextureVertex[]{topRight, topLeft, bottomLeft, bottomRight});
        }

        @Override public void render(BufferBuilder buffer, float scale) {
            for (TexturedQuad face : faces) face.draw(buffer, scale);
        }
    }

    @Override
    public void render(Entity entity, float stride, float speed, float age, float yaw, float pitch, float scale) {
        renderBody((EntitySpiderQueen) entity, scale);
    }

    @Override
    public void setRotationAngles(float stride, float speed, float age, float yaw, float pitch,
                                  float scale, Entity entity) {
        animate((EntitySpiderQueen) entity, stride, speed, age, yaw, pitch);
    }

    void renderBody(EntitySpiderQueen queen, float scale) {
        abdomen.render(scale);
        thorax.render(scale);
        if (queen.isSummonedQueen()) {
            saddle.setRotationPoint(thorax.rotationPointX, thorax.rotationPointY, thorax.rotationPointZ);
            saddle.rotateAngleX = thorax.rotateAngleX;
            saddle.rotateAngleZ = thorax.rotateAngleZ;
            saddle.render(scale);
        }
        for (ModelRenderer arm : arms) arm.render(scale);
        head.render(scale);
    }

    void eyes(float scale) { renderGlow(head, eyes, scale); }

    void abdomenGlow(float scale) { renderGlow(abdomen, abdomenGlow, scale); }

    void renderSilhouette(QueenVariant variant, float scale, boolean emissive) {
        silhouette.render(variant, scale, emissive);
    }

    void chargingAcid(float scale, float progress, float age) {
        float swell = smooth((progress - .16F) / .84F);
        if (swell <= 0) return;
        GlStateManager.pushMatrix();
        try {
            head.postRender(scale);
            GlStateManager.translate(0, 2.8F * scale, -8.9F * scale);
            GlStateManager.rotate(age * 13, 0, 0, 1);
            QueenAcidRenderer.renderBlob((.025F + .15F * swell) * (1 + .09F * MathHelper.sin(age * 1.4F)), .85F);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void renderGlow(ModelRenderer part, ModelRenderer overlay, float scale) {
        overlay.setRotationPoint(part.rotationPointX, part.rotationPointY, part.rotationPointZ);
        overlay.rotateAngleX = part.rotateAngleX;
        overlay.rotateAngleY = part.rotateAngleY;
        overlay.rotateAngleZ = part.rotateAngleZ;
        overlay.render(scale);
    }

    private void animate(EntitySpiderQueen queen, float stride, float speed, float age, float yaw, float pitch) {
        QueenPose pose = queen.pose();
        int duration = queen.poseDuration();
        int elapsedTicks = (int) queen.poseAge(0);
        int now = (int) queen.world.getTotalWorldTime();
        int started = now - elapsedTicks;
        float partial = age - queen.ticksExisted;
        float elapsed = Math.max(0, elapsedTicks + partial);
        UUID id = queen.getUniqueID();
        PoseTransition transition = transitions.get(id);
        if (transition == null || transition.get() != queen) {
            transition = new PoseTransition(queen, pose, started, duration);
            transitions.put(id, transition);
        } else if (pose != transition.pose || (pose != QueenPose.IDLE && started != transition.started)) {
            // Blend from the outgoing silhouette on this world tick even if the update arrived late.
            float outgoingAge = Math.max(0, (now - transition.started) + partial);
            transition.sample(motion, outgoingAge);
            transition.from.blendFrom(motion, 0);
            transition.pose = pose;
            transition.started = started;
            transition.duration = duration;
            transition.blendStart = elapsed;
            transition.blendTicks = blendTicks(pose, elapsed);
        }
        transition.sample(motion, elapsed);

        float breathing = MathHelper.sin(age * .095F) * .36F;
        float walk = Math.max(motion.walkFloor, Math.min(speed, 1) * motion.walk);
        float collapse = queen.deathTime==0?0:smooth((queen.deathTime + MathHelper.clamp(partial,0,1)) / COLLAPSE_TICKS);
        float gait = stride * (queen.isSummonedQueen() ? .72F : .92F);
        float sway = MathHelper.sin(gait) * walk;
        float bounce = (.5F+.5F*MathHelper.cos(gait*2)) * walk * .75F;
        float body = 15.0F + breathing + motion.crouch - motion.rise - bounce + collapse * 5;
        thorax.setRotationPoint(0, body, 0);
        thorax.rotateAngleX = motion.dip * .45F;
        thorax.rotateAngleZ = sway * .045F + motion.twist * .26F;
        abdomen.setRotationPoint(0, body - 2, 4);
        abdomen.rotateAngleX = -.19F + breathing * .045F + collapse * .35F - motion.dip * .47F + motion.bellyLag;
        abdomen.rotateAngleZ = -sway * .032F - motion.twist * .17F;
        head.setRotationPoint(motion.twist * 3, body + .15F - motion.headLift, -5 - motion.thrust);
        head.rotateAngleY = MathHelper.clamp(yaw * .01745F, -.5F, .5F) + motion.twist;
        head.rotateAngleX = MathHelper.clamp(pitch * .01745F * .55F - motion.reach * .38F + collapse * .4F + motion.dip,
                -.58F, .62F);
        head.rotateAngleZ = sway * .018F + motion.headRoll;
        float spread = .06F + motion.reach * .27F + motion.mandibles * .64F;
        leftFang.rotateAngleZ = -spread;
        rightFang.rotateAngleZ = spread;
        leftFang.rotateAngleX = rightFang.rotateAngleX = motion.fangPitch;
        float voidStance = queen.variant() == QueenVariant.VOID && !queen.isBeingRidden() ? motion.walk : 0;
        for (int i = 0; i < 8; i++) {
            int side = i < 4 ? 1 : -1;
            int leg = i % 4;
            float phase = gait + leg * .38F + (leg % 2 == 0 ? 0 : (float) Math.PI)
                    + (side > 0 ? 0 : (float) Math.PI);
            double cycle = SpiderMotion.cycle(phase);
            float step = (float)SpiderMotion.sweep(cycle,.62) * walk;
            float lift = (float)SpiderMotion.lift(cycle,.62) * walk;
            if (leg < 2) {
                step += motion.brace * (leg == 0 ? .76F : .41F);
                lift += motion.frontDrop - motion.brace * .39F;
            }
            if (leg == 0) {
                step += .72F * motion.scrape;
                lift += .51F * motion.scrape;
            }
            boolean front = leg == 0;
            float sweep = front ? motion.forelegYaw + (i == 0 ? motion.clawYaw : 0) : 0;
            float raise = front ? motion.forelegLift + (i == 0 ? motion.clawLift : 0) : 0;
            float curl = front ? motion.forelegCurl + (i == 0 ? motion.clawCurl : 0) : 0;
            float kneeLift = leg == 0 ? .10F * voidStance : leg == 1 ? .06F * voidStance : 0;
            arms[i].setRotationPoint(side * 5, body, -5 + leg * 3.3F);
            arms[i].rotateAngleY = side * ((1.5F - leg) * .43F + step * .29F
                    + (leg < 2 ? motion.fan : -motion.fan)) + motion.twist + sweep;
            arms[i].rotateAngleZ = side * (-.53F - lift * .32F + motion.rise * .021F
                    - (front ? motion.reach * .5F : 0) + collapse * .2F + motion.plant - raise - kneeLift);
            shins[i].rotateAngleZ = side * (1.65F + motion.crouch * .035F - motion.rise * .027F - lift * .2F
                    + collapse * .7F + motion.fold + (leg < 2 ? motion.brace * .15F : 0) + curl + kneeLift * 2.35F);
            feet[i].rotateAngleZ = side * (.28F + collapse * .35F + lift * .16F
                    + motion.fold * .23F + curl * .35F);
        }
    }

    private static float blendTicks(QueenPose pose, float elapsed) {
        switch (pose) {
            case STONE_EMERGE:
                return 1F;
            case STONE_WAKE:
            case STONE_DIG:
            case STONE_STAGGER:
                return 4F;
            case BITE_STRIKE:
            case SWEEP_STRIKE:
            case CLAW_STRIKE:
            case RUIN_STRIKE:
            case TOSS_STRIKE:
            case SPIT_RECOIL:
            case ACID_RELEASE:
            case LEAP:
            case LAND:
            case SHIELD_RECOIL:
                return 1.5F;
            case GRAB_HOLD:
                return MathHelper.clamp(QueenPose.GRAB_LIFT_TICKS - elapsed, 0, 1.5F);
            case GRAB_THROW:
                return MathHelper.clamp(QueenPose.GRAB_RELEASE_TICK - elapsed, 0, 2);
            case GRAB_CRUSH:
                return MathHelper.clamp(QueenPose.GRAB_CRUSH_TICK - elapsed, 0, 2);
            default:
                return 3;
        }
    }

    private static final class PoseTransition extends WeakReference<EntitySpiderQueen> {
        final Motion from = new Motion();
        QueenPose pose;
        int started;
        int duration;
        float blendStart, blendTicks;

        PoseTransition(EntitySpiderQueen queen, QueenPose pose, int started, int duration) {
            super(queen);
            this.pose = pose;
            this.started = started;
            this.duration = duration;
        }

        void sample(Motion motion, float elapsed) {
            motion.sample(pose, elapsed, duration);
            float blendAge = elapsed - blendStart;
            if (blendTicks > 0 && blendAge < blendTicks) motion.blendFrom(from, smooth(blendAge / blendTicks));
        }
    }

    private static final class Motion {
        float rise, crouch, reach, fan, dip, thrust, twist, fold;
        float bellyLag, mandibles, scrape, brace, headRoll, headLift, fangPitch;
        float frontDrop, plant, walk, walkFloor;
        float clawYaw, clawLift, clawCurl, forelegYaw, forelegLift, forelegCurl;

        void sample(QueenPose pose, float elapsed, int duration) {
            float progress = duration <= 0 ? 0 : MathHelper.clamp(elapsed / duration, 0, 1);
            float anticipation = smooth(progress);
            float impact = 1 - anticipation;
            rise = crouch = reach = fan = dip = thrust = twist = fold = 0;
            bellyLag = mandibles = scrape = brace = headRoll = headLift = fangPitch = 0;
            frontDrop = plant = walkFloor = 0;
            clawYaw = clawLift = clawCurl = forelegYaw = forelegLift = forelegCurl = 0;
            walk = 1 - smooth(progress * 3);
            switch (pose) {
                case TAME_DIZZY:
                    headRoll = .30F * MathHelper.sin(elapsed * .34F);
                    dip = .36F + .15F * MathHelper.cos(elapsed * .34F);
                    crouch = 3.2F; walk = 0;
                    break;
                case TAME_BUCK:
                    twist = .60F * MathHelper.sin(elapsed * .71F);
                    headRoll = .48F * MathHelper.sin(elapsed * .71F + .65F);
                    rise = 2.8F * Math.max(0, MathHelper.sin(elapsed * .47F)); walk = 0;
                    break;
                case STONE_WAKE:
                    float risePhase = QueenPose.stoneRise(elapsed, QueenPose.STONE_WAKE_THROW - 3);
                    float kick = ease(elapsed, QueenPose.STONE_WAKE_THROW - 3, QueenPose.STONE_WAKE_THROW)
                            * (1 - ease(elapsed, QueenPose.STONE_WAKE_THROW, duration));
                    float shiver = MathHelper.sin(elapsed * 1.25F) * (1 - ease(elapsed, 2, 8));
                    crouch = 5.2F * (1 - risePhase); fold = .86F * (1 - risePhase) + .09F * shiver;
                    fan = .38F * risePhase; plant = -.18F * risePhase;
                    rise = 1.3F * risePhase + 4.1F * kick; bellyLag = .75F * kick; headLift = 1.7F * kick; walk = 0;
                    break;
                case STONE_QUAKE:
                    float load = ease(elapsed, 1, 7) * (1 - ease(elapsed, 7, QueenPose.STONE_QUAKE_HIT));
                    float slam = ease(elapsed, 7, QueenPose.STONE_QUAKE_HIT)
                            * (1 - ease(elapsed, QueenPose.STONE_QUAKE_HIT + 1, 24));
                    rise = 7F * load; crouch = 5.3F * slam;
                    fan = .62F * load + .38F * slam; plant = .46F * load - .59F * slam;
                    fold = .36F * load; dip = .39F * slam; bellyLag = .35F * slam; walk = 0;
                    break;
                case STONE_CURL:
                case STONE_ROLL:
                    float tuck = pose == QueenPose.STONE_ROLL ? 1 : anticipation;
                    crouch = 3.8F * tuck; fold = 1.65F * tuck; fan = -.54F * tuck;
                    dip = .73F * tuck; thrust = -3.1F * tuck; reach = -.54F * tuck;
                    plant = -.8F * tuck; walk = 0;
                    break;
                case STONE_CAGE_PREP:
                    rise = 4.1F * anticipation; fan = .58F * anticipation;
                    frontDrop = .55F * anticipation; reach = .65F * anticipation; walk = 0;
                    break;
                case STONE_CAGE:
                    rise = 3.2F * impact; crouch = 4.4F * anticipation;
                    fold = .46F + .44F * anticipation; fan = -.64F; plant = -.24F;
                    dip = .18F + .24F * anticipation; reach = .60F; walk = 0;
                    break;
                case STONE_SWEEP_PREP:
                    twist = -.95F * anticipation; bellyLag = -.22F * anticipation;
                    plant = .58F * anticipation; fan = -.22F * anticipation; walk = 0;
                    break;
                case STONE_SWEEP:
                    twist = 1.15F * ease(elapsed, 0, 3) * (1 - ease(elapsed, 6, duration));
                    rise = 2.4F * impact; bellyLag = .5F * impact; fold = .6F * impact; walk = 0;
                    break;
                case STONE_SLING:
                    twist = .39F * MathHelper.sin(elapsed * (.12F + progress * .06F));
                    fold = .43F * anticipation; dip = -.28F;
                    frontDrop = .26F; mandibles = .35F + .35F * anticipation; walk = 0;
                    break;
                case STONE_RELEASE:
                    twist = .76F * impact; thrust = 2.4F * impact; bellyLag = .47F * impact; walk = 0;
                    break;
                case STONE_DIG:
                    crouch = 5 * anticipation; fold = .66F * anticipation;
                    scrape = .52F * MathHelper.sin(progress * (float)Math.PI * 2) * anticipation;
                    dip = .55F * anticipation; walk = 0;
                    break;
                case STONE_EMERGE:
                    rise = 5 * MathHelper.sin(progress * (float)Math.PI);
                    fan = .68F * anticipation; fold = .8F * impact; mandibles = .68F * impact; walk = 0;
                    break;
                case STONE_STAGGER:
                    crouch = 3.5F * impact; twist = -.83F * impact;
                    fold = .72F * impact; fan = .65F * impact; headRoll = -.4F * impact; walk = 0;
                    break;
                case BITE:
                    rise = 3.4F * anticipation;
                    reach = anticipation;
                    thrust = -1.5F * anticipation;
                    break;
                case BITE_STRIKE:
                    crouch = 2.4F * impact;
                    reach = impact * .58F;
                    thrust = 3.1F * impact;
                    dip = .45F * impact;
                    break;
                case SWEEP:
                    crouch = 3.4F * anticipation;
                    fan = -.36F * anticipation;
                    twist = -.18F * anticipation;
                    break;
                case SWEEP_STRIKE:
                    crouch = 2.6F * impact;
                    fan = .68F * impact;
                    twist = .20F * impact;
                    break;
                case CLAW_WINDUP:
                    clawSweep(anticipation, 0);
                    break;
                case CLAW_STRIKE:
                    float clawHit = QueenPose.CLAW_IMPACT_TICK;
                    float clawSnap = ease(elapsed, 0, clawHit);
                    clawSweep(1 - clawSnap, clawSnap * (1 - ease(elapsed, clawHit, duration)));
                    break;
                case RUIN_WINDUP:
                    ruinSweep(ease(progress, 0, .77F), 0);
                    break;
                case RUIN_STRIKE:
                    float ruinHit = QueenPose.RUIN_IMPACT_TICK;
                    float ruinSnap = ease(elapsed, 0, ruinHit);
                    ruinSweep(1 - ruinSnap, ruinSnap * (1 - ease(elapsed, ruinHit + 2, duration)));
                    break;
                case GRAB_WINDUP:
                    float stalk = ease(progress, .16F, .84F);
                    float set = ease(progress, .57F, 1);
                    walk = 1 - .84F * set;
                    crouch = 1.7F * stalk + .55F * set;
                    thrust = 3.2F * set;
                    dip = -.08F * set;
                    headLift = .95F * set;
                    mandibles = .87F * stalk;
                    fangPitch = -.50F * stalk - .26F * set;
                    fan = -.17F * set;
                    plant = -.19F * set;
                    break;
                case GRAB_HOLD:
                    float lift = smooth(elapsed / QueenPose.GRAB_LIFT_TICKS);
                    grip(lift, 1);
                    float strain = ease(elapsed, QueenPose.GRAB_LIFT_TICKS, QueenPose.GRAB_LIFT_TICKS + 3)
                            * MathHelper.sin(elapsed * .82F);
                    mandibles -= .045F * strain;
                    fangPitch -= .045F * strain;
                    float weightShift = lift * MathHelper.sin(elapsed * .36F);
                    twist = .033F * strain + .027F * weightShift;
                    headRoll = -.028F * strain - .035F * weightShift;
                    brace += .12F * weightShift;
                    bellyLag -= .052F * weightShift;
                    break;
                case GRAB_THROW:
                    releaseGrip(elapsed, duration);
                    break;
                case GRAB_CRUSH:
                    crushGrip(elapsed, duration);
                    break;
                case BLINK_WINDUP:
                    walk = 0;
                    crouch = 3.1F * anticipation;
                    fold = .34F * anticipation;
                    fan = -.18F * anticipation;
                    break;
                case BLINK_ARRIVAL:
                    walk = 0;
                    crouch = 2.4F * impact;
                    fold = .26F * impact;
                    fan = .31F * impact;
                    break;
                case TOSS:
                    walk = 0;
                    crouch = 3.9F * anticipation;
                    dip = .32F * anticipation;
                    thrust = 1.05F * anticipation;
                    fan = -.17F * anticipation;
                    break;
                case TOSS_STRIKE:
                    walk = 0;
                    rise = 3.7F * impact;
                    reach = 1.28F * impact;
                    dip = -.35F * impact;
                    thrust = 1.3F * impact;
                    fan = .18F * impact;
                    break;
                case AIM_LEAP:
                    walk = 0;
                    float lock = smooth(elapsed / QueenPose.LEAP_LOCK_TICK);
                    float coil = ease(elapsed, QueenPose.LEAP_LOCK_TICK, duration);
                    scrape = MathHelper.sin(lock * (float) Math.PI);
                    crouch = 2.7F * lock + 2.6F * coil;
                    fan = -.19F * lock - .19F * coil;
                    fold = .26F * lock + .36F * coil;
                    reach = .30F * scrape;
                    thrust = -1.1F * lock - .72F * coil;
                    dip = .22F * lock;
                    bellyLag = -.23F * coil;
                    break;
                case LEAP:
                    walk = 0;
                    rise = 1.2F + 1.8F * MathHelper.sin(progress * (float) Math.PI);
                    dip = -.26F + .53F * anticipation;
                    reach = .48F + .41F * anticipation;
                    fan = .34F * anticipation;
                    fold = .52F * impact;
                    break;
                case LAND:
                    walk = 0;
                    crouch = 4.8F * smooth(progress * 3.8F) * impact;
                    fan = .46F * impact;
                    dip = .30F * impact;
                    fold = .36F * impact;
                    bellyLag = .22F * smooth((progress - .22F) * 2.8F) * impact;
                    frontDrop = -.27F * impact;
                    break;
                case EXPOSED:
                    walk = 0;
                    float winded = 1 - smooth((progress - .81F) / .19F);
                    crouch = (3.7F + .46F * MathHelper.sin(elapsed * .37F)) * winded;
                    fan = .51F * winded;
                    dip = (.34F + .07F * MathHelper.cos(elapsed * .43F)) * winded;
                    fold = (.27F + .08F * MathHelper.cos(elapsed * .55F)) * winded;
                    twist = .10F * winded;
                    bellyLag = -.29F * winded;
                    break;
                case HARPOON: rise = 1.3F * anticipation; reach = .7F * anticipation; break;
                case WEB: crouch = 1.5F; break;
                case WEB_SHOT:
                case STONE_GLOOM:
                case VENOM:
                    rise = 2.2F * anticipation;
                    reach = .9F * anticipation;
                    thrust = -1.2F * anticipation;
                    break;
                case SPIT_RECOIL:
                    dip = -.27F * impact;
                    thrust = 1.9F * impact;
                    reach = .43F * impact;
                    break;
                case WALL_PREP:
                    crouch=4.6F*anticipation; fold=.68F*anticipation; reach=-.42F*anticipation;
                    dip=-.23F*anticipation; walk=0;
                    break;
                case WALL_LEAP: case WALL_RETURN:
                    float arc=MathHelper.sin(progress*(float)Math.PI);
                    fold=.78F*arc; fan=.44F*anticipation; reach=.66F*anticipation;
                    dip=(pose==QueenPose.WALL_LEAP ? -.32F : .30F)*arc; bellyLag=-.29F*arc;
                    walk=0;
                    break;
                case WALL_PERCH:
                    crouch=2.8F; fan=.40F; brace=.55F; dip=.15F; walk=0;
                    break;
                case WALL_SCUTTLE:
                    walkFloor=.86F; crouch=1.7F; fan=.4F;
                    twist=.12F*MathHelper.sin(progress*(float)Math.PI); walk=1;
                    break;
                case WALL_SPIT:
                    float tension=smooth(progress*1.38F)*(1-smooth((progress-.72F)*3.55F));
                    crouch=2.8F; fan=.40F; brace=.64F; dip=.15F-.48F*tension;
                    mandibles=.94F*tension; thrust=-2.1F*tension; walk=0;
                    break;
                case WALL_BRACE:
                    crouch=5.2F*impact; fan=.52F*impact; dip=.35F*impact; brace=.8F*impact; walk=0;
                    break;
                case ACID_CHARGE:
                    walk = 0;
                    crouch = 2.5F * smooth(progress * 2) * (1 - .56F * anticipation);
                    rise = 2.3F * anticipation;
                    fan = .28F * anticipation;
                    thrust = -2.2F * anticipation;
                    dip = -.33F * anticipation;
                    mandibles = smooth(progress * 1.55F) * (.78F + .10F * MathHelper.sin(elapsed * .9F));
                    bellyLag = .30F * anticipation;
                    break;
                case ACID_RELEASE:
                    walk = 0;
                    crouch = 2.3F * impact;
                    thrust = 3.5F * impact;
                    dip = .20F * impact - .29F * MathHelper.sin(progress * (float) Math.PI) * impact;
                    fan = .37F * impact;
                    mandibles = .94F * impact;
                    bellyLag = -.23F * MathHelper.sin(progress * (float) Math.PI);
                    break;
                case DODGE:
                    walk = 0;
                    rise = 2.3F * MathHelper.sin(progress * (float) Math.PI);
                    fold = .66F * impact;
                    fan = -.35F * impact;
                    thrust = -1.6F * impact;
                    break;
                case SHIELD_RECOIL:
                    walk = 0;
                    rise = 2.1F * impact;
                    thrust = -3.0F * impact;
                    dip = -.43F * impact;
                    fan = .25F * impact;
                    fold = .29F * impact;
                    break;
                case SHIELD_STEP:
                    walkFloor = .44F;
                    crouch = .72F * MathHelper.sin(progress * (float) Math.PI);
                    break;
                case BROOD: rise = MathHelper.sin(progress * (float) Math.PI) * 2; break;
                case SCREAM:
                    walk = 0;
                    float inhale = smooth(elapsed / QueenPose.SCREAM_ONSET_TICK);
                    float burstAge = elapsed - QueenPose.SCREAM_ONSET_TICK;
                    float snap = smooth(burstAge / 2.8F);
                    float settle = 1 - smooth((elapsed - 23F) / 12F);
                    float scream = snap * settle;
                    float tremor = MathHelper.sin(burstAge * 2.4F) * scream;
                    float lurch = MathHelper.sin(smooth(burstAge / 7F) * (float) Math.PI) * scream;
                    crouch = 1.85F * inhale * (1 - snap);
                    rise = 4.2F * scream + .7F * lurch;
                    thrust = 3.4F * scream + 2F * lurch - 1.3F * inhale * (1 - snap);
                    reach = .88F * scream;
                    dip = -.37F * scream + .11F * tremor;
                    mandibles = 1.04F * scream + .11F * tremor;
                    fan = .33F * scream;
                    brace = .94F * inhale * settle;
                    headRoll = .095F * tremor;
                    bellyLag = .14F * scream - .08F * tremor;
                    break;
                case RECOVER: crouch = .82F * impact; break;
                default: break;
            }
        }

        private void clawSweep(float wind, float strike) {
            walk = 0;
            crouch = .8F * wind + .9F * strike;
            twist = -.16F * wind + .13F * strike;
            dip = .13F * strike;
            clawYaw = -.50F * wind + .82F * strike;
            clawLift = .46F * wind + .12F * strike;
            clawCurl = .18F * wind - .24F * strike;
        }

        private void ruinSweep(float wind, float strike) {
            walk = 0;
            rise = 2.85F * wind;
            crouch = 2.7F * strike;
            dip = -.23F * wind + .34F * strike;
            thrust = -1.1F * wind + 1.7F * strike;
            twist = -.29F * wind + .27F * strike;
            bellyLag = .24F * wind - .17F * strike;
            brace = .55F * wind + .50F * strike;
            forelegYaw = -.76F * wind + .68F * strike;
            forelegLift = .63F * wind + .095F * strike;
            forelegCurl = .28F * wind - .35F * strike;
        }

        private void grip(float lift, float weight) {
            walk = 0;
            crouch = 2.25F * (1 - lift) * weight;
            rise = 5.2F * lift * weight;
            headLift = (.95F + 2.6F * lift) * weight;
            thrust = (3.2F - 2.1F * lift) * weight;
            dip = (-.08F - .28F * lift) * weight;
            mandibles = (-.31F - .15F * lift) * weight;
            fangPitch = (-.76F - .29F * lift) * weight;
            fan = -.17F * weight;
            plant = (-.19F + .43F * lift) * weight;
        }

        private void releaseGrip(float elapsed, int duration) {
            float release = QueenPose.GRAB_RELEASE_TICK;
            float settle = 1 - ease(elapsed, release + 1, duration);
            float wind = ease(elapsed, 0, 1.25F) * (1 - ease(elapsed, 1.25F, release));
            float fling = ease(elapsed, 1.25F, release) * settle;
            grip(1, settle);
            rise += .9F * wind + 1.8F * fling;
            thrust += -1.6F * wind + 4.2F * fling;
            dip += -.10F * wind + .38F * fling;
            headLift += .40F * wind + .70F * fling;
            reach += .90F * fling;
            mandibles += -.12F * wind + 1.20F * fling;
            fangPitch -= .27F * fling;
            fan += .32F * fling;
            plant += .09F * fling;
        }

        private void crushGrip(float elapsed, int duration) {
            float hit = QueenPose.GRAB_CRUSH_TICK;
            float settle = 1 - ease(elapsed, hit + 2, duration);
            float wind = ease(elapsed, 0, hit - 2) * (1 - ease(elapsed, hit - 2, hit));
            float crush = ease(elapsed, hit - 2, hit) * settle;
            grip(1, settle);
            rise += 1.05F * wind - 2.3F * crush;
            thrust += -.50F * wind + .58F * crush;
            dip += -.075F * wind + .22F * crush;
            headLift -= .60F * crush;
            mandibles += .16F * wind - .22F * crush;
            fangPitch += .23F * crush;
            fan -= .18F * crush;
            brace += .38F * crush;
            plant -= .10F * crush;
        }

        void blendFrom(Motion from, float weight) {
            rise = mix(from.rise, rise, weight);
            crouch = mix(from.crouch, crouch, weight);
            reach = mix(from.reach, reach, weight);
            fan = mix(from.fan, fan, weight);
            dip = mix(from.dip, dip, weight);
            thrust = mix(from.thrust, thrust, weight);
            twist = mix(from.twist, twist, weight);
            fold = mix(from.fold, fold, weight);
            bellyLag = mix(from.bellyLag, bellyLag, weight);
            mandibles = mix(from.mandibles, mandibles, weight);
            scrape = mix(from.scrape, scrape, weight);
            brace = mix(from.brace, brace, weight);
            headRoll = mix(from.headRoll, headRoll, weight);
            headLift = mix(from.headLift, headLift, weight);
            fangPitch = mix(from.fangPitch, fangPitch, weight);
            frontDrop = mix(from.frontDrop, frontDrop, weight);
            plant = mix(from.plant, plant, weight);
            walk = mix(from.walk, walk, weight);
            walkFloor = mix(from.walkFloor, walkFloor, weight);
            clawYaw = mix(from.clawYaw, clawYaw, weight);
            clawLift = mix(from.clawLift, clawLift, weight);
            clawCurl = mix(from.clawCurl, clawCurl, weight);
            forelegYaw = mix(from.forelegYaw, forelegYaw, weight);
            forelegLift = mix(from.forelegLift, forelegLift, weight);
            forelegCurl = mix(from.forelegCurl, forelegCurl, weight);
        }
    }

    private static float mix(float from, float to, float weight) { return from + (to - from) * weight; }

    private static float ease(float elapsed, float start, float end) { return smooth((elapsed - start) / (end - start)); }

    private static float smooth(float t) {
        float clamped = MathHelper.clamp(t, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }
}
