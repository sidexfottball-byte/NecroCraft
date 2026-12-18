package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.MathHelper;

/** Turning to face the prey before and during a blow, a few degrees a tick, so the swing goes where the body points. */
final class AttackAim {
    private AttackAim() {}

    static float yawTo(Entity from, Entity to) {
        return (float) Math.toDegrees(Math.atan2(-(to.posX - from.posX), to.posZ - from.posZ));
    }

    /** Turns the whole body up to maxStep degrees towards the target; returns the angle still left to turn. */
    static float turn(EntityLiving e, Entity target, float maxStep) {
        float off = MathHelper.wrapDegrees(yawTo(e, target) - e.renderYawOffset);
        float step = MathHelper.clamp(off, -maxStep, maxStep);
        e.rotationYaw = e.renderYawOffset = e.rotationYawHead = e.renderYawOffset + step;
        return Math.abs(off - step);
    }

    static boolean inFront(EntityLiving e, Entity target, float half) {
        return Math.abs(MathHelper.wrapDegrees(yawTo(e, target) - e.renderYawOffset)) <= half;
    }
}