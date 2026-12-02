package studio.osx2.necrocraft;

import java.util.WeakHashMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

final class SpiderAim {
    private static final WeakHashMap<EntityLivingBase, Movement> MOVEMENT=new WeakHashMap<>();

    private static final class Movement {
        long tick=Long.MIN_VALUE;
        int dimension;
        Vec3d position,velocity=Vec3d.ZERO;
    }

    private SpiderAim() {}

    static Vec3d lead(Vec3d point,Vec3d velocity,double ticks) {
        double speed=Math.hypot(velocity.x,velocity.z);
        if(speed>.85 || Math.abs(velocity.y)>1.25) return point;
        double scale=ticks*Math.min(1,.31/Math.max(.001,speed));
        double rise=MathHelper.clamp(velocity.y*ticks*.42,-.65,.75);
        return point.addVector(velocity.x*scale,rise,velocity.z*scale);
    }

    static Vec3d target(Vec3d muzzle,EntityLivingBase entity,double ticks,double height) {
        Vec3d point=entity.getPositionVector().addVector(0,entity.height*height,0);
        Vec3d predicted=lead(point,observe(entity),ticks);
        return entity.world.rayTraceBlocks(muzzle,predicted,false,true,false)==null?predicted:point;
    }

    static Vec3d observe(EntityLivingBase entity) {
        Movement movement=MOVEMENT.computeIfAbsent(entity,key->new Movement());
        long now=entity.world.getTotalWorldTime();
        if(movement.tick==now && movement.dimension==entity.dimension) return movement.velocity;
        Vec3d position=entity.getPositionVector();
        long delta=now-movement.tick;
        movement.velocity=movement.position!=null && movement.dimension==entity.dimension && delta>0 && delta<=4
                ?position.subtract(movement.position).scale(1.0/delta)
                :position.subtract(new Vec3d(entity.lastTickPosX,entity.lastTickPosY,entity.lastTickPosZ));
        movement.tick=now;movement.position=position;movement.dimension=entity.dimension;
        return movement.velocity;
    }

    static float yaw(double x,double z,Vec3d target) {
        return (float)Math.toDegrees(Math.atan2(x-target.x,target.z-z));
    }

    static float turn(float from,float to,float max) {
        return from+MathHelper.clamp(MathHelper.wrapDegrees(to-from),-max,max);
    }
}
