package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Brass lantern that telegraphs a fixed lane before its single beam strike. */
public final class EntitySealLamp extends EntitySealWarden {
    public static final int FIRE_TICK=21;
    public static final double MUZZLE=.42, BEAM_HEIGHT=.93, HALF_WIDTH=.34, MAX_RANGE=9;
    private static final DataParameter<Float> LENGTH=EntityDataManager.createKey(EntitySealLamp.class,DataSerializers.FLOAT);

    public EntitySealLamp(World world) { super(world); setSize(.80F,1.78F); }
    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(LENGTH,(float)MAX_RANGE);
    }
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(26);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.22);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
    }
    @Override protected double preferredRange(){ return 6.25; }
    @Override protected double castRange(){ return 8.8; }
    @Override protected int castLength(){ return 36; }
    @Override protected int recoveryTicks(){ return 48; }
    @Override protected void beginCast(EntityLivingBase target){ refreshLength(); }

    public float beamLength(){ return dataManager.get(LENGTH); }

    // The pair is the same Lampada entity, including timing and beam, but anchored on the
    // roof's two flanks. A floor sentinel or owned shadow goes through exactly its old AI.
    @Override protected void updateAITasks() {
        if (!NecromancerCrownSoul.bound(this)) { super.updateAITasks(); return; }
        if (NecromancerCrownSoul.placeLamp(this)) super.updateAITasks();
        getNavigator().clearPath();
        moveStrafing = moveForward = 0;
        motionX = motionZ = 0;
    }
    @Override public boolean canBePushed() {
        return !NecromancerCrownSoul.bound(this) && super.canBePushed();
    }
    @Override public void knockBack(Entity source,float power,double x,double z) {
        if (!NecromancerCrownSoul.bound(this)) super.knockBack(source,power,x,z);
    }

    private Vec3d origin(){
        return getPositionVector().addVector(0,BEAM_HEIGHT,0).add(forward().scale(MUZZLE));
    }
    private double refreshLength(){
        Vec3d o=origin();
        double len=MAX_RANGE;
        RayTraceResult stop=world.rayTraceBlocks(o,o.add(forward().scale(MAX_RANGE)),false,true,false);
        if(stop!=null&&stop.typeOfHit==RayTraceResult.Type.BLOCK)
            len=Math.max(0,Math.min(MAX_RANGE,o.distanceTo(stop.hitVec)-.025));
        dataManager.set(LENGTH,(float)len);
        return len;
    }
    @Override protected void castAt(int tick,EntityLivingBase lockedTarget){
        if(tick>FIRE_TICK+4) return;
        // Reclip to current stone while opening/firing, without changing the saved direction.
        double len=refreshLength();
        if(tick!=FIRE_TICK||len<.09)return;
        Vec3d o=origin(), front=forward(), side=localRight();
        for(EntityLivingBase target:foes(MAX_RANGE+1)){
            Vec3d feet=target.getPositionVector();
            double dy=feet.y+target.height*.51-o.y;
            Vec3d d=feet.subtract(o);
            double f=d.dotProduct(front);
            if(f<=0||f>len||Math.abs(d.dotProduct(side))>HALF_WIDTH||Math.abs(dy)>.66)continue;
            if(clearRay(o,feet.addVector(0,target.height*.51,0)))strike(target,4.5F);
        }
    }
}
