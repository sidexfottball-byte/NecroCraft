package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityHammerSpider extends EntitySpider {
    public static final int IDLE=0, WALK=1, SLAM=2, STUCK=3, RECOVER=4, HURT=5, DEATH=6;
    public static final int[] DURATION={40,24,20,32,14,9,20};
    static final double CONTACT_FORWARD=19.0/16, CONTACT_RIGHT=7.65/16;
    private static final double DIRECT_RADIUS=.74, WAVE_RADIUS=1.75;
    private static final DataParameter<Integer> PHASE=EntityDataManager.createKey(EntityHammerSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> START=EntityDataManager.createKey(EntityHammerSpider.class,DataSerializers.VARINT);
    private final Set<Integer> struck=new HashSet<>();
    private EntityLivingBase swingTarget;
    private Vec3d wave;
    private float yaw, puzzleYaw;
    private int rest=12, flinch;

    public EntityHammerSpider(World world) {
        super(world);
        setSize(2.24F,1.20F);
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(PHASE,IDLE);
        dataManager.register(START,0);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(5);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(7);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.27);
    }

    @Override protected void initEntityAI() {
        super.initEntityAI();
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(tasks.taskEntries)) {
            if (task.action instanceof EntityAIAttackMelee || task.action instanceof EntityAILeapAtTarget) tasks.removeTask(task.action);
        }
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(targetTasks.taskEntries)) {
            if (task.action instanceof EntityAINearestAttackableTarget) targetTasks.removeTask(task.action);
        }
        targetTasks.addTask(3,new EntityAINearestAttackableTarget<>(this,EntityPlayer.class,10,true,false,SpiderCombat::targetable));
        tasks.addTask(4,swing());
    }

    /** A summoned one loses every task of the wild spider; the hammer is given back, behind swimming. */
    void servantTasks() { tasks.addTask(1,swing()); }

    private EntityAIAttackMelee swing() {
        return new EntityAIAttackMelee(this,1,true) {
            @Override public void updateTask() {
                if (phase()==IDLE) super.updateTask();
            }

            @Override protected void checkAndPerformAttack(EntityLivingBase target,double distance) {
                if (phase()==IDLE && rest==0 && onGround && distance<=14.45 && Math.abs(target.posY-posY)<1.25
                        && foe(target) && canEntityBeSeen(target)) {
                    swingTarget=target;
                    setStrikeYaw(target);
                    enter(SLAM);
                    playSound(SoundEvents.BLOCK_STONE_PLACE,.98F,.62F);
                }
            }
        };
    }

    /** Wild: players and their servants. Summoned: only the monster it was sent against. */
    private boolean foe(EntityLivingBase target) { return SpiderCombat.targetable(this,target) || (swingTarget==target || phase()==IDLE && getAttackTarget()==target) && DungeonRetaliation.legal(this,target); }

    public int phase() {return dataManager.get(PHASE);}
    public int phaseAge() {return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START));}

    private void enter(int phase) {
        dataManager.set(START,(int)world.getTotalWorldTime());
        dataManager.set(PHASE,phase);
        if (phase!=IDLE) getNavigator().clearPath();
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (flinch>0) flinch--;
        int clip=phase();
        if (clip==IDLE) {
            if (rest>0) rest--;
            if (ticksExisted%12==0 && Servants.ownerOf(this)==null) watchServants();
            return;
        }

        int age=phaseAge();
        if (clip==SLAM && age<=10 && swingTarget!=null && foe(swingTarget)) setStrikeYaw(swingTarget);
        brace();
        if ((clip==RECOVER || clip==STUCK) && age<=6 && age%2==0 && wave!=null) {
            spreadWave(age);
            if (age==6) wave=null;
        }
        if (age<DURATION[clip]) return;
        switch (clip) {
            case SLAM: enter(impact()?RECOVER:STUCK); break;
            case STUCK: enter(RECOVER); break;
            default:
                swingTarget=null;
                wave=null;
                struck.clear();
                rest=clip==HURT?4:12;
                enter(IDLE);
        }
    }

    private void watchServants() {
        EntityLivingBase recent=DungeonRetaliation.recent(this,p->true);
        if(recent!=null) {
            if(recent!=getAttackTarget())setAttackTarget(recent);
            return;
        }
        EntityLivingBase nearest=getAttackTarget();
        for (EntityLivingBase ally : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(12,3,12),
                target->Servants.ownerOf(target)!=null && target.isEntityAlive() && canEntityBeSeen(target))) {
            if (!SpiderCombat.targetable(nearest) || getDistanceSq(ally)<getDistanceSq(nearest)*.82) nearest=ally;
        }
        if (nearest!=getAttackTarget()) setAttackTarget(nearest);
    }

    private void setStrikeYaw(EntityLivingBase target) {
        puzzleYaw=SpiderAim.yaw(posX,posZ,target.getPositionVector());
        float desired=puzzleYaw+(float)Math.toDegrees(Math.atan2(CONTACT_RIGHT,Math.max(1,getDistance(target))));
        yaw=phase()==IDLE?desired:SpiderAim.turn(yaw,desired,10);
    }

    private void brace() {
        getNavigator().clearPath();
        setAIMoveSpeed(0);
        motionX*=.25;
        motionZ*=.25;
        rotationYaw=rotationYawHead=renderYawOffset=yaw;
    }

    static Vec3d hammerContact(Vec3d origin,Vec3d forward) {
        return origin.add(forward.scale(CONTACT_FORWARD))
                .addVector(forward.z*CONTACT_RIGHT,.025,-forward.x*CONTACT_RIGHT);
    }

    static boolean insideWave(double dx,double dy,double dz,double radius,double victimRadius) {
        return Math.abs(dy)<=1.05 && dx*dx+dz*dz<=(radius+victimRadius)*(radius+victimRadius);
    }

    private boolean impact() {
        Vec3d forward=Vec3d.fromPitchYaw(0,yaw);
        Vec3d shoulder=getPositionVector().addVector(0,.71,0);
        Vec3d contact=hammerContact(getPositionVector(),forward);
        RayTraceResult wall=world.rayTraceBlocks(shoulder,contact.addVector(0,.28,0),false,true,false);
        wave=wall==null?contact:new Vec3d(wall.hitVec.x,posY+.025,wall.hitVec.z).subtract(forward.scale(.08));
        struck.clear();
        boolean direct=false;
        for (EntityLivingBase target : nearWave(DIRECT_RADIUS)) {
            struck.add(target.getEntityId());
            direct=true;
            if (attackEntityAsMob(target)) kick(target,forward,.64,.20);
        }
        if (!direct && world instanceof WorldServer && Servants.ownerOf(this)==null) {
            Vec3d probe=Vec3d.fromPitchYaw(0,puzzleYaw);
            RayTraceResult slab=world.rayTraceBlocks(shoulder,shoulder.add(probe.scale(4.65)),false,true,false);
            if (slab!=null && slab.typeOfHit==RayTraceResult.Type.BLOCK)
                QueenDungeons.breakHammerSlab((WorldServer)world,this,slab.getBlockPos());
            if (wall!=null && wall.typeOfHit==RayTraceResult.Type.BLOCK)
                QueenDungeons.breakHammerSlab((WorldServer)world,this,wall.getBlockPos());
        }
        playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK,1.26F,.55F);
        if (world instanceof WorldServer && Servants.ownerOf(this)==null) QueenDungeons.hammerShock((WorldServer)world,this,wave);
        GreySpiderImpact.emit(world,GreySpiderImpact.Style.HAMMER,wave,forward);
        return direct;
    }

    private java.util.List<EntityLivingBase> nearWave(double radius) {
        AxisAlignedBB box=new AxisAlignedBB(wave.x,wave.y,wave.z,wave.x,wave.y,wave.z).grow(radius+.5,1.2,radius+.5);
        return world.getEntitiesWithinAABB(EntityLivingBase.class,box,target->target!=this && foe(target)
                && insideWave(target.posX-wave.x,target.posY-wave.y,target.posZ-wave.z,radius,target.width*.36)
                && world.rayTraceBlocks(wave.addVector(0,.33,0),target.getPositionVector().addVector(0,.33,0),
                                        false,true,false)==null);
    }

    private void spreadWave(int age) {
        double radius=DIRECT_RADIUS+(WAVE_RADIUS-DIRECT_RADIUS)*age/6.0;
        for (EntityLivingBase target : nearWave(radius)) {
            if (!struck.add(target.getEntityId())) continue;
            if (target.attackEntityFrom(DamageSource.causeMobDamage(this),3.0F)) {
                Vec3d radial=new Vec3d(target.posX-wave.x,0,target.posZ-wave.z).normalize();
                kick(target,radial,.43,.27);
            }
        }
    }

    private static void kick(EntityLivingBase target,Vec3d dir,double horizontal,double up) {
        target.addVelocity(dir.x*horizontal,up,dir.z*horizontal);
        target.velocityChanged=true;
    }

    @Override public boolean attackEntityFrom(DamageSource source,float damage) {
        boolean landed=super.attackEntityFrom(source,phase()==STUCK && source.getTrueSource()!=null?damage*1.35F:damage);
        if (!world.isRemote && landed && isEntityAlive() && phase()==IDLE && flinch==0 && damage>=3) {
            yaw=renderYawOffset;
            enter(HURT);
            flinch=27;
        }
        return landed;
    }
}
