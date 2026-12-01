package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** A ranged mob whose visible acid jet follows the same ballistic path as its hit test. */
public final class EntityAcidSpider extends EntityMob {
    public static final int CHARGE=1, STREAM=2, RECOVER=3, FUSE=4, BURST=5;
    public static final int CHARGE_TICKS=24, STREAM_TICKS=16, RECOVER_TICKS=16, FUSE_TICKS=25, BURST_TICKS=19;
    private static final int POOL_TICKS=65;
    private static final double GRAVITY=.055, RADIUS=3.0;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityAcidSpider.class,DataSerializers.VARINT);
    private final List<Drop> drops=new ArrayList<>(8);
    private int phase,elapsed,cooldown=28;
    private float aimYaw;
    private Vec3d aim;
    private static final class Drop {
        final Vec3d start,velocity; int age;
        Drop(Vec3d start,Vec3d velocity) {this.start=start;this.velocity=velocity;}
        Vec3d at(int t) {return trajectory(start,velocity,t);}
    }

    public EntityAcidSpider(World world) {super(world);setSize(2.40F,1.48F);experienceValue=9;}
    @Override protected void entityInit() {super.entityInit();dataManager.register(POSE,0);}
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.27);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(20);
    }
    public int pose() {return dataManager.get(POSE);}
    static Vec3d trajectory(Vec3d start,Vec3d velocity,int t) {return start.add(velocity.scale(t)).addVector(0,-GRAVITY*t*t/2,0);}
    static Vec3d launchVelocity(Vec3d start,Vec3d target,int ticks) {return target.subtract(start).scale(1.0/ticks).addVector(0,GRAVITY*ticks/2,0);}
    static boolean critical(float health,float max) {return health<=max*.22F;}
    private static boolean targetable(EntityPlayer p) {return p.isEntityAlive() && !p.isCreative() && !p.isSpectator();}
    private void state(int next) {phase=next;elapsed=0;dataManager.set(POSE,next<<8);getNavigator().clearPath();}
    private void lock(EntityPlayer p) {
        aimYaw=(float)Math.toDegrees(Math.atan2(posX-p.posX,p.posZ-posZ));
        aim=p.getPositionVector().addVector(0,.14,0);
        state(CHARGE);playSound(SoundEvents.BLOCK_LAVA_AMBIENT,1,.65F);
    }
    private void stopMoving() {
        getNavigator().clearPath();motionX*=.34;motionZ*=.34;
        rotationYaw=renderYawOffset=rotationYawHead=aimYaw;
    }
    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        tickDrops();
        if(phase==0) {
            if(critical(getHealth(),getMaxHealth())) {arm();return;}
            if(cooldown>0) cooldown--;
            if(ticksExisted%4!=0) return;
            EntityPlayer p=world.getEntitiesWithinAABB(EntityPlayer.class,getEntityBoundingBox().grow(19,5,19),EntityAcidSpider::targetable)
                    .stream().min(Comparator.comparingDouble(this::getDistanceSq)).orElse(null);
            if(p==null) {getNavigator().clearPath();return;}
            double range=getDistanceSq(p);
            if(range<22 && ticksExisted%8==0) retreat(p);
            if(range>=22 && range<=144 && cooldown==0 && canEntityBeSeen(p) && onGround) lock(p);
            else if(range>144 || range>=22 && !canEntityBeSeen(p)) getNavigator().tryMoveToEntityLiving(p,.9);
            else if(range>=22) getNavigator().clearPath();
            return;
        }
        stopMoving();elapsed++;dataManager.set(POSE,(phase<<8)|Math.min(255,elapsed));
        switch(phase) {
            case CHARGE:
                if(elapsed%4==0) particle(posX,posY+1.35,posZ,5,.21,.23,.21);
                if(elapsed>=CHARGE_TICKS) {state(STREAM);playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH,1,.93F);}
                break;
            case STREAM:
                if(elapsed%2==1) spit();
                if(elapsed>=STREAM_TICKS) state(RECOVER);
                break;
            case RECOVER: if(elapsed>=RECOVER_TICKS) {cooldown=39;state(0);}break;
            case FUSE:
                if(elapsed%4==0) ring(false);
                if(elapsed==13) playSound(SoundEvents.BLOCK_GLASS_HIT,1,.63F);
                if(elapsed>=FUSE_TICKS) {
                    state(BURST);playSound(SoundEvents.BLOCK_GLASS_BREAK,1.3F,.72F);
                    particle(posX,posY+1,posZ,48,1.18,.68,1.18);ring(true);splash(6F,false);
                }
                break;
            case BURST:
                if(elapsed%8==0) ring(false);
                if(elapsed%16==0) splash(2F,true);
                if(elapsed>=POOL_TICKS) super.attackEntityFrom(DamageSource.GENERIC,1000F);
                break;
            default: state(0);
        }
    }
    private void retreat(EntityPlayer p) {
        Vec3d away=new Vec3d(posX-p.posX,0,posZ-p.posZ).normalize();
        if(away.lengthSquared()<.1) away=new Vec3d(1,0,0);
        for(int turn:new int[]{0,1,-1,2,-2}) {
            double t=turn*.61,x=away.x*Math.cos(t)-away.z*Math.sin(t),z=away.x*Math.sin(t)+away.z*Math.cos(t);
            BlockPos point=new BlockPos(posX+x*5,posY+.15,posZ+z*5);
            if(world.isBlockLoaded(point) && ServantAi.safeGround((WorldServer)world,point) &&
                    getNavigator().tryMoveToXYZ(point.getX()+.5,point.getY(),point.getZ()+.5,1.2)) return;
        }
        if(cooldown==0 && canEntityBeSeen(p) && onGround && getDistanceSq(p)>4) lock(p);
    }
    private void arm() {
        aimYaw=renderYawOffset;state(FUSE);playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH,1.2F,.56F);
    }
    private void spit() {
        if(aim==null) return;
        double yaw=Math.toRadians(aimYaw);
        Vec3d start=new Vec3d(posX-Math.sin(yaw)*.73,posY+.43,posZ+Math.cos(yaw)*.73);
        int flight=Math.max(9,Math.min(20,(int)Math.ceil(start.distanceTo(aim)*1.5)));
        drops.add(new Drop(start,launchVelocity(start,aim,flight)));
    }
    private void tickDrops() {
        for(Iterator<Drop> it=drops.iterator();it.hasNext();) {
            Drop d=it.next();Vec3d a=d.at(d.age),b=d.at(++d.age);
            if(!world.isBlockLoaded(new BlockPos(b))) {it.remove();continue;}
            RayTraceResult wall=world.rayTraceBlocks(a,b,false,true,false);
            if(wall!=null) b=wall.hitVec;
            EntityPlayer target=null;double nearest=Double.POSITIVE_INFINITY;Vec3d end=b;
            for(EntityPlayer p:players(a,b,.30)) {
                AxisAlignedBB box=p.getEntityBoundingBox().grow(.095);
                RayTraceResult hit=box.calculateIntercept(a,b);
                Vec3d at=box.contains(a)?a:hit==null?null:hit.hitVec;
                if(at!=null && a.squareDistanceTo(at)<nearest) {nearest=a.squareDistanceTo(at);target=p;end=at;}
            }
            for(int i=1;i<=3;i++) {
                Vec3d p=a.add(end.subtract(a).scale(i/3.0));particle(p.x,p.y,p.z,1,.014,.014,.014);
            }
            if(target!=null) target.attackEntityFrom(DamageSource.causeMobDamage(this).setProjectile(),4F);
            if(target!=null || wall!=null || d.age>=25) {particle(end.x,end.y,end.z,4,.17,.10,.17);it.remove();}
        }
    }
    private List<EntityPlayer> players(Vec3d from,Vec3d to,double pad) {
        return world.getEntitiesWithinAABB(EntityPlayer.class,new AxisAlignedBB(from.x,from.y,from.z,to.x,to.y,to.z).grow(pad),EntityAcidSpider::targetable);
    }
    private void splash(float damage,boolean groundOnly) {
        Vec3d center=new Vec3d(posX,posY+.22,posZ);
        for(EntityPlayer p:players(center,center,RADIUS+.3)) {
            if(Math.abs(p.posY-posY)>(groundOnly?.62:1.55) || Math.hypot(p.posX-posX,p.posZ-posZ)>RADIUS) continue;
            if(world.rayTraceBlocks(center,p.getPositionVector().addVector(0,.25,0),false,true,false)==null)
                p.attackEntityFrom(DamageSource.causeMobDamage(this),damage);
        }
    }
    private void ring(boolean burst) {
        Vec3d center=new Vec3d(posX,posY+.17,posZ);
        for(int i=0;i<18;i++) {
            double a=i*Math.PI/9,r=RADIUS*(i%3==0?.58:.93);
            Vec3d p=center.addVector(Math.cos(a)*r,0,Math.sin(a)*r);
            if(world.rayTraceBlocks(center,p,false,true,false)==null) particle(p.x,p.y,p.z,burst?4:1,.11,burst?.24:.045,.11);
        }
    }
    private void particle(double x,double y,double z,int count,double spreadX,double spreadY,double spreadZ) {
        ((WorldServer)world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,x,y,z,count,spreadX,spreadY,spreadZ,.01);
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        if(world.isRemote || source==DamageSource.OUT_OF_WORLD) return super.attackEntityFrom(source,amount);
        if(phase==FUSE || phase==BURST) return false;
        boolean landed=super.attackEntityFrom(source,Math.min(amount,Math.max(0,getHealth()-1F)));
        if(landed && isEntityAlive() && critical(getHealth(),getMaxHealth())) arm();
        return landed;
    }
    @Override public boolean canBeCollidedWith() {return (pose()>>>8)!=BURST && super.canBeCollidedWith();}
    @Override public boolean canBePushed() {return (pose()>>>8)<FUSE && super.canBePushed();}
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag); if(phase==FUSE || phase==BURST) {tag.setInteger("AcidPhase",phase);tag.setInteger("AcidAge",elapsed);}
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);int saved=tag.getInteger("AcidPhase");
        if(saved==FUSE || saved==BURST) {phase=saved;elapsed=Math.max(0,Math.min(tag.getInteger("AcidAge"),saved==FUSE?FUSE_TICKS-1:POOL_TICKS-1));aimYaw=rotationYaw;dataManager.set(POSE,(phase<<8)|elapsed);}
    }
}
