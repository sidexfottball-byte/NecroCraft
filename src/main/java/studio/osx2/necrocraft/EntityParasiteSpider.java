package studio.osx2.necrocraft;

import java.util.Comparator;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityParasiteSpider extends EntityMob {
    public static final int WINDUP=1, LEAP=2, LATCH=3, FALL=4;
    public static final int WINDUP_TICKS=9, LEAP_TICKS=16, LATCH_TICKS=80, FALL_TICKS=14;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityParasiteSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> HOST=EntityDataManager.createKey(EntityParasiteSpider.class,DataSerializers.VARINT);
    private int phase,elapsed,cooldown=14;
    private EntityLivingBase intended;
    private UUID previous;
    private Vec3d launchStart;
    private double lastX,lastZ,lastBackSpeed;
    private int wallContact;

    public EntityParasiteSpider(World world) {super(world);setSize(.96F,.40F);experienceValue=5;}
    @Override protected void entityInit() {super.entityInit();dataManager.register(POSE,0);dataManager.register(HOST,-1);}
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(12);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.33);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(14);
    }
    public int pose() {return dataManager.get(POSE);}
    public boolean latched() {return dataManager.get(HOST)>=0;}
    static boolean strongHit(float amount) {return amount>=5F;}
    static boolean drainTick(int tick) {return tick>0 && tick<LATCH_TICKS && tick%16==0;}
    static boolean wallImpact(double before,double current,boolean collided,boolean behind,int contact) {
        return behind && ((collided && (before>.065 || current>.065)) || (before>.105 && current<before*.46) || contact>=3);
    }
    private EntityLivingBase host() {
        int id=dataManager.get(HOST);Entity e=id<0?null:world.getEntityByID(id);
        return e instanceof EntityLivingBase?(EntityLivingBase)e:null;
    }
    private boolean eligible(EntityLivingBase e) {
        if(e==null || e==this || !e.isEntityAlive() || e instanceof IMob || isOnSameTeam(e) || e.height<.37F) return false;
        if(e instanceof EntityPlayer) {
            EntityPlayer p=(EntityPlayer)e;return !p.isCreative() && !p.isSpectator() && !p.capabilities.disableDamage;
        }
        return e instanceof EntityLiving;
    }
    private boolean freeHost(EntityLivingBase e) {
        return world.getEntitiesWithinAABB(EntityParasiteSpider.class,e.getEntityBoundingBox().grow(2),p->p!=this && p.isEntityAlive() && p.dataManager.get(HOST)==e.getEntityId()).isEmpty();
    }
    private void state(int next) {phase=next;elapsed=0;dataManager.set(POSE,next<<8);getNavigator().clearPath();}
    private void face(float yaw) {rotationYaw=rotationYawHead=renderYawOffset=yaw;}
    private void look(Entity e) {face((float)Math.toDegrees(Math.atan2(posX-e.posX,e.posZ-posZ)));}
    private static Vec3d rear(EntityLivingBase e) {
        double yaw=Math.toRadians(e.renderYawOffset);
        return new Vec3d(Math.sin(yaw),0,-Math.cos(yaw));
    }
    private void anchor(EntityLivingBase e) {
        Vec3d back=rear(e);double offset=e.width*.53+.20;
        setPosition(e.posX+back.x*offset,e.posY+Math.max(.15,e.height*.69),e.posZ+back.z*offset);
        face(e.renderYawOffset);motionX=motionY=motionZ=0;fallDistance=0;
    }
    private void attach(EntityLivingBase e) {
        intended=null;dataManager.set(HOST,e.getEntityId());state(LATCH);noClip=true;setNoGravity(true);
        lastX=e.posX;lastZ=e.posZ;lastBackSpeed=0;wallContact=0;
        anchor(e);playSound(SoundEvents.BLOCK_SLIME_PLACE,.85F,1.34F);
    }
    private void release(boolean wall,EntityLivingBase e) {
        dataManager.set(HOST,-1);noClip=false;setNoGravity(false);intended=null;
        if(e!=null) {
            previous=e.getUniqueID();Vec3d back=rear(e);double side=rand.nextBoolean()?.75:-.75;
            if(wall) setPosition(e.posX+back.z*side,e.posY+e.height*.47,e.posZ-back.x*side);
            else if(!world.getCollisionBoxes(this,getEntityBoundingBox()).isEmpty()) setPosition(e.posX,e.posY+e.height*.60,e.posZ);
            motionX=wall?back.z*side*.42:back.x*.26;motionZ=wall?-back.x*side*.42:back.z*.26;
        }
        motionY=.22;velocityChanged=true;cooldown=wall?65:48;state(FALL);
        playSound(wall?SoundEvents.BLOCK_STONE_HIT:SoundEvents.BLOCK_SLIME_BREAK,.88F,1.2F);
    }
    private boolean hitWall(EntityLivingBase e) {
        Vec3d back=rear(e);
        Vec3d a=new Vec3d(e.posX,e.posY+Math.max(.25,e.height*.78),e.posZ), b=a.add(back.scale(e.width*.53+.62));
        boolean behind=world.rayTraceBlocks(a,b,false,true,false)!=null;
        double speed=(e.posX-lastX)*back.x+(e.posZ-lastZ)*back.z;
        if(behind && (e.collidedHorizontally || lastBackSpeed>.085 && speed>=-.015)) wallContact++;
        else if(behind && wallContact>0 && speed>=-.015) wallContact++;
        else wallContact=0;
        boolean impact=wallImpact(lastBackSpeed,speed,e.collidedHorizontally,behind,wallContact);
        lastX=e.posX;lastZ=e.posZ;lastBackSpeed=speed;return impact;
    }
    @Override public void onLivingUpdate() {
        EntityLivingBase carrier=host();
        if(latched()) {noClip=true;setNoGravity(true);if(carrier!=null) anchor(carrier);}
        else if(world.isRemote) {noClip=false;setNoGravity(false);}
        super.onLivingUpdate();
        if(world.isRemote) {if(carrier!=null) anchor(carrier);return;}
        if(!isEntityAlive()) return;
        if(phase==LATCH) {
            if(!eligible(carrier) || carrier.isRiding()) {release(false,carrier);return;}
            if(hitWall(carrier)) {release(true,carrier);return;}
            anchor(carrier);dataManager.set(POSE,(phase<<8)|++elapsed);
            if(drainTick(elapsed)) {
                if(carrier.attackEntityFrom(DamageSource.causeMobDamage(this),2F)) heal(1F);
                ((WorldServer)world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,posX,posY+.15,posZ,5,.25,.16,.25,.01);
            }
            if(elapsed>=LATCH_TICKS) release(false,carrier);
            return;
        }
        if(cooldown>0) cooldown--;
        if(phase!=0) dataManager.set(POSE,(phase<<8)|++elapsed);
        if(phase==FALL) {if(elapsed>=FALL_TICKS) state(0);return;}
        if(phase==WINDUP) {
            if(!eligible(intended) || getDistanceSq(intended)>49 || !canEntityBeSeen(intended)) {cooldown=12;state(0);return;}
            look(intended);motionX*=.3;motionZ*=.3;
            if(elapsed>=WINDUP_TICKS) {
                double d=Math.sqrt(getDistanceSq(intended)); Vec3d dir=new Vec3d(intended.posX-posX,0,intended.posZ-posZ).normalize();
                double speed=Math.min(.91,.34+d*.094);
                motionX=dir.x*speed;motionZ=dir.z*speed;motionY=Math.max(.31,Math.min(.63,.39+(intended.posY-posY)*.18));
                velocityChanged=true;launchStart=getPositionVector();state(LEAP);
                playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.65F,1.45F);
            }
            return;
        }
        if(phase==LEAP) {
            if(eligible(intended) && !intended.isRiding() && canEntityBeSeen(intended) && freeHost(intended)
                    && intended.getEntityBoundingBox().grow(.32,.23,.32).intersects(getEntityBoundingBox().union(
                            getEntityBoundingBox().offset(launchStart.x-posX,launchStart.y-posY,launchStart.z-posZ)))) {attach(intended);return;}
            launchStart=getPositionVector();
            if(elapsed>=LEAP_TICKS || elapsed>2 && (onGround || collidedHorizontally)) {cooldown=33;state(FALL);}return;
        }
        if(ticksExisted%4!=0) return;
        intended=world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(14,3,14),
                e->eligible(e) && !e.isRiding() && (cooldown==0 || !e.getUniqueID().equals(previous)) && freeHost(e))
                .stream().min(Comparator.<EntityLivingBase>comparingInt(e->e instanceof EntityPlayer?0:1).thenComparingDouble(this::getDistanceSq)).orElse(null);
        if(intended==null) {getNavigator().clearPath();return;}
        if(cooldown==0 && getDistanceSq(intended)<=30 && onGround && canEntityBeSeen(intended)) {look(intended);state(WINDUP);}
        else getNavigator().tryMoveToEntityLiving(intended,1.07);
    }
    @Override public boolean attackEntityFrom(DamageSource cause,float amount) {
        if(latched() && (cause==DamageSource.IN_WALL || cause==DamageSource.FALL)) return false;
        boolean hit=super.attackEntityFrom(cause,amount);
        if(!world.isRemote && hit && latched() && strongHit(amount) && isEntityAlive()) release(false,host());
        return hit;
    }
    @Override public void onDeath(DamageSource cause) {
        if(!world.isRemote) {dataManager.set(HOST,-1);noClip=false;setNoGravity(false);}
        super.onDeath(cause);
    }
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("WasLatched",latched());
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if(tag.getBoolean("WasLatched")) {setNoGravity(false);cooldown=35;}
    }
}
