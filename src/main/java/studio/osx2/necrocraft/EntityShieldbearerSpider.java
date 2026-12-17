package studio.osx2.necrocraft;

import java.util.ArrayList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class EntityShieldbearerSpider extends EntitySpider {
    public static final int IDLE=0, WALK=1, GUARD=2, BLOCK=3, CLAW=4, SHOVE=5, HURT=6, DEATH=7;
    public static final int[] DURATION={40,24,16,9,24,22,10,20};
    static final int CLAW_HIT=11, SHOVE_HIT=12;
    private static final DataParameter<Integer> PHASE=EntityDataManager.createKey(EntityShieldbearerSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> START=EntityDataManager.createKey(EntityShieldbearerSpider.class,DataSerializers.VARINT);
    private EntityLivingBase opponent;
    private float attackYaw;
    private int rest=10;
    private boolean shoveNext;
    private long nextBlockFeedback;
    /** Out of breath after its own blow: the shields hang and every hit lands. */
    private int winded;
    static final int WINDED=60;

    public EntityShieldbearerSpider(World world) {
        super(world);
        setSize(2.40F,1.24F);
        experienceValue=10;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(PHASE,IDLE);
        dataManager.register(START,0);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(34);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.28);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(4);
    }

    @Override protected void initEntityAI() {
        super.initEntityAI();
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(tasks.taskEntries)) {
            if (task.action instanceof EntityAIAttackMelee || task.action instanceof EntityAILeapAtTarget) tasks.removeTask(task.action);
        }
        tasks.addTask(4,swing());
    }

    /** Called when the spider is raised: its tasks were taken away and its own blow is given back. */
    void servantTasks() {tasks.addTask(1,swing());}

    private EntityAIAttackMelee swing() {
        return new EntityAIAttackMelee(this,1,true) {
            @Override public void updateTask() {
                if (phase()==IDLE) super.updateTask();
            }

            @Override protected void checkAndPerformAttack(EntityLivingBase target,double distance) {
                if (rest==0 && phase()==IDLE && distance<=20.25 && onGround && canEntityBeSeen(target)) {
                    opponent=target;
                    attackYaw=SpiderAim.yaw(posX,posZ,target.getPositionVector());
                    start(GUARD);
                    playSound(SoundEvents.BLOCK_STONE_PLACE,.85F,.72F);
                }
            }
        };
    }

    /** A wild spider fights players and servants; a servant only the monster it was sent after. */
    private boolean foe(EntityLivingBase target) {return SpiderCombat.targetable(this,target) || (opponent==target || phase()==IDLE && getAttackTarget()==target) && DungeonRetaliation.legal(this,target);}

    public int phase() {return dataManager.get(PHASE);}
    public int phaseAge() {return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START));}

    private void start(int next) {
        dataManager.set(START,(int)world.getTotalWorldTime());
        dataManager.set(PHASE,next);
        if (next!=IDLE) getNavigator().clearPath();
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (winded>0 && --winded%5==0) ((net.minecraft.world.WorldServer)world).spawnParticle(
                net.minecraft.util.EnumParticleTypes.CRIT,posX,posY+height+.25,posZ,3,.3,.1,.3,.02D);
        int phase=phase(), age=phaseAge();
        if (phase==IDLE) {
            if (rest>0) rest--;
            if (ticksExisted%12==0 && Servants.ownerOf(this)==null) watchServants();
            return;
        }

        boolean advancing=phase==CLAW || phase==SHOVE;
        if ((phase==GUARD || advancing && age<=5) && validOpponent()) {
            float desired=SpiderAim.yaw(posX,posZ,opponent.getPositionVector());
            attackYaw=SpiderAim.turn(attackYaw,desired,phase==GUARD?11:7);
        }
        brace();
        if (advancing) attack(phase,age);
        if (age<DURATION[phase]) return;

        if ((phase==GUARD || phase==BLOCK) && validOpponent() && getDistanceSq(opponent)<=28
                && canEntityBeSeen(opponent) && onGround) {
            start(phase==BLOCK || shoveNext?SHOVE:CLAW);
            shoveNext=phase()==CLAW;
            playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.95F,.62F);
        } else {
            if (advancing) winded=WINDED;
            start(IDLE);
            rest=Math.max(winded,phase==HURT?9:15);
            opponent=null;
        }
    }

    private boolean validOpponent() {
        return opponent!=null && opponent.world==world && foe(opponent);
    }

    private void watchServants() {
        EntityLivingBase recent=DungeonRetaliation.recent(this,p->true);
        if(recent!=null) {
            if(recent!=getAttackTarget())setAttackTarget(recent);
            return;
        }
        EntityLivingBase current=getAttackTarget();
        for (EntityLivingBase ally : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(12,3,12),
                target->Servants.ownerOf(target)!=null && target.isEntityAlive() && canEntityBeSeen(target))) {
            if (current==null || !current.isEntityAlive() || getDistanceSq(ally)<getDistanceSq(current)*.82) current=ally;
        }
        if (current!=getAttackTarget()) setAttackTarget(current);
    }

    private void brace() {
        getNavigator().clearPath();
        setAIMoveSpeed(0);
        motionX *= .27;
        motionZ *= .27;
        rotationYaw=rotationYawHead=renderYawOffset=attackYaw;
    }

    private Vec3d course() {return Vec3d.fromPitchYaw(0,attackYaw);}

    private void attack(int phase,int age) {
        boolean shove=phase==SHOVE;
        int impact=shove?SHOVE_HIT:CLAW_HIT;
        Vec3d course=course();
        if (age>=impact-3 && age<=impact+1 && onGround) {
            double speed=shove?.34:.24;
            move(MoverType.SELF,course.x*speed,0,course.z*speed);
        }
        if (age!=impact) return;
        final double reach=shove?2.45:3.1;
        for (EntityLivingBase target : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(reach,1.1,reach),
                e-> e!=this && foe(e))) {
            if (!strikeCovers(target.posX-posX,target.posZ-posZ,course.x,course.z,reach,target.width*.25,shove)
                    || Math.abs(target.posY-posY)>1.25 || !canEntityBeSeen(target)) continue;
            if (target.attackEntityFrom(DamageSource.causeMobDamage(this),shove?4.5F:6F)) {
                target.addVelocity(course.x*(shove?.92:.46),shove?.29:.14,course.z*(shove?.92:.46));
                target.velocityChanged=true;
            }
        }
        playSound(shove?SoundEvents.ENTITY_IRONGOLEM_ATTACK:SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.05F,shove?.63F:.84F);
        GreySpiderImpact.emit(world,shove?GreySpiderImpact.Style.SHIELD_BASH:GreySpiderImpact.Style.SHIELD_CLAW,
                getPositionVector().add(course.scale(1.7)),course);
    }

    static boolean strikeCovers(double x,double z,double fx,double fz,double reach,double radius,boolean shove) {
        double forward=x*fx+z*fz;
        double side=Math.abs(x*fz-z*fx);
        return forward>=-.1 && forward<=reach+radius && side<=(shove?.83:.9+forward*.28)+radius;
    }

    static boolean shieldsOpen(int phase,int age) {
        return (phase==CLAW || phase==SHOVE) && age>=6 && age<20;
    }

    @Override public boolean attackEntityFrom(DamageSource source,float damage) {
        if (world.isRemote || !isEntityAlive() || source==DamageSource.OUT_OF_WORLD
                || winded>0 || shieldsOpen(phase(),phaseAge())) return super.attackEntityFrom(source,damage);
        int pose=phase();
        Entity attacker=source.getTrueSource();
        if (damage<=0 || attacker==null || attacker==this) return false;
        if (pose==IDLE && attacker instanceof EntityLivingBase
                && foe((EntityLivingBase)attacker) && getDistanceSq(attacker)<=28
                && onGround && canEntityBeSeen(attacker)) {
            opponent=(EntityLivingBase)attacker;
            setAttackTarget(opponent);
            attackYaw=SpiderAim.yaw(posX,posZ,attacker.getPositionVector());
            start(BLOCK);
        }
        if (world.getTotalWorldTime()>=nextBlockFeedback) {
            nextBlockFeedback=world.getTotalWorldTime()+4;
            Vec3d direction=Vec3d.fromPitchYaw(0,phase()==IDLE ? renderYawOffset : attackYaw);
            playSound(SoundEvents.ITEM_SHIELD_BLOCK,.95F,.67F);
            GreySpiderImpact.emit(world,GreySpiderImpact.Style.SHIELD_BLOCK,
                    getPositionVector().add(direction.scale(1.05)).addVector(0,.72,0),direction);
        }
        return false;
    }
}
