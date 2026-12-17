package studio.osx2.necrocraft;

import java.util.Comparator;
import java.util.UUID;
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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityIncubator extends EntityMob {
    public static final int IDLE=0, LAY=1, WINDUP=2, LUNGE=3, RECOVER=4, BITE=5, STUMBLE=6;
    public static final int LAY_TICKS=32, WINDUP_TICKS=7, LUNGE_TICKS=8, RECOVER_TICKS=10, BITE_TICKS=8;
    public static final int STUMBLE_TICKS=22;
    private static final int CAST_TICK=14, CAST_TRAVEL=6;
    private static final double CAST_GRAVITY=.052, LUNGE_SPEED=.85;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityIncubator.class,DataSerializers.VARINT);
    private int phase,elapsed,layDelay=28,attackDelay,emptyTicks,missingEgg;
    private BlockPos gallery,home,nest,castSpot;
    private UUID cocoon;
    private EntityLivingBase aim,retaliation;
    private int retaliateTicks;
    private float attackYaw;
    private Vec3d lungeFrom,castStart,castVelocity;
    private SpiderAttackVisual cast;

    public EntityIncubator(World world) { super(world); setSize(1.95F,1.22F); enablePersistence(); experienceValue=8; }
    @Override protected void entityInit() { super.entityInit(); dataManager.register(POSE,0); }
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(34);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(SpiderMovement.BASE_SPEED);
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


    private void state(int next) {
        if(phase==LAY && next!=LAY) clearCast();
        phase=next;elapsed=0;dataManager.set(POSE,next<<8);
    }
    private PlagueGallery room() { return gallery==null?null:QueenDungeons.gallery((WorldServer)world,gallery); }
    java.util.function.Predicate<EntityLivingBase> retaliationRoom() {
        PlagueGallery current=world instanceof WorldServer && Servants.ownerOf(this)==null?room():null;
        return current!=null && current.owns(getUniqueID()) && current.inside(this)
                ?target->target.world==world && current.inside(target):null;
    }
    private EntityLivingBase opponent(PlagueGallery room) {
        if (Servants.ownerOf(this)!=null) return targetable(getAttackTarget(),room)?getAttackTarget():null;
        return world.getEntitiesWithinAABB(EntityLivingBase.class,room==null?getEntityBoundingBox().grow(15,4,15):room.fightArea(),
                p->targetable(p,room))
                .stream().min(Comparator.comparingDouble(target->SpiderCombat.priority(this,target))).orElse(null);
    }
    private boolean targetable(EntityLivingBase p,PlagueGallery room) {
        return (SpiderCombat.targetable(this,p) || p!=null && p==aim && DungeonRetaliation.legal(this,p))
                && (room==null || room.inside(p));
    }
    private void turn(float yaw) {
        rotationYaw=renderYawOffset=rotationYawHead=yaw;
    }
    private EntityIncubatorCocoon egg() {
        Entity e=cocoon==null?null:((WorldServer)world).getEntityFromUuid(cocoon);
        if(e instanceof EntityIncubatorCocoon && e.isEntityAlive()) return (EntityIncubatorCocoon)e;
        return null;
    }
    private void shuffle(PlagueGallery room,EntityLivingBase p) {
        if(nest==null && room!=null && p instanceof EntityPlayer) nest=room.nest((EntityPlayer)p);
        if(nest!=null && getDistanceSqToCenter(nest)>3.4 && layDelay>-75) {
            getNavigator().tryMoveToXYZ(nest.getX()+.5,nest.getY(),nest.getZ()+.5,SpiderMovement.WALK);return;
        }
        if(onGround) {
            nest=null; getNavigator().clearPath(); turn(SpiderAim.yaw(posX,posZ,p.getPositionVector())); state(LAY);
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
        EntityLivingBase player=opponent(room);
        EntityLivingBase recent=Servants.ownerOf(this)==null
                ?DungeonRetaliation.recent(this,e->canEntityBeSeen(e)):null;
        if(player==null && phase!=IDLE && targetable(aim,room))player=aim;
        if(player==null)player=recent;
        if(player==null) {
            if (Servants.ownerOf(this)==null) getNavigator().clearPath();
            if(phase==LAY || phase==WINDUP || phase==LUNGE || phase==BITE) state(IDLE);
            if(room!=null && ++emptyTicks==200) {
                if(egg!=null) egg.setDead();setHealth(getMaxHealth());layDelay=28;attackDelay=0;nest=null;
                setPositionAndUpdate(home.getX()+.5,home.getY(),home.getZ()+.5);state(IDLE);
            }
            return;
        }
        emptyTicks=0;
        if(layDelay>-200) layDelay--; if(attackDelay>0) attackDelay--;
        if(retaliateTicks>0 && (--retaliateTicks==0 || !targetable(retaliation,room))) {
            retaliateTicks=0;retaliation=null;
        }
        if(retaliation!=null && phase!=LUNGE && phase!=STUMBLE) {
            if(onGround && getDistanceSq(retaliation)<=40 && canEntityBeSeen(retaliation)) {
                if(beginLunge(retaliation)) {retaliation=null;retaliateTicks=0;}
            } else {
                if(phase!=IDLE) state(IDLE);
                if(ticksExisted%3==0) getNavigator().tryMoveToEntityLiving(retaliation,SpiderMovement.WALK);
            }
            return;
        }
        if(phase!=IDLE) {
            ++elapsed;dataManager.set(POSE,(phase<<8)|elapsed);
            getNavigator().clearPath();
            if(phase==LAY) {
                motionX*=.45;motionZ*=.45;
                if(elapsed==CAST_TICK && egg==null && cocoon==null) throwCocoon(room);
                if(castSpot!=null && elapsed>CAST_TICK) advanceCast(room,elapsed-CAST_TICK);
                if(elapsed>=LAY_TICKS) {layDelay=egg()==null?54:138;state(IDLE);}
            } else if(phase==WINDUP) {
                motionX*=.45;motionZ*=.45;
                if(!targetable(aim,room) || !canEntityBeSeen(aim)) {state(RECOVER);return;}
                steerLunge(48);
                if(elapsed>=WINDUP_TICKS) {
                    lungeFrom=getPositionVector();state(LUNGE);driveLunge();velocityChanged=true;
                }
            } else if(phase==LUNGE) {
                Vec3d current=getPositionVector();
                boolean touched=targetable(aim,room) && canEntityBeSeen(aim) && lungeTouches(lungeFrom,current,aim.getEntityBoundingBox(),width);
                if(touched && attackEntityAsMob(aim)) {
                    Vec3d forward=Vec3d.fromPitchYaw(0,attackYaw);
                    aim.knockBack(this,.58F,-forward.x,-forward.z);
                }
                if(touched || elapsed>=LUNGE_TICKS || collidedHorizontally) {
                    motionX*=.2;motionZ*=.2;attackDelay=15;
                    boolean wall=!touched && collidedHorizontally;
                    state(wall?STUMBLE:RECOVER);
                    if(wall) {
                        playSound(SoundEvents.BLOCK_STONE_HIT,1.05F,.66F);
                    }
                } else {
                    lungeFrom=current;
                    if(elapsed<=4 && targetable(aim,room) && canEntityBeSeen(aim)) steerLunge(24);
                    driveLunge();
                }
            } else if(phase==RECOVER || phase==STUMBLE) {
                if(elapsed>=(phase==STUMBLE?STUMBLE_TICKS:RECOVER_TICKS)) state(IDLE);
            } else if(phase==BITE) {
                if(elapsed<=4 && targetable(aim,room)) steerLunge(38);
                if(elapsed==4 && targetable(aim,room) && getDistanceSq(aim)<=4.4 && canEntityBeSeen(aim)) attackEntityAsMob(aim);
                if(elapsed>=BITE_TICKS) {attackDelay=15;state(IDLE);}
            }
            return;
        }
        if(egg==null && recent!=null) player=recent;
        if(egg!=null) {
            EntityLivingBase guard=world.getEntitiesWithinAABB(EntityLivingBase.class,egg.getEntityBoundingBox().grow(3.3,1.5,3.3),
                    p->targetable(p,room) && canEntityBeSeen(p))
                    .stream().min(Comparator.comparingDouble(egg::getDistanceSq)).orElse(null);
            if(guard!=null && attackDelay==0 && getDistanceSq(guard)<=28 && onGround) {
                beginLunge(guard);return;
            }
            if(getDistanceSq(egg)>5.5) getNavigator().tryMoveToEntityLiving(egg,SpiderMovement.WALK);
            else {getNavigator().clearPath();turn(SpiderAim.yaw(posX,posZ,player.getPositionVector()));}
        }
        double distance=getDistanceSq(player);
        if(distance<=4.4 && attackDelay==0 && canEntityBeSeen(player) && SpiderCombat.begin(this,BITE_TICKS)) {
            aim=player;attackYaw=renderYawOffset;steerLunge(180);state(BITE);return;
        }
        if(egg!=null) return;
        if(cocoon==null && layDelay<=0) {shuffle(room,player);return;}
        if(distance<=32 && attackDelay==0 && canEntityBeSeen(player) && onGround) beginLunge(player);
        else if(ticksExisted%4==0) getNavigator().tryMoveToEntityLiving(player,SpiderMovement.WALK);
    }

    private boolean beginLunge(EntityLivingBase target) {
        if(!SpiderCombat.begin(this,WINDUP_TICKS+LUNGE_TICKS)) return false;
        aim=target;attackYaw=renderYawOffset;
        steerLunge(42);getNavigator().clearPath();state(WINDUP);
        playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.85F,1.4F);
        return true;
    }

    private void steerLunge(float rate) {
        Vec3d target=SpiderAim.target(getPositionVector().addVector(0,.43,0),aim,2,.36);
        attackYaw=SpiderAim.turn(attackYaw,SpiderAim.yaw(posX,posZ,target),rate);
        turn(attackYaw);
    }

    private void driveLunge() {
        Vec3d forward=Vec3d.fromPitchYaw(0,attackYaw);
        motionX=forward.x*LUNGE_SPEED;motionZ=forward.z*LUNGE_SPEED;
    }

    static boolean lungeTouches(Vec3d from,Vec3d to,AxisAlignedBB target,float width) {
        Vec3d a=from.addVector(0,.44,0),b=to.addVector(0,.44,0);
        AxisAlignedBB reachable=target.grow(width*.50,.16,width*.50);
        return reachable.contains(a) || reachable.contains(b) || reachable.calculateIntercept(a,b)!=null;
    }

    private void throwCocoon(PlagueGallery room) {
        WorldServer w=(WorldServer)world;
        Vec3d forward=Vec3d.fromPitchYaw(0,rotationYaw);
        Vec3d mouth=getPositionVector().add(forward.scale(.65)).addVector(0,.49,0);
        BlockPos front=new BlockPos(posX+forward.x*2.15,posY+.15,posZ+forward.z*2.15);
        for(BlockPos spot:new BlockPos[]{front,front.east(),front.west(),front.north(),front.south()}) {
            Vec3d landing=new Vec3d(spot).addVector(.5,.19,.5);
            if(!safeCast(w,room,spot) || world.rayTraceBlocks(mouth,landing,false,true,false)!=null) continue;
            castSpot=spot;castStart=mouth;
            castVelocity=landing.subtract(mouth).scale(1.0/CAST_TRAVEL).addVector(0,CAST_GRAVITY*CAST_TRAVEL/2,0);
            cast=SpiderAttackVisual.launch(world,SpiderAttackVisual.Shape.COCOON_CAST,mouth,castVelocity,CAST_GRAVITY,CAST_TRAVEL+1);
            playSound(SoundEvents.ENTITY_SLIME_JUMP,.68F,1.33F);
            return;
        }
    }

    private void advanceCast(PlagueGallery room,int tick) {
        Vec3d from=castPoint(tick-1),to=castPoint(tick);
        if(world.rayTraceBlocks(from,to,false,true,false)!=null) {clearCast();return;}
        SpiderAttackVisual.follow(cast,to);
        if(tick<CAST_TRAVEL) return;
        if(safeCast((WorldServer)world,room,castSpot)) {
            EntityIncubatorCocoon egg=new EntityIncubatorCocoon(world);
            egg.assign(this,castSpot);egg.rotationYaw=rotationYaw;
            if(Servants.hasRoom(egg,(WorldServer)world,egg.getEntityBoundingBox()) && world.spawnEntity(egg)) {
                cocoon=egg.getUniqueID();
                playSound(SoundEvents.BLOCK_SLIME_PLACE,.85F,.9F);
            }
        }
        clearCast();
    }

    private boolean safeCast(WorldServer world,PlagueGallery room,BlockPos spot) {
        return world.isBlockLoaded(spot) && ServantAi.safeGround(world,spot)
                && (room==null || room.fightArea().contains(new Vec3d(spot).addVector(.5,.4,.5)));
    }

    private Vec3d castPoint(int tick) {
        return castStart.add(castVelocity.scale(tick)).addVector(0,-CAST_GRAVITY*tick*tick/2,0);
    }

    private void clearCast() {
        SpiderAttackVisual.finish(cast);cast=null;castSpot=null;castStart=castVelocity=null;
    }

    void eggGone(UUID id) {
        if(ownsEgg(id)) {cocoon=null;layDelay=Math.max(layDelay,58);}
    }

    void eggBroken(UUID id,Entity attacker) {
        if(!ownsEgg(id)) return;
        eggGone(id);
        if(attacker instanceof EntityLivingBase && targetable((EntityLivingBase)attacker,room())) {
            retaliation=(EntityLivingBase)attacker;
            retaliateTicks=60;layDelay=Math.max(layDelay,95);
        }
    }
    boolean acceptsBroodTarget(EntityLivingBase target) {return targetable(target,room());}

    boolean ownsEgg(UUID id) { return id.equals(cocoon); }
    @Override public boolean attackEntityFrom(DamageSource cause,float amount) {
        float hp=getHealth(); boolean landed=super.attackEntityFrom(cause,amount);
        if(!world.isRemote && landed && getHealth()>0 && phase==LAY && elapsed<CAST_TICK && cocoon==null && hp-getHealth()>=4) {
            layDelay=75;attackDelay=20;state(RECOVER);playSound(SoundEvents.BLOCK_CLOTH_BREAK,.9F,.9F);
        }
        return landed;
    }
    @Override public void onDeath(DamageSource source) {
        if(!world.isRemote) {
            clearCast();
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
        SpiderMovement.migrateBaseSpeed(this,.27);
        if(tag.hasKey("Gallery",4) && tag.hasKey("Home",4)) {gallery=BlockPos.fromLong(tag.getLong("Gallery"));home=BlockPos.fromLong(tag.getLong("Home"));}
        cocoon=tag.hasUniqueId("Cocoon")?tag.getUniqueId("Cocoon"):null;layDelay=Math.max(20,tag.getInteger("LayDelay"));
    }
}
