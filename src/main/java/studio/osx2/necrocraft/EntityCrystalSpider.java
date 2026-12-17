package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityCrystalSpider extends EntityMob {
    public static final int CHARGE=1, VOLLEY=2, BRACE=3, SPIKES=4, STAGGER=5, BITE=6;
    public static final int CHARGE_TICKS=16, VOLLEY_TICKS=14, BRACE_TICKS=13, SPIKES_TICKS=21, STAGGER_TICKS=34, BITE_TICKS=10;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityCrystalSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Boolean> BROKEN=EntityDataManager.createKey(EntityCrystalSpider.class,DataSerializers.BOOLEAN);
    private static final double SPIKE_RADIUS=3.35;
    private final List<Shard> shards=new ArrayList<>(3);
    private int phase,elapsed,volleyDelay=28,biteDelay,spikeDelay,closeHits,hitWindow,emptyTicks;
    private float aimYaw;
    private EntityLivingBase aim;
    private BlockPos ossuary,home;

    public EntityCrystalSpider(World world) { super(world);setSize(1.86F,1.22F);enablePersistence();experienceValue=12; }
    @Override protected void entityInit() {super.entityInit();dataManager.register(POSE,0);dataManager.register(BROKEN,false);}
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(48);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(SpiderMovement.BASE_SPEED);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
    }
    void attach(PlagueOssuary room,BlockPos start) {ossuary=room.origin;home=start;}
    static boolean fighter(EntityLivingBase p) {return SpiderCombat.targetable(p);}
    public int pose() {return dataManager.get(POSE);}
    public boolean crystalBroken() {return dataManager.get(BROKEN);}
    @Override protected SoundEvent getHurtSound(DamageSource source) {return SoundEvents.ENTITY_SPIDER_HURT;}
    @Override protected SoundEvent getDeathSound() {return SoundEvents.ENTITY_SPIDER_DEATH;}
    @Override public boolean canBeLeashedTo(EntityPlayer player) {return false;}
    private void state(int next) {phase=next;elapsed=0;dataManager.set(POSE,next<<8);getNavigator().clearPath();}
    private void facing(float yaw) {rotationYaw=yaw;renderYawOffset=yaw;rotationYawHead=yaw;}
    private void lock(EntityLivingBase p,int phase) {
        aim=p;
        aimYaw=SpiderAim.yaw(posX,posZ,p.getPositionVector());facing(aimYaw);state(phase);
    }
    private boolean eligible(EntityLivingBase p,PlagueOssuary room) {
        return (SpiderCombat.targetable(this,p) || phase!=0 && p==aim && DungeonRetaliation.legal(this,p))
                && (room==null || room.inside(p));
    }
    private List<EntityLivingBase> nearby(AxisAlignedBB box,PlagueOssuary room) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class,box,p->eligible(p,room));
    }
    private void returnHome() {if(home!=null) setPositionAndUpdate(home.getX()+.5,home.getY(),home.getZ()+.5);}

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        PlagueOssuary room=ossuary==null?null:QueenDungeons.ossuary((WorldServer)world,ossuary);
        if(ossuary!=null && (room==null || !room.owns(getUniqueID()))) {setDead();return;}
        if(room!=null && !room.inside(this)) {returnHome();clearShards();state(0);}
        EntityLivingBase player=nearby(room==null?getEntityBoundingBox().grow(18,4,18):room.fightArea(),room)
                .stream().min(Comparator.comparingDouble(target->SpiderCombat.priority(this,target))).orElse(null);
        if(phase==0) player=DungeonRetaliation.prefer(this,player,e->room==null || room.inside(e));
        else if(player==null && eligible(aim,room)) player=aim;
        if(player==null) {
            clearShards();if(phase!=0) state(0);else if (Servants.ownerOf(this)==null) getNavigator().clearPath();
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
        if(closeHits>=3 && spikeDelay==0 && onGround && SpiderCombat.begin(this,BRACE_TICKS+SPIKES_TICKS)) {
            lock(player,BRACE);closeHits=hitWindow=0;spikeDelay=98;
            playSound(SoundEvents.BLOCK_STONE_BREAK,1,.62F);return;
        }
        double distance=getDistanceSq(player);
        if(distance>=8 && distance<=144 && !crystalBroken() && volleyDelay==0 && canEntityBeSeen(player) && onGround && SpiderCombat.begin(this,CHARGE_TICKS+VOLLEY_TICKS)) {
            lock(player,CHARGE);
            playSound(SoundEvents.BLOCK_NOTE_CHIME,1,.68F);return;
        }
        if(distance<=5.4 && canEntityBeSeen(player)) {
            if(biteDelay==0 && SpiderCombat.begin(this,BITE_TICKS)) {lock(player,BITE);biteDelay=28;} else getNavigator().clearPath();
        } else if(ticksExisted%5==0) getNavigator().tryMoveToEntityLiving(player,SpiderMovement.WALK);
    }

    private void advance(PlagueOssuary room) {
        if((phase==CHARGE || phase==BITE && elapsed<6) && aim!=null && aim.world==world && eligible(aim,room)) {
            SpiderAim.observe(aim);
            aimYaw=SpiderAim.turn(aimYaw,SpiderAim.yaw(posX,posZ,aim.getPositionVector()),27);
        }
        getNavigator().clearPath();facing(aimYaw);motionX*=.42;motionZ*=.42;
        dataManager.set(POSE,(phase<<8)|++elapsed);
        switch(phase) {
            case CHARGE:
                if(elapsed==8) playSound(SoundEvents.BLOCK_NOTE_CHIME,.90F,1.30F);
                if(elapsed>=CHARGE_TICKS) {volleyDelay=46;fire(room);state(VOLLEY);}
                break;
            case VOLLEY: if(elapsed>=VOLLEY_TICKS) state(0);break;
            case BRACE:
                if(elapsed>=BRACE_TICKS) state(SPIKES);
                break;
            case SPIKES:
                if(elapsed==3) {
                    raiseSpikes(room);playSound(SoundEvents.BLOCK_GLASS_BREAK,.95F,.73F);
                    for(EntityLivingBase p:nearby(getEntityBoundingBox().grow(SPIKE_RADIUS,1,SPIKE_RADIUS),room))
                        if(getDistanceSq(p)<=SPIKE_RADIUS*SPIKE_RADIUS && canEntityBeSeen(p)
                                && p.attackEntityFrom(DamageSource.causeMobDamage(this),5F))
                            p.knockBack(this,.45F,posX-p.posX,posZ-p.posZ);
                }
                if(elapsed>=SPIKES_TICKS) state(0);
                break;
            case STAGGER: if(elapsed>=STAGGER_TICKS) state(0);break;
            case BITE:
                if(elapsed==5 && aim!=null && aim.world==world && eligible(aim,room) && getDistanceSq(aim)<=5.4
                        && relative(aim)>.27 && canEntityBeSeen(aim)) attackEntityAsMob(aim);
                if(elapsed>=BITE_TICKS) state(0);
                break;
            default: state(0);
        }
    }

    private void fire(PlagueOssuary room) {
        if(aim==null || aim.world!=world || !eligible(aim,room) || getDistanceSq(aim)>17*17 || crystalBroken()) return;
        Vec3d forward=Vec3d.fromPitchYaw(0,aimYaw);
        Vec3d body=getPositionVector().addVector(0,.99,0);
        Vec3d muzzle=body.add(forward.scale(.52));
        if(world.rayTraceBlocks(body,muzzle,false,true,false)!=null) return;
        Vec3d destination=SpiderAim.target(muzzle,aim,Math.min(8,getDistance(aim)/1.43),.58);
        Vec3d course=destination.subtract(muzzle);
        double yaw=Math.atan2(-course.x,course.z);
        double pitch=Math.atan2(course.y,Math.hypot(course.x,course.z));
        for(int i=-1;i<=1;i++) {
            double angle=yaw+i*.10;
            shards.add(new Shard(world,muzzle,new Vec3d(-Math.sin(angle)*Math.cos(pitch),Math.sin(pitch),Math.cos(angle)*Math.cos(pitch)).scale(1.43)));
        }
        playSound(SoundEvents.ENTITY_ARROW_SHOOT,1,.87F);
    }
    private void tickShards(PlagueOssuary room) {
        for(Iterator<Shard> it=shards.iterator();it.hasNext();) {
            Shard shard=it.next();Vec3d a=shard.pos,b=a.add(shard.velocity);
            if(!world.isBlockLoaded(new BlockPos(b)) || room!=null && !room.fightArea().contains(b)) {
                SpiderAttackVisual.finish(shard.visual);it.remove();continue;
            }
            RayTraceResult wall=world.rayTraceBlocks(a,b,false,true,false);
            if(wall!=null) b=wall.hitVec;
            Vec3d end=b;EntityLivingBase target=null;double best=Double.POSITIVE_INFINITY;
            for(EntityLivingBase p:nearby(new AxisAlignedBB(a.x,a.y,a.z,b.x,b.y,b.z).grow(.36),room)) {
                AxisAlignedBB box=p.getEntityBoundingBox().grow(.09);
                RayTraceResult hit=box.calculateIntercept(a,b);
                Vec3d at=box.contains(a)?a:hit==null?null:hit.hitVec;
                if(at!=null && a.squareDistanceTo(at)<best) {best=a.squareDistanceTo(at);target=p;end=at;}
            }
            if(target!=null) target.attackEntityFrom(DamageSource.causeMobDamage(this).setProjectile(),5F);
            if(wall!=null || target!=null || --shard.life<=0) {
                if(wall!=null || target!=null)
                    SpiderAttackVisual.burst(world,SpiderAttackVisual.Shape.CRYSTAL_SPIKES,end,10);
                SpiderAttackVisual.finish(shard.visual);it.remove();
            } else {
                shard.pos=b;SpiderAttackVisual.follow(shard.visual,b);
            }
        }
    }
    private void clearShards() {
        for(Shard shard:shards) SpiderAttackVisual.finish(shard.visual);
        shards.clear();
    }
    private static final class Shard {
        Vec3d pos; final Vec3d velocity; int life=16;
        final SpiderAttackVisual visual;
        Shard(World world,Vec3d pos,Vec3d velocity) {
            this.pos=pos;this.velocity=velocity;
            visual=SpiderAttackVisual.launch(world,SpiderAttackVisual.Shape.CRYSTAL_BOLT,pos,velocity,0,life);
        }
    }
    private void raiseSpikes(PlagueOssuary room) {
        for(int i=0;i<16;i++) {
            double angle=i*Math.PI/8,r=SPIKE_RADIUS*(i%3==0?.62:.91),x=posX+r*Math.cos(angle),z=posZ+r*Math.sin(angle);
            Vec3d at=new Vec3d(x,posY+.18,z);
            if((room==null || room.fightArea().contains(at)) && world.rayTraceBlocks(new Vec3d(posX,posY+.32,posZ),at,false,true,false)==null)
                SpiderAttackVisual.burst(world,SpiderAttackVisual.Shape.CRYSTAL_SPIKES,at,15);
        }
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
                SpiderAttackVisual.burst(world,SpiderAttackVisual.Shape.CRYSTAL_SPIKES,getPositionVector().addVector(0,1.2,0),12);
                playSound(SoundEvents.BLOCK_GLASS_BREAK,1.25F,1.28F);
                playSound(SoundEvents.BLOCK_STONE_BREAK,1.05F,.68F);
            } else if(spikeDelay==0 && phase!=STAGGER) {closeHits=Math.min(3,closeHits+1);hitWindow=62;}
        }
        return landed;
    }
    @Override public void onDeath(DamageSource source) {
        if(!world.isRemote) clearShards();
        if(!world.isRemote && ossuary!=null) QueenDungeons.crystalDefeated((WorldServer)world,ossuary,getUniqueID());
        super.onDeath(source);
    }
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag); tag.setBoolean("CrystalBroken",crystalBroken());
        if(ossuary!=null && home!=null) {tag.setLong("Ossuary",ossuary.toLong());tag.setLong("Home",home.toLong());}
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        SpiderMovement.migrateBaseSpeed(this,.25);
        dataManager.set(BROKEN,tag.getBoolean("CrystalBroken"));
        if(tag.hasKey("Ossuary",4) && tag.hasKey("Home",4)) {ossuary=BlockPos.fromLong(tag.getLong("Ossuary"));home=BlockPos.fromLong(tag.getLong("Home"));}
    }
}
