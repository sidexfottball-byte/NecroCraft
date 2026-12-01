package studio.osx2.necrocraft;

import java.util.Comparator;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityScorpionSpider extends EntityMob {
    public static final int WIND=1, STING=2, RECOVER=3, SWEEP_WIND=4, SWEEP=5;
    public static final int[] TICKS={1,17,8,19,12,16};
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityScorpionSpider.class,DataSerializers.VARINT);
    private int phase,elapsed,cooldown=13;
    private float lockedYaw;
    static final double STING_REACH=2.07, STING_RADIUS=1.07;

    public EntityScorpionSpider(World world) {super(world);setSize(2.42F,1.52F);experienceValue=10;}
    @Override protected void entityInit() {super.entityInit();dataManager.register(POSE,0);}
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(42);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(18);
    }
    public int pose() {return dataManager.get(POSE);}
    static boolean fighter(EntityPlayer p) {return p.isEntityAlive() && !p.isCreative() && !p.isSpectator();}
    static Vec3d course(float yaw) {double r=Math.toRadians(yaw);return new Vec3d(-Math.sin(r),0,Math.cos(r));}
    static boolean inArc(Vec3d forward,double dx,double dz,double radius) {
        double d=Math.hypot(dx,dz);return d<=radius && (d<.01 || forward.x*dx+forward.z*dz>=.44*d);
    }
    static boolean inSting(double dx,double dz) {return Math.hypot(dx,dz)<=STING_RADIUS;}
    private void state(int next) {phase=next;elapsed=0;dataManager.set(POSE,next<<8);getNavigator().clearPath();}
    private void start(EntityPlayer target,int attack) {
        lockedYaw=(float)Math.toDegrees(Math.atan2(posX-target.posX,target.posZ-posZ));

        state(attack);face();playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,1F,attack==WIND?.69F:1.28F);
    }
    private void face() {rotationYaw=renderYawOffset=rotationYawHead=lockedYaw;}
    private Vec3d center() {return getPositionVector().add(course(lockedYaw).scale(STING_REACH));}
    private boolean exposed(EntityPlayer p) {
        return world.rayTraceBlocks(getPositionVector().addVector(0,1.05,0),p.getPositionVector().addVector(0,.61,0),false,true,false)==null;
    }
    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        if(phase==0) {
            if(cooldown>0) cooldown--;
            if(ticksExisted%4!=0) return;
            EntityPlayer p=world.getEntitiesWithinAABB(EntityPlayer.class,getEntityBoundingBox().grow(16,3,16),EntityScorpionSpider::fighter)
                    .stream().min(Comparator.comparingDouble(this::getDistanceSq)).orElse(null);
            if(p==null) {getNavigator().clearPath();return;}
            double range=Math.hypot(p.posX-posX,p.posZ-posZ);
            if(range<=3.12 && Math.abs(p.posY-posY)<1.22 && onGround && exposed(p)) {
                getNavigator().clearPath();
                if(cooldown==0) start(p,range<2.10?SWEEP_WIND:WIND);
            } else getNavigator().tryMoveToEntityLiving(p,1.0);
            return;
        }
        face();getNavigator().clearPath();motionX*=.34;motionZ*=.34;
        dataManager.set(POSE,(phase<<8)|++elapsed);
        switch(phase) {
            case WIND:
                if(elapsed%4==1) mark(center(),STING_RADIUS,10);
                if(elapsed>=TICKS[WIND]) state(STING);
                break;
            case STING:
                if(elapsed==3) {mark(center(),.83,16);strike(true);}
                if(elapsed>=TICKS[STING]) state(RECOVER);
                break;
            case RECOVER: if(elapsed>=TICKS[RECOVER]) {cooldown=22;state(0);}break;
            case SWEEP_WIND:
                if(elapsed>=TICKS[SWEEP_WIND]) state(SWEEP);
                break;
            case SWEEP:
                if(elapsed==4) strike(false);
                if(elapsed>=TICKS[SWEEP]) {cooldown=31;state(0);}break;
            default: state(0);
        }
    }
    private void strike(boolean sting) {
        Vec3d f=course(lockedYaw),c=center();
        playSound(sting?SoundEvents.BLOCK_STONE_HIT:SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.1F,sting?.72F:.92F);
        for(EntityPlayer p:world.getEntitiesWithinAABB(EntityPlayer.class,getEntityBoundingBox().grow(3.8,1,3.8),EntityScorpionSpider::fighter)) {
            if(Math.abs(p.posY-posY)>1.22 || !exposed(p)) continue;
            boolean hit=sting?inSting(p.posX-c.x,p.posZ-c.z):inArc(f,p.posX-posX,p.posZ-posZ,2.50);
            if(hit && p.attackEntityFrom(DamageSource.causeMobDamage(this),sting?6F:4F)) {
                if(sting) p.addPotionEffect(new PotionEffect(MobEffects.POISON,65,0));
                else p.knockBack(this,.64F,posX-p.posX,posZ-p.posZ);
            }
        }
    }
    private void mark(Vec3d c,double radius,int count) {
        Vec3d chest=getPositionVector().addVector(0,.77,0);
        for(int i=0;i<count;i++) {
            double a=2*Math.PI*i/count;
            Vec3d p=c.addVector(Math.cos(a)*radius,.14,Math.sin(a)*radius);
            if(world.rayTraceBlocks(chest,p,false,true,false)==null)
                ((WorldServer)world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,p.x,p.y,p.z,1,.05,.04,.05,0);
        }
    }
}
