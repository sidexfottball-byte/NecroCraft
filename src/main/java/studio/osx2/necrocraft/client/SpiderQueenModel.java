package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntitySpiderQueen;
import studio.osx2.necrocraft.QueenPose;

final class SpiderQueenModel extends ModelBase {
    private final ModelRenderer head, eyes, thorax, abdomen, leftFang, rightFang;
    private final ModelRenderer abdomenGlow;
    private final ModelRenderer saddle;
    private final ModelRenderer[] arms = new ModelRenderer[8];
    private final ModelRenderer[] shins = new ModelRenderer[8];
    private final ModelRenderer[] feet = new ModelRenderer[8];

    SpiderQueenModel() {
        textureWidth = textureHeight = 128;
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
        leftFang = new ModelRenderer(this, 82, 19);
        rightFang = new ModelRenderer(this, 82, 19);
        makeFang(leftFang, 1);
        makeFang(rightFang, -1);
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
            foot.addBox(side > 0 ? 0 : -4, -1, -1, 4, 2, 2);
            foot.setRotationPoint(side * 12.6F, 0, 0);
            lower.addChild(foot);
        }
    }

    private void makeFang(ModelRenderer root, int side) {
        root.addBox(-1.5F, -.5F, -1.4F, 3, 3, 2);
        ModelRenderer blade = new ModelRenderer(this, 94, 19);
        blade.addBox(-1 - side * .21F, 2.45F, -1.22F, 2, 3, 2);
        ModelRenderer tip = new ModelRenderer(this, 105, 19);
        tip.addBox(-.5F - side * .42F, 5.4F, -.96F, 1, 2, 1);
        root.addChild(blade);
        root.addChild(tip);
    }

    @Override
    public void render(Entity entity, float stride, float speed, float age, float yaw, float pitch, float scale) {
        EntitySpiderQueen queen = (EntitySpiderQueen) entity;
        animate(queen, stride, speed, age, yaw, pitch);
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
        float partial = age - queen.ticksExisted;
        int duration = queen.poseDuration();
        float elapsed = queen.poseAge(partial);
        float progress = duration == 0 ? 0 : MathHelper.clamp(elapsed / duration, 0, 1);
        float anticipation = smooth(progress);
        float impact = 1 - anticipation;
        float breathing = MathHelper.sin(age * .095F) * .36F;
        float rise = 0, crouch = 0, reach = 0, fan = 0;
        float dip = 0, thrust = 0, twist = 0, fold = 0;
        float bellyLag = 0;
        float mandibles = 0;
        float scrape = 0;
        float brace = 0, headRoll = 0;
        float walk = pose == QueenPose.IDLE ? Math.min(speed, 1) : Math.min(speed, 1) * (1 - smooth(progress * 3));
        switch (pose) {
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
            case GRAB_WINDUP:
                walk = 0;
                crouch = 2.9F * anticipation;
                thrust = 4.1F * anticipation;
                dip = .29F * anticipation;
                mandibles = .85F * anticipation;
                fan = -.17F * anticipation;
                break;
            case GRAB_HOLD:
                walk = 0;
                crouch = 1.3F * impact;
                rise = 1.7F * anticipation;
                thrust = 2.9F;
                dip = .18F - .32F * anticipation;
                mandibles = -.25F + .08F * MathHelper.sin(age * 1.9F);
                twist = .09F * MathHelper.sin(age * .88F);
                break;
            case GRAB_THROW:
                walk = 0;
                rise = 4.3F * impact;
                thrust = 4.7F * impact;
                reach = 1.3F * impact;
                dip = -.36F * impact;
                mandibles = .74F * impact;
                fan = .23F * impact;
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
                float coil = smooth((elapsed - QueenPose.LEAP_LOCK_TICK) / (duration - QueenPose.LEAP_LOCK_TICK));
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
                break;
            case EXPOSED:
                walk = 0;
                float winded = 1 - smooth((progress - .81F) / .19F);
                crouch = (3.7F + .46F * MathHelper.sin(elapsed * .37F)) * winded;
                fan = .51F * winded;
                dip = (.34F + .07F * MathHelper.cos(elapsed * .43F)) * winded;
                fold = (.27F + .08F * MathHelper.cos(elapsed * .55F)) * winded;
                twist = .10F * winded;
                break;
            case HARPOON: rise = 1.3F * anticipation; reach = .7F * anticipation; break;
            case WEB: crouch = 1.5F; break;
            case WEB_SHOT:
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
                walk = Math.max(.44F, walk);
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
        float collapse = MathHelper.clamp(queen.deathTime / 18F, 0, 1);
        float gait = stride * (queen.isSummonedQueen() ? .72F : .92F);
        float sway = MathHelper.sin(gait) * walk;
        float bounce = Math.abs(MathHelper.cos(gait)) * walk * .75F;
        float body = 15.0F + breathing + crouch - rise - bounce + collapse * 5;
        thorax.setRotationPoint(0, body, 0);
        thorax.rotateAngleX = dip * .45F;
        thorax.rotateAngleZ = sway * .045F + twist * .26F;
        abdomen.setRotationPoint(0, body - 2, 4);
        abdomen.rotateAngleX = (pose == QueenPose.EXPOSED ? -.48F : -.19F + breathing * .045F)
                + collapse * .35F - dip * .47F + bellyLag;
        abdomen.rotateAngleZ = -sway * .032F - twist * .17F;
        head.setRotationPoint(twist * 3, body + .15F, -5 - thrust);
        head.rotateAngleY = MathHelper.clamp(yaw * .01745F, -.5F, .5F) + twist;
        head.rotateAngleX = MathHelper.clamp(pitch * .01745F * .55F - reach * .38F + collapse * .4F + dip, -.58F, .62F);
        head.rotateAngleZ = sway * .018F + headRoll;
        leftFang.rotateAngleZ = -.06F - reach * .27F - mandibles * .64F;
        rightFang.rotateAngleZ = .06F + reach * .27F + mandibles * .64F;
        for (int i = 0; i < 8; i++) {
            int side = i < 4 ? 1 : -1;
            int leg = i % 4;
            float phase = gait + leg * .38F + (leg % 2 == 0 ? 0 : (float) Math.PI)
                    + (side > 0 ? 0 : (float) Math.PI);
            float cycle = (float) (phase / (2 * Math.PI));
            cycle -= MathHelper.floor(cycle);
            float swing = (cycle - .62F) / .38F;
            float step = (swing <= 0 ? 1 - 2 * cycle / .62F : 2 * smooth(swing) - 1) * walk;
            float lift = swing <= 0 ? 0 : MathHelper.sin(swing * (float) Math.PI) * walk;
            if (pose == QueenPose.LAND && leg < 2) lift -= .27F * impact;
            if (leg < 2) {
                step += brace * (leg == 0 ? .76F : .41F);
                lift -= brace * .39F;
            }
            if (leg == 0) {
                step += .72F * scrape;
                lift += .51F * scrape;
            }
            arms[i].setRotationPoint(side * 5, body, -5 + leg * 3.3F);
            arms[i].rotateAngleY = side * ((1.5F - leg) * .43F + step * .29F + (leg < 2 ? fan : -fan)) + twist;
            arms[i].rotateAngleZ = side * (-.53F - lift * .32F + rise * .021F
                    - (leg == 0 ? reach * .5F : 0) + collapse * .2F);
            shins[i].rotateAngleZ = side * (1.65F + crouch * .035F - rise * .027F - lift * .2F + collapse * .7F + fold + (leg < 2 ? brace * .15F : 0));
            feet[i].rotateAngleZ = side * (.28F + collapse * .35F + lift * .16F + fold * .23F);
        }
    }

    private static float smooth(float t) {
        float clamped = MathHelper.clamp(t, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }
}
