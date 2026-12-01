package studio.osx2.necrocraft;

import java.util.Comparator;
import java.util.UUID;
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
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityIncubator extends EntityMob {
    public static final int IDLE=0, LAY=1, WINDUP=2, LUNGE=3, RECOVER=4, BITE=5;
    public static final int LAY_TICKS=48, WINDUP_TICKS=16, LUNGE_TICKS=7, RECOVER_TICKS=20, BITE_TICKS=9;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityIncubator.class,DataSerializers.VARINT);
    private int phase,elapsed,layDelay=28,attackDelay,emptyTicks,missingEgg;
    private BlockPos gallery,home,nest;
    private UUID cocoon;

    private double dx,dz;
    private boolean hit;

    public EntityIncubator(World world) { super(world); setSize(1.95F,1.22F); enablePersistence(); experienceValue=8; }
    @Override protected void entityInit() { super.entityInit(); dataManager.register(POSE,0); }
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(34);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.27);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
    }
    void attach(PlagueGallery room,BlockPos start) { gallery=room.origin; home=start; }
    BlockPos gallery() { return gallery; }
    public int pose() { return dataManager.get(POSE); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SPIDER_DEATH; }
    @Override public boolean isOnLadder() { return false; }
    @Override public boolean canBeLeashedTo(EntityPlayer player) { return false; }


    private void state(int next) { phase=next;elapsed=0;dataManager.set(POSE,next<<8); }
    private PlagueGallery room() { return gallery==null?null:QueenDungeons.gallery((WorldServer)world,gallery); }
    private EntityPlayer opponent(PlagueGallery room) {
        return world.getEntitiesWithinAABB(EntityPlayer.class,room==null?getEntityBoundingBox().grow(15,4,15):room.fightArea(),
                p->p.isEntityAlive() && !p.isCreative() && !p.isSpectator() && (room==null || room.inside(p)))
                .stream().min(Comparator.comparingDouble(this::getDistanceSq)).orElse(null);
    }
    private void turn(Entity target) {
        rotationYaw=(float)Math.toDegrees(Math.atan2(posX-target.posX,target.posZ-posZ));
        renderYawOffset=rotationYaw; rotationYawHead=rotationYaw;
    }
    private EntityIncubatorCocoon egg() {
        Entity e=cocoon==null?null:((WorldServer)world).getEntityFromUuid(cocoon);
        if(e instanceof EntityIncubatorCocoon && e.isEntityAlive()) return (EntityIncubatorCocoon)e;
        return null;
    }
    private void shuffle(PlagueGallery room,EntityPlayer p) {
        if(nest==null && room!=null) nest=room.nest(p);
        if(nest!=null && getDistanceSqToCenter(nest)>3.4 && layDelay>-75) {
            getNavigator().tryMoveToXYZ(nest.getX()+.5,nest.getY(),nest.getZ()+.5,1.05);return;
        }
        if(onGround) {
            nest=null; getNavigator().clearPath(); turn(p); state(LAY);
            playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.95F,.72F);
        }
    }
    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        if(gallery!=null && home==null) {setDead();return;}
        PlagueGallery room=room();
        if(gallery!=null && (room==null || !room.owns(getUniqueID()))) {setDead();return;}
        if(room!=null && !room.inside(this)) {
            setPositionAndUpdate(home.getX()+.5,home.getY(),home.getZ()+.5);getNavigator().clearPath();state(IDLE);
        }
        EntityIncubatorCocoon egg=egg();
        if(cocoon!=null && egg==null) {if(++missingEgg>=100) cocoon=null;} else missingEgg=0;
        EntityPlayer player=opponent(room);
        if(player==null) {
            getNavigator().clearPath();
            if(phase==LAY || phase==WINDUP || phase==LUNGE || phase==BITE) state(IDLE);
            if(room!=null && ++emptyTicks==200) {
                if(egg!=null) egg.setDead();setHealth(getMaxHealth());layDelay=28;attackDelay=0;nest=null;
                setPositionAndUpdate(home.getX()+.5,home.getY(),home.getZ()+.5);state(IDLE);
            }
            return;
        }
        emptyTicks=0;
        if(layDelay>-200) layDelay--; if(attackDelay>0) attackDelay--;
        if(phase!=IDLE) {
            ++elapsed;dataManager.set(POSE,(phase<<8)|elapsed);
            getNavigator().clearPath();
            if(phase==LAY) {
                motionX*=.45;motionZ*=.45;
                if(elapsed==24 && egg==null && cocoon==null) placeEgg(room);
                if(elapsed<24 && elapsed%5==0) ((WorldServer)world).spawnParticle(net.minecraft.util.EnumParticleTypes.VILLAGER_HAPPY,
                        posX,posY+1,posZ,5,.57,.17,.50,.02);
                if(elapsed>=LAY_TICKS) {layDelay=egg()==null?75:165;state(IDLE);}
            } else if(phase==WINDUP) {
                motionX*=.45;motionZ*=.45;
                if(elapsed>=WINDUP_TICKS) {hit=false;state(LUNGE);motionX=dx*.54;motionZ=dz*.54;velocityChanged=true;}
            } else if(phase==LUNGE) {
                if(!hit) for(EntityPlayer p:world.getEntitiesWithinAABB(EntityPlayer.class,getEntityBoundingBox().grow(.36,.20,.36),
                        p->p.isEntityAlive() && !p.isCreative() && !p.isSpectator() && (room==null || room.inside(p)))) {
                    if(!canEntityBeSeen(p)) continue;
                    if(attackEntityAsMob(p)) {p.knockBack(this,.64F,-dx,-dz);hit=true;break;}
                }
                if(elapsed>=LUNGE_TICKS || collidedHorizontally) {motionX*=.2;motionZ*=.2;attackDelay=45;state(RECOVER);}
                else {motionX=dx*.52;motionZ=dz*.52;}
            } else if(phase==RECOVER) {
                if(elapsed>=RECOVER_TICKS) state(IDLE);
            } else if(phase==BITE) {
                if(elapsed==5 && getDistanceSq(player)<=4.4 && canEntityBeSeen(player)) attackEntityAsMob(player);
                if(elapsed>=BITE_TICKS) {attackDelay=24;state(IDLE);}
            }
            return;
        }
        if(egg!=null) {
            EntityPlayer guard=world.getEntitiesWithinAABB(EntityPlayer.class,egg.getEntityBoundingBox().grow(3.3,1.5,3.3),
                    p->p.isEntityAlive() && !p.isCreative() && !p.isSpectator() && (room==null || room.inside(p)) && canEntityBeSeen(p))
                    .stream().min(Comparator.comparingDouble(egg::getDistanceSq)).orElse(null);
            if(guard!=null && attackDelay==0 && getDistanceSq(guard)<=28 && onGround) {
                Vec3d course=new Vec3d(guard.posX-posX,0,guard.posZ-posZ).normalize();
                if(course.lengthSquared()>0) {dx=course.x;dz=course.z;turn(guard);getNavigator().clearPath();state(WINDUP);
                    playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.85F,1.4F);return;}
            }
            if(getDistanceSq(egg)>5.5) getNavigator().tryMoveToEntityLiving(egg,.96);
            else {getNavigator().clearPath();turn(player);}
        }
        if(getDistanceSq(player)<=4.4 && attackDelay==0 && canEntityBeSeen(player)) {turn(player);state(BITE);return;}
        if(egg!=null) return;
        if(cocoon==null && layDelay<=0) {shuffle(room,player);return;}
        if(getDistanceSq(player)<18) getNavigator().tryMoveToEntityLiving(player,.76);
        else getNavigator().clearPath();
    }
    private void placeEgg(PlagueGallery room) {
        WorldServer w=(WorldServer)world;
        double yaw=Math.toRadians(rotationYaw),x=-Math.sin(yaw),z=Math.cos(yaw);
        BlockPos front=new BlockPos(posX+x*1.35,posY+.15,posZ+z*1.35);
        for(BlockPos spot:new BlockPos[]{front,front.east(),front.west(),front.north(),front.south()}) {
            if(!w.isBlockLoaded(spot) || !ServantAi.safeGround(w,spot) || room!=null && !room.fightArea().contains(new Vec3d(spot).addVector(.5,.4,.5))) continue;
            EntityIncubatorCocoon egg=new EntityIncubatorCocoon(w);
            egg.assign(this,spot); egg.rotationYaw=rotationYaw;
            if(Servants.hasRoom(egg,w,egg.getEntityBoundingBox()) && w.spawnEntity(egg)) {
                cocoon=egg.getUniqueID();playSound(SoundEvents.BLOCK_SLIME_PLACE,.85F,.9F);return;
            }
        }
    }
    void eggGone(UUID id) { if(id.equals(cocoon)) cocoon=null; }
    boolean ownsEgg(UUID id) { return id.equals(cocoon); }
    @Override public boolean attackEntityFrom(DamageSource cause,float amount) {
        float hp=getHealth(); boolean landed=super.attackEntityFrom(cause,amount);
        if(!world.isRemote && landed && getHealth()>0 && phase==LAY && elapsed<24 && cocoon==null && hp-getHealth()>=4) {
            layDelay=75;attackDelay=20;state(RECOVER);playSound(SoundEvents.BLOCK_CLOTH_BREAK,.9F,.9F);
        }
        return landed;
    }
    @Override public void onDeath(DamageSource source) {
        if(!world.isRemote) {
            EntityIncubatorCocoon egg=egg();if(egg!=null) egg.setDead();
            if(gallery!=null) QueenDungeons.incubatorDefeated((WorldServer)world,gallery,getUniqueID());
        }
        super.onDeath(source);
    }
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if(gallery!=null && home!=null) {tag.setLong("Gallery",gallery.toLong());tag.setLong("Home",home.toLong());}
        if(cocoon!=null) tag.setUniqueId("Cocoon",cocoon);
        tag.setInteger("LayDelay",layDelay);
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if(tag.hasKey("Gallery",4) && tag.hasKey("Home",4)) {gallery=BlockPos.fromLong(tag.getLong("Gallery"));home=BlockPos.fromLong(tag.getLong("Home"));}
        cocoon=tag.hasUniqueId("Cocoon")?tag.getUniqueId("Cocoon"):null;layDelay=Math.max(20,tag.getInteger("LayDelay"));
    }
}
