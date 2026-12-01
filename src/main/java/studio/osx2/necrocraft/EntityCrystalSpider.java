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
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityCrystalSpider extends EntityMob {
    public static final int CHARGE=1, VOLLEY=2, BRACE=3, SPIKES=4, STAGGER=5, BITE=6;
    public static final int CHARGE_TICKS=23, VOLLEY_TICKS=19, BRACE_TICKS=16, SPIKES_TICKS=26, STAGGER_TICKS=34, BITE_TICKS=13;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityCrystalSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Boolean> BROKEN=EntityDataManager.createKey(EntityCrystalSpider.class,DataSerializers.BOOLEAN);
    private static final double SPIKE_RADIUS=3.35;
    private final List<Shard> shards=new ArrayList<>(3);
    private int phase,elapsed,volleyDelay=28,biteDelay,spikeDelay,closeHits,hitWindow,emptyTicks;
    private float aimYaw;
    private Vec3d aim;
    private BlockPos ossuary,home;

    public EntityCrystalSpider(World world) { super(world);setSize(1.86F,1.22F);enablePersistence();experienceValue=12; }
    @Override protected void entityInit() {super.entityInit();dataManager.register(POSE,0);dataManager.register(BROKEN,false);}
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(48);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
    }
    void attach(PlagueOssuary room,BlockPos start) {ossuary=room.origin;home=start;}
    static boolean fighter(EntityPlayer p) {return p.isEntityAlive() && !p.isCreative() && !p.isSpectator();}
    public int pose() {return dataManager.get(POSE);}
    public boolean crystalBroken() {return dataManager.get(BROKEN);}
    @Override protected SoundEvent getHurtSound(DamageSource source) {return SoundEvents.ENTITY_SPIDER_HURT;}
    @Override protected SoundEvent getDeathSound() {return SoundEvents.ENTITY_SPIDER_DEATH;}
    @Override public boolean canBeLeashedTo(EntityPlayer player) {return false;}
    private void state(int next) {phase=next;elapsed=0;dataManager.set(POSE,next<<8);getNavigator().clearPath();}
    private void facing(float yaw) {rotationYaw=yaw;renderYawOffset=yaw;rotationYawHead=yaw;}
    private void lock(EntityPlayer p,int phase) {
        aimYaw=(float)Math.toDegrees(Math.atan2(posX-p.posX,p.posZ-posZ));facing(aimYaw);state(phase);
    }
    private boolean eligible(EntityPlayer p,PlagueOssuary room) {return fighter(p) && (room==null || room.inside(p));}
    private List<EntityPlayer> nearby(AxisAlignedBB box,PlagueOssuary room) {
        return world.getEntitiesWithinAABB(EntityPlayer.class,box,p->eligible(p,room));
    }
    private void returnHome() {if(home!=null) setPositionAndUpdate(home.getX()+.5,home.getY(),home.getZ()+.5);}

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        PlagueOssuary room=ossuary==null?null:QueenDungeons.ossuary((WorldServer)world,ossuary);
        if(ossuary!=null && (room==null || !room.owns(getUniqueID()))) {setDead();return;}
        if(room!=null && !room.inside(this)) {returnHome();shards.clear();state(0);}
        EntityPlayer player=nearby(room==null?getEntityBoundingBox().grow(18,4,18):room.fightArea(),room)
                .stream().min(Comparator.comparingDouble(this::getDistanceSq)).orElse(null);
        if(player==null) {
            shards.clear();if(phase!=0) state(0);else getNavigator().clearPath();
            if(room!=null && ++emptyTicks==160) {
                setHealth(getMaxHealth());dataManager.set(BROKEN,false);closeHits=hitWindow=spikeDelay=biteDelay=0;
                volleyDelay=28;returnHome();
            }
            return;
        }
        emptyTicks=0;tickShards(room);
        if(volleyDelay>0) volleyDelay--; if(biteDelay>0) biteDelay--; if(spikeDelay>0) spikeDelay--;
        if(hitWindow>0 && --hitWindow==0) closeHits=0;
        if(phase!=0) {advance(room);return;}
        if(closeHits>=3 && spikeDelay==0 && onGround) {
            lock(player,BRACE);closeHits=hitWindow=0;spikeDelay=98;
            playSound(SoundEvents.BLOCK_STONE_BREAK,1,.62F);return;
        }
        double distance=getDistanceSq(player);
        if(distance>=8 && distance<=144 && !crystalBroken() && volleyDelay==0 && canEntityBeSeen(player) && onGround) {
            lock(player,CHARGE);aim=player.getPositionVector().addVector(0,player.height*.57,0);
            playSound(SoundEvents.BLOCK_NOTE_CHIME,1,.68F);return;
        }
        if(distance<=5.4 && canEntityBeSeen(player)) {
            if(biteDelay==0) {lock(player,BITE);biteDelay=28;} else getNavigator().clearPath();
        } else if(ticksExisted%5==0) getNavigator().tryMoveToEntityLiving(player,1.03);
    }

    private void advance(PlagueOssuary room) {
        getNavigator().clearPath();facing(aimYaw);motionX*=.42;motionZ*=.42;
        dataManager.set(POSE,(phase<<8)|++elapsed);
        switch(phase) {
            case CHARGE:
                if(elapsed%4==0) particles(EnumParticleTypes.VILLAGER_HAPPY,posX,posY+1.23,posZ,5,.25,.16,.28,.01);
                if(elapsed==12) playSound(SoundEvents.BLOCK_NOTE_CHIME,.90F,1.30F);
                if(elapsed>=CHARGE_TICKS) {volleyDelay=83;fire();state(VOLLEY);}
                break;
            case VOLLEY: if(elapsed>=VOLLEY_TICKS) state(0);break;
            case BRACE:
                if(elapsed%5==1) ring(false,room);
                if(elapsed>=BRACE_TICKS) state(SPIKES);
                break;
            case SPIKES:
                if(elapsed==3) {
                    ring(true,room);playSound(SoundEvents.BLOCK_GLASS_BREAK,.95F,.73F);
                    for(EntityPlayer p:nearby(getEntityBoundingBox().grow(SPIKE_RADIUS,1,SPIKE_RADIUS),room))
                        if(getDistanceSq(p)<=SPIKE_RADIUS*SPIKE_RADIUS && canEntityBeSeen(p)
                                && p.attackEntityFrom(DamageSource.causeMobDamage(this),5F))
                            p.knockBack(this,.45F,posX-p.posX,posZ-p.posZ);
                }
                if(elapsed>=SPIKES_TICKS) state(0);
                break;
            case STAGGER: if(elapsed>=STAGGER_TICKS) state(0);break;
            case BITE:
                if(elapsed==7) for(EntityPlayer p:nearby(getEntityBoundingBox().grow(1.5,.4,1.5),room)) {
                    if(getDistanceSq(p)<=5.4 && relative(p)>.27 && canEntityBeSeen(p)) {attackEntityAsMob(p);break;}
                }
                if(elapsed>=BITE_TICKS) state(0);
                break;
            default: state(0);
        }
    }

    private void fire() {
        if(aim==null || crystalBroken()) return;
        double yaw=Math.toRadians(aimYaw);
        Vec3d muzzle=new Vec3d(posX,posY+.99,posZ);
        Vec3d course=aim.subtract(muzzle);
        double pitch=Math.atan2(course.y,Math.sqrt(course.x*course.x+course.z*course.z));
        for(int i=-1;i<=1;i++) {
            double angle=yaw+i*.22;
            shards.add(new Shard(muzzle,new Vec3d(-Math.sin(angle)*Math.cos(pitch),Math.sin(pitch),Math.cos(angle)*Math.cos(pitch)).scale(.82)));
        }
        playSound(SoundEvents.ENTITY_ARROW_SHOOT,1,.87F);
    }
    private void tickShards(PlagueOssuary room) {
        for(Iterator<Shard> it=shards.iterator();it.hasNext();) {
            Shard shard=it.next();Vec3d a=shard.pos,b=a.add(shard.velocity);
            if(!world.isBlockLoaded(new BlockPos(b)) || room!=null && !room.fightArea().contains(b)) {it.remove();continue;}
            RayTraceResult wall=world.rayTraceBlocks(a,b,false,true,false);
            if(wall!=null) b=wall.hitVec;
            Vec3d end=b;EntityPlayer target=null;double best=Double.POSITIVE_INFINITY;
            for(EntityPlayer p:nearby(new AxisAlignedBB(a.x,a.y,a.z,b.x,b.y,b.z).grow(.36),room)) {
                AxisAlignedBB box=p.getEntityBoundingBox().grow(.09);
                RayTraceResult hit=box.calculateIntercept(a,b);
                Vec3d at=box.contains(a)?a:hit==null?null:hit.hitVec;
                if(at!=null && a.squareDistanceTo(at)<best) {best=a.squareDistanceTo(at);target=p;end=at;}
            }
            if(target!=null) target.attackEntityFrom(DamageSource.causeMobDamage(this).setProjectile(),5F);
            for(int i=1;i<=3;i++) {
                Vec3d trail=a.add(end.subtract(a).scale(i/3.0));
                particles(EnumParticleTypes.VILLAGER_HAPPY,trail.x,trail.y,trail.z,1,.015,.015,.015,0);
            }
            if(wall!=null || target!=null || --shard.life<=0) it.remove();else shard.pos=b;
        }
    }
    private static final class Shard {
        Vec3d pos; final Vec3d velocity; int life=16;
        Shard(Vec3d pos,Vec3d velocity) {this.pos=pos;this.velocity=velocity;}
    }
    private void ring(boolean burst,PlagueOssuary room) {
        for(int i=0;i<24;i++) {
            double angle=i*Math.PI/12,x=posX+SPIKE_RADIUS*.94*Math.cos(angle),z=posZ+SPIKE_RADIUS*.94*Math.sin(angle);
            Vec3d at=new Vec3d(x,posY+.18,z);
            if((room==null || room.fightArea().contains(at)) && world.rayTraceBlocks(new Vec3d(posX,posY+.32,posZ),at,false,true,false)==null)
                particles(EnumParticleTypes.VILLAGER_HAPPY,x,posY+(burst?.42:.12),z,burst?5:1,.045,burst?.24:.045,.045,0);
        }
    }
    private void particles(EnumParticleTypes type,double x,double y,double z,int count,double dx,double dy,double dz,double speed) {
        ((WorldServer)world).spawnParticle(type,x,y,z,count,dx,dy,dz,speed);
    }

    static double bearing(float yaw,double dx,double dz) {
        double length=Math.hypot(dx,dz),angle=Math.toRadians(yaw);
        return length<1.e-5?0:(-Math.sin(angle)*dx+Math.cos(angle)*dz)/length;
    }
    private double relative(Entity who) {return bearing(phase==0?renderYawOffset:aimYaw,who.posX-posX,who.posZ-posZ);}
    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        if(world.isRemote) return super.attackEntityFrom(source,amount);
        Entity origin=source.getImmediateSource(),attacker=source.getTrueSource();
        double angle=origin==null?0:relative(origin);
        boolean melee=attacker!=null && attacker==origin && !source.isProjectile() && !source.isExplosion();
        float hp=getHealth(); boolean landed=super.attackEntityFrom(source,angle>.53 && phase!=STAGGER && !source.isUnblockable() && !source.isExplosion()?amount*.58F:amount);
        if(landed && getHealth()>0 && getHealth()<hp && melee && getDistanceSq(attacker)<=10.5) {
            if(phase==CHARGE && !crystalBroken() && angle<-.52) {
                dataManager.set(BROKEN,true);state(STAGGER);closeHits=hitWindow=0;
                particles(EnumParticleTypes.VILLAGER_HAPPY,posX,posY+1.2,posZ,24,.44,.28,.42,.03);
                playSound(SoundEvents.BLOCK_GLASS_BREAK,1.25F,1.28F);
            } else if(spikeDelay==0 && phase!=STAGGER) {closeHits=Math.min(3,closeHits+1);hitWindow=62;}
        }
        return landed;
    }
    @Override public void onDeath(DamageSource source) {
        if(!world.isRemote && ossuary!=null) QueenDungeons.crystalDefeated((WorldServer)world,ossuary,getUniqueID());
        super.onDeath(source);
    }
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag); tag.setBoolean("CrystalBroken",crystalBroken());
        if(ossuary!=null && home!=null) {tag.setLong("Ossuary",ossuary.toLong());tag.setLong("Home",home.toLong());}
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);dataManager.set(BROKEN,tag.getBoolean("CrystalBroken"));
        if(tag.hasKey("Ossuary",4) && tag.hasKey("Home",4)) {ossuary=BlockPos.fromLong(tag.getLong("Ossuary"));home=BlockPos.fromLong(tag.getLong("Home"));}
    }
}
